package app.ufe3revived

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

/**
 * Impor disc dari file manager (Storage Access Framework): validasi -> cek ruang
 * -> salin ke filesDir/disc/ufe3.iso -> validasi ulang. Berjalan di thread sendiri;
 * UI membaca kemajuan lewat properti di bawah (polling), jadi aman saat layar berputar.
 */
object DiscImport {
    @Volatile var running = false
    @Volatile var done = 0L
    @Volatile var total = 0L
    @Volatile var cancel = false
    @Volatile private var result: Result? = null

    class Result(val serial: String?, val error: String?)

    fun discDir(ctx: Context) = File(ctx.applicationContext.filesDir, "disc")
    fun isoFile(ctx: Context) = File(discDir(ctx), "ufe3.iso")

    fun takeResult(): Result? {
        val r = result
        result = null
        return r
    }

    fun start(ctx: Context, uri: Uri) {
        if (running) return
        running = true
        cancel = false
        done = 0
        total = 0
        result = null
        val app = ctx.applicationContext
        Thread({
            val r = try {
                doImport(app, uri)
            } catch (t: Throwable) {
                AppLog.e("impor", t)
                Result(null, "Gagal menyalin: ${t.message ?: t.javaClass.simpleName}")
            }
            result = r
            running = false
        }, "disc-import").start()
    }

    fun remove(ctx: Context) {
        isoFile(ctx).delete()
        File(discDir(ctx), "ufe3.iso.part").delete()
        Settings.get(ctx).remove("disc_serial", "disc_size", "disc_name")
    }

    private fun fail(msg: String) = Result(null, msg)

    /** Pesan galat berbahasa Indonesia; null jika disc valid. */
    private fun explain(r: IsoCheck.Res): String? {
        if (r.serial != null) return null
        return when (r.code) {
            "READ" -> "Berkas tidak bisa dibaca secara acak. Pindahkan dulu ke penyimpanan HP (bukan cloud), lalu pilih lagi."
            "NOT_ISO" -> "Ini bukan file ISO PS2 (sektor 2048 byte). Format .bin/.cue atau terkompres (.chd, .cso, .zip) belum didukung."
            "NO_CNF", "NO_BOOT" -> "Disc tidak punya SYSTEM.CNF yang valid, jadi bukan disc PS2."
            "WRONG" -> "Disc ini (${r.detail}) bukan Ultraman Fighting Evolution 3 (${IsoCheck.SUPPORTED_SERIALS})."
            else -> "Disc tidak dikenali."
        }
    }

    private fun querySize(cr: ContentResolver, uri: Uri): Long {
        cr.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.SIZE)
                if (i >= 0 && !c.isNull(i)) return c.getLong(i)
            }
        }
        return 0L
    }

    private fun queryName(cr: ContentResolver, uri: Uri): String {
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && !c.isNull(i)) return c.getString(i)
            }
        }
        return "disc.iso"
    }

    private fun doImport(ctx: Context, uri: Uri): Result {
        val cr = ctx.contentResolver
        val size = querySize(cr, uri)
        total = size

        // 1) validasi sumber
        var pfd0: ParcelFileDescriptor? = null
        try {
            pfd0 = cr.openFileDescriptor(uri, "r")
        } catch (e: Exception) {
            AppLog.e("impor", e)
        }
        val pfd = pfd0 ?: return fail("Berkas tidak bisa dibuka.")
        val check = pfd.use { IsoCheck.check(it) }
        explain(check)?.let { return fail(it) }
        val serial = check.serial ?: return fail("Disc tidak dikenali.")

        // 2) cek ruang (salinan lama akan diganti)
        val dir = discDir(ctx)
        dir.mkdirs()
        val iso = isoFile(ctx)
        val part = File(dir, "ufe3.iso.part")
        part.delete()
        val free = dir.usableSpace + if (iso.exists()) iso.length() else 0L
        if (size > 0 && free < size + 64L * 1024 * 1024) {
            return fail("Ruang tidak cukup: butuh ${Ui.fmtBytes(size)}, tersedia ${Ui.fmtBytes(free)}. Kosongkan ruang lalu coba lagi.")
        }
        remove(ctx)

        // 3) salin
        val input = cr.openInputStream(uri) ?: return fail("Berkas tidak bisa dibuka.")
        input.use { ins ->
            FileOutputStream(part).use { out ->
                val buf = ByteArray(1 shl 20)
                while (true) {
                    if (cancel) {
                        part.delete()
                        return fail("Dibatalkan.")
                    }
                    val n = ins.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                }
                out.fd.sync()
            }
        }
        if (size > 0 && part.length() != size) {
            part.delete()
            return fail("Ukuran salinan tidak cocok dengan aslinya. Coba lagi.")
        }
        if (!part.renameTo(iso)) {
            part.delete()
            return fail("Tidak bisa menyimpan salinan disc.")
        }

        // 4) validasi ulang salinan
        val check2 = ParcelFileDescriptor.open(iso, ParcelFileDescriptor.MODE_READ_ONLY).use { IsoCheck.check(it) }
        explain(check2)?.let {
            iso.delete()
            return fail(it)
        }

        Settings.get(ctx).setAll(
            mapOf(
                "disc_serial" to serial,
                "disc_size" to iso.length().toString(),
                "disc_name" to queryName(cr, uri)
            )
        )
        AppLog.i("impor", "disc $serial disalin (${iso.length()} byte)")
        return Result(serial, null)
    }
}

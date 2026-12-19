package app.ufe3revived

import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.util.Locale

/**
 * Menyerahkan disc ke emulator PS2 (ARMSX2) lewat intent ACTION_VIEW + content URI dari IsoDocsProvider.
 * Urutan: komponen ARMSX2 yang dikenal -> aplikasi launcher yang namanya mengandung armsx2/pcsx2 -> galat jelas.
 */
object EmulatorLauncher {
    class Target(val pkg: String, val activity: String, val label: String)

    // Paket/activity yang dilaporkan untuk ARMSX2 (Play Store 2.x memakai com.armsx2.MainActivity).
    private val KNOWN = listOf(
        Triple("come.nanodata.armsx2", "com.armsx2.MainActivity", "ARMSX2"),
        Triple("come.nanodata.armsx2", "kr.co.iefriends.pcsx2.MainActivity", "ARMSX2"),
        Triple("come.nanodata.armsx2.debug", "com.armsx2.MainActivity", "ARMSX2 (Nightly)"),
        Triple("come.nanodata.armsx2.debug", "kr.co.iefriends.pcsx2.activities.MainActivity", "ARMSX2 (Nightly)")
    )

    fun isoUri(): Uri = DocumentsContract.buildDocumentUri(IsoDocsProvider.AUTHORITY, IsoDocsProvider.DOC_ID)

    fun candidates(ctx: Context): List<Target> {
        val pm = ctx.packageManager
        val out = ArrayList<Target>()
        fun add(pkg: String, act: String, label: String) {
            if (out.any { it.pkg == pkg && it.activity == act }) return
            try {
                pm.getActivityInfo(ComponentName(pkg, act), 0)
                out.add(Target(pkg, act, label))
            } catch (_: Exception) {
            }
        }
        for ((pkg, act, label) in KNOWN) add(pkg, act, label)

        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        try {
            for (ri in pm.queryIntentActivities(main, 0)) {
                val p = ri.activityInfo.packageName
                val n = ri.activityInfo.name
                val key = (p + "/" + n).lowercase(Locale.ROOT)
                if (key.contains("armsx2") || key.contains("pcsx2") || key.contains("nethersx2") || key.contains("aethersx2")) {
                    add(p, n, ri.loadLabel(pm).toString())
                }
            }
        } catch (e: Exception) {
            AppLog.e("emu", e)
        }
        return out
    }

    private fun customTarget(ctx: Context, s: Settings): Target? {
        val pkg = s.get("emu_pkg", "").trim()
        if (pkg.isEmpty()) return null
        var act = s.get("emu_act", "").trim()
        if (act.isEmpty()) {
            act = ctx.packageManager.getLaunchIntentForPackage(pkg)?.component?.className ?: return null
        } else if (act.startsWith(".")) {
            act = pkg + act
        }
        return Target(pkg, act, pkg)
    }

    /** null = intent terkirim; selain itu pesan galat untuk ditampilkan. */
    fun launch(activity: Activity, s: Settings): String? {
        if (!DiscImport.isoFile(activity).exists()) return "Disc belum diimpor."
        val uri = isoUri()
        val mode = s.get("emu_mode", "auto")
        if (mode == "chooser") return chooser(activity, uri)

        val targets = if (mode == "custom") listOfNotNull(customTarget(activity, s)) else candidates(activity)
        if (targets.isEmpty()) {
            return if (mode == "custom") "Emulator kustom belum diatur atau tidak ditemukan."
            else "ARMSX2 tidak ditemukan. Pasang ARMSX2 dulu, atau ubah \"Cara membuka\" di Pengaturan."
        }
        var last = ""
        for (t in targets) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                activity.grantUriPermission(t.pkg, uri, flags)
                val i = Intent(Intent.ACTION_VIEW)
                i.component = ComponentName(t.pkg, t.activity)
                i.data = uri
                i.clipData = ClipData.newRawUri("disc", uri)
                i.addFlags(
                    flags or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
                AppLog.i("emu", "meluncurkan ${t.pkg}/${t.activity} dengan $uri")
                activity.startActivity(i)
                return null
            } catch (e: Exception) {
                AppLog.e("emu", e)
                last = "${t.pkg}: ${e.javaClass.simpleName}"
            }
        }
        return "Gagal membuka emulator ($last). Coba \"Pilih aplikasi\" di Pengaturan, atau bagikan log dari Bantuan."
    }

    private fun chooser(activity: Activity, uri: Uri): String? {
        return try {
            val i = Intent(Intent.ACTION_VIEW)
            i.setDataAndType(uri, "application/x-iso9660-image")
            i.clipData = ClipData.newRawUri("disc", uri)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity.startActivity(Intent.createChooser(i, "Buka disc dengan"))
            null
        } catch (e: Exception) {
            AppLog.e("emu", e)
            "Tidak ada aplikasi yang bisa membuka disc."
        }
    }
}

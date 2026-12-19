package app.ufe3revived

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Peluncur: impor disc, buka game lewat ARMSX2, pengaturan, bantuan. UI dibangun lewat kode. */
class LauncherActivity : Activity() {
    private enum class Page { MAIN, SETTINGS, HELP }

    private lateinit var settings: Settings
    private lateinit var body: LinearLayout
    private val navButtons = LinkedHashMap<Page, TextView>()
    private var page = Page.MAIN
    private var settingsTab = 0
    private var message: String? = null
    private var progressBar: ProgressBar? = null
    private var progressText: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    private val poll = object : Runnable {
        override fun run() {
            val still = DiscImport.running
            if (still) updateProgress() else finishImport()
            if (still) handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReport.install(this)
        settings = Settings.get(this)
        buildShell()
    }

    override fun onResume() {
        super.onResume()
        render()
        handler.removeCallbacks(poll)
        handler.post(poll)
    }

    override fun onPause() {
        handler.removeCallbacks(poll)
        super.onPause()
    }

    // ---------- kerangka ----------
    private fun buildShell() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Warna.navy)
        root.fitsSystemWindows = true

        val title = SpannableString("UFE3 Revived")
        title.setSpan(ForegroundColorSpan(Warna.aksen), 5, 12, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val header = Ui.text(this, title, 24f, Warna.teks, true)
        header.setPadding(dp(20), dp(16), dp(20), dp(4))
        root.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))

        val scroll = ScrollView(this)
        body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(16), dp(12), dp(16), dp(16))
        scroll.addView(body, FrameLayout.LayoutParams(MATCH, WRAP))
        root.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(Warna.panel)
        val items = listOf(Page.MAIN to "Main", Page.SETTINGS to "Pengaturan", Page.HELP to "Bantuan")
        for ((p, label) in items) {
            val b = Ui.text(this, label, 14f, Warna.redup, true)
            b.gravity = Gravity.CENTER
            b.setPadding(0, dp(14), 0, dp(14))
            b.isClickable = true
            b.setOnClickListener {
                page = p
                render()
            }
            navButtons[p] = b
            nav.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        root.addView(nav, LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(root)
    }

    private fun add(v: View, gap: Int = 10) {
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.bottomMargin = dp(gap)
        body.addView(v, lp)
    }

    private fun render() {
        progressBar = null
        progressText = null
        body.removeAllViews()
        for ((p, b) in navButtons) b.setTextColor(if (p == page) Warna.aksen else Warna.redup)
        when (page) {
            Page.MAIN -> renderMain()
            Page.SETTINGS -> renderSettings()
            Page.HELP -> renderHelp()
        }
    }

    // ---------- halaman utama ----------
    private fun renderMain() {
        val discOk = DiscImport.isoFile(this).exists() &&
                IsoCheck.isSupportedSerial(settings.get("disc_serial", ""))

        message?.let { m ->
            val c = Ui.card(this)
            c.addView(Ui.text(this, m, 14f, Warna.bahaya))
            c.addView(Ui.text(this, "Ketuk untuk menutup.", 12f, Warna.redup))
            c.setOnClickListener {
                message = null
                render()
            }
            add(c)
        }

        when {
            DiscImport.running -> addImportCard()
            discOk -> addReadyCard()
            else -> addFirstCard()
        }

        if (settings.get("emu_mode", "auto") == "auto" && EmulatorLauncher.candidates(this).isEmpty()) {
            addEmulatorMissingCard()
        }
    }

    private fun addFirstCard() {
        val c = Ui.card(this)
        c.addView(Ui.text(this, "Satu langkah ke arena", 20f, Warna.teks, true))
        val lead = Ui.text(
            this,
            "Pilih file .iso Ultraman Fighting Evolution 3 (NTSC-J, ${IsoCheck.SUPPORTED_SERIALS}) milikmu dari pengelola file. " +
                    "Disc diperiksa, disalin sekali ke dalam aplikasi, lalu dibuka lewat emulator PS2 ARMSX2. Tidak ada data yang dikirim ke mana pun.",
            14f, Warna.redup
        )
        lead.setPadding(0, dp(8), 0, dp(10))
        c.addView(lead)
        c.addView(Ui.text(this, "Ruang kosong tersedia: ${Ui.fmtBytes(filesDir.usableSpace)}", 13f, Warna.redup))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(14)
        c.addView(Ui.button(this, "Pilih file disc (.iso)", true) { pickDisc() }, lp)
        add(c)
    }

    private fun addReadyCard() {
        val c = Ui.card(this)
        c.addView(Ui.text(this, "Siap bertarung", 20f, Warna.teks, true))
        val size = settings.get("disc_size", "0").toLongOrNull() ?: 0L
        val emu = when (settings.get("emu_mode", "auto")) {
            "chooser" -> "pilih aplikasi saat mulai"
            "custom" -> settings.get("emu_pkg", "kustom").ifEmpty { "kustom" }
            else -> EmulatorLauncher.candidates(this).firstOrNull()?.label ?: "belum terpasang"
        }
        val info = Ui.text(
            this,
            "Disc: ${settings.get("disc_serial", "")} \u2022 ${Ui.fmtBytes(size)}\nEmulator: $emu",
            13f, Warna.redup
        )
        info.setPadding(0, dp(8), 0, dp(14))
        c.addView(info)
        c.addView(Ui.button(this, "MULAI", true) { startGame() }, LinearLayout.LayoutParams(MATCH, WRAP))
        add(c)
    }

    private fun startGame() {
        val err = EmulatorLauncher.launch(this, settings)
        if (err != null) {
            message = err
            render()
        }
    }

    private fun addEmulatorMissingCard() {
        val c = Ui.card(this)
        c.addView(Ui.text(this, "ARMSX2 belum terpasang", 16f, Warna.aksen, true))
        val t = Ui.text(
            this,
            "Game dijalankan oleh emulator PS2 ARMSX2 (open source). Pasang ARMSX2, lalu pasang BIOS PS2 dari konsol milikmu sendiri di pengaturan ARMSX2. Setelah itu kembali ke sini dan tekan MULAI.",
            13f, Warna.redup
        )
        t.setPadding(0, dp(6), 0, dp(12))
        c.addView(t)
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.bottomMargin = dp(8)
        c.addView(Ui.button(this, "Unduh dari GitHub") { openUrl("https://github.com/ARMSX2/ARMSX2/releases") }, lp)
        c.addView(Ui.button(this, "Buka di Play Store") {
            openUrl("https://play.google.com/store/apps/details?id=come.nanodata.armsx2")
        }, LinearLayout.LayoutParams(MATCH, WRAP))
        add(c)
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "Tidak bisa membuka tautan.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addImportCard() {
        val c = Ui.card(this)
        c.addView(Ui.text(this, "Memeriksa dan menyalin disc\u2026", 18f, Warna.teks, true))
        val note = Ui.text(this, "Biarkan aplikasi tetap terbuka. Proses ini hanya sekali.", 13f, Warna.redup)
        note.setPadding(0, dp(6), 0, dp(12))
        c.addView(note)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 1000
        c.addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))
        val txt = Ui.text(this, "", 13f, Warna.redup)
        txt.setPadding(0, dp(6), 0, dp(12))
        c.addView(txt)
        c.addView(Ui.button(this, "Batal") { DiscImport.cancel = true }, LinearLayout.LayoutParams(MATCH, WRAP))
        progressBar = bar
        progressText = txt
        updateProgress()
        add(c)
    }

    private fun updateProgress() {
        val done = DiscImport.done
        val total = DiscImport.total
        progressBar?.let {
            it.isIndeterminate = total <= 0
            if (total > 0) it.progress = (done * 1000 / total).toInt()
        }
        progressText?.text = if (total > 0) "${Ui.fmtBytes(done)} dari ${Ui.fmtBytes(total)}" else Ui.fmtBytes(done)
    }

    private fun finishImport() {
        val r = DiscImport.takeResult() ?: return
        message = r.error
        render()
    }

    // ---------- pilih disc ----------
    @Suppress("DEPRECATION")
    private fun pickDisc() {
        if (DiscImport.running) return
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivityForResult(i, REQ_DISC)
        } catch (e: Exception) {
            message = "Perangkat ini tidak punya pemilih file."
            render()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_DISC && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            message = null
            DiscImport.start(this, uri)
            render()
            handler.removeCallbacks(poll)
            handler.post(poll)
        }
    }

    private fun shareLog() {
        try {
            LogShare.share(this)
        } catch (e: Exception) {
            Toast.makeText(this, "Tidak bisa membagikan log.", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- pengaturan ----------
    private fun renderSettings() {
        val tabs = LinearLayout(this)
        tabs.orientation = LinearLayout.HORIZONTAL
        listOf("Emulator", "Disc").forEachIndexed { i, name ->
            val chip = Ui.chip(this, name, i == settingsTab)
            chip.setOnClickListener {
                settingsTab = i
                render()
            }
            val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
            lp.marginEnd = dp(6)
            tabs.addView(chip, lp)
        }
        add(tabs, 12)
        if (settingsTab == 0) renderEmulatorTab() else renderDiscTab()
    }

    private fun renderEmulatorTab() {
        val opts = listOf("auto" to "Otomatis", "chooser" to "Pilih aplikasi", "custom" to "Kustom")
        val btn = Ui.chip(this, opts.firstOrNull { it.first == settings.get("emu_mode", "auto") }?.second ?: "Otomatis")
        btn.setOnClickListener {
            val cur = settings.get("emu_mode", "auto")
            val i = opts.indexOfFirst { it.first == cur }
            settings.set("emu_mode", opts[(i + 1) % opts.size].first)
            render()
        }
        add(row("Cara membuka", "Otomatis memakai ARMSX2. Pilih aplikasi menampilkan daftar emulator.", btn))

        val found = EmulatorLauncher.candidates(this)
        val c = Ui.card(this)
        c.addView(Ui.text(this, "Emulator terdeteksi", 15f, Warna.teks, true))
        val list = if (found.isEmpty()) "Tidak ada. Pasang ARMSX2 atau atur emulator kustom."
        else found.joinToString("\n") { "${it.label}  (${it.pkg})" }
        c.addView(Ui.text(this, list, 13f, Warna.redup))
        add(c)

        val custom = settings.get("emu_pkg", "")
        add(Ui.button(this, if (custom.isEmpty()) "Atur emulator kustom" else "Kustom: $custom") { showCustomDialog() })
    }

    private fun showCustomDialog() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)
        val pkg = EditText(this)
        pkg.hint = "Nama paket, mis. come.nanodata.armsx2"
        pkg.setText(settings.get("emu_pkg", ""))
        pkg.setSingleLine()
        pkg.setTextColor(Warna.teks)
        pkg.setHintTextColor(Warna.redup)
        val act = EditText(this)
        act.hint = "Nama activity (boleh kosong)"
        act.setText(settings.get("emu_act", ""))
        act.setSingleLine()
        act.setTextColor(Warna.teks)
        act.setHintTextColor(Warna.redup)
        box.addView(pkg, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(act, LinearLayout.LayoutParams(MATCH, WRAP))
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Emulator kustom")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                settings.setAll(
                    mapOf(
                        "emu_pkg" to pkg.text.toString().trim(),
                        "emu_act" to act.text.toString().trim(),
                        "emu_mode" to "custom"
                    )
                )
                render()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun renderDiscTab() {
        val has = DiscImport.isoFile(this).exists()
        val c = Ui.card(this)
        if (has) {
            val size = settings.get("disc_size", "0").toLongOrNull() ?: 0L
            c.addView(Ui.text(this, "Disc terpasang", 16f, Warna.teks, true))
            c.addView(Ui.text(this, "${settings.get("disc_serial", "?")} \u2022 ${Ui.fmtBytes(size)}\n${settings.get("disc_name", "")}", 13f, Warna.redup))
        } else {
            c.addView(Ui.text(this, "Belum ada disc", 16f, Warna.teks, true))
            c.addView(Ui.text(this, "Pilih file .iso milikmu dari pengelola file.", 13f, Warna.redup))
        }
        add(c)
        add(Ui.button(this, if (has) "Ganti disc" else "Pilih file disc (.iso)", !has) { pickDisc() })
        if (has) {
            add(Ui.button(this, "Hapus disc dari aplikasi") {
                AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Hapus disc dari aplikasi?")
                    .setMessage("Salinan di dalam aplikasi dihapus. File aslimu tidak tersentuh.")
                    .setPositiveButton("Hapus") { _, _ ->
                        DiscImport.remove(this)
                        render()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            })
        }
    }

    private fun row(title: String, hint: String?, right: View): View {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(16), dp(12), dp(16), dp(12))
        r.background = Ui.round(this, Warna.panel, 14, Warna.garis)
        val left = LinearLayout(this)
        left.orientation = LinearLayout.VERTICAL
        left.addView(Ui.text(this, title, 15f, Warna.teks, true))
        if (hint != null) left.addView(Ui.text(this, hint, 12f, Warna.redup))
        val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
        lp.marginEnd = dp(12)
        r.addView(left, lp)
        r.addView(right)
        return r
    }

    // ---------- bantuan ----------
    @Suppress("DEPRECATION")
    private fun renderHelp() {
        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            "?"
        }
        val c = Ui.card(this)
        c.addView(Ui.text(this, "Cara pakai", 18f, Warna.teks, true))
        val steps = Ui.text(
            this,
            "1. Pasang ARMSX2 dan pasang BIOS PS2 milikmu di pengaturan ARMSX2 (sekali saja).\n" +
                    "2. Di Main, pilih file .iso Ultraman Fighting Evolution 3 (NTSC-J). Tunggu pemeriksaan dan penyalinan.\n" +
                    "3. Tekan MULAI. ARMSX2 terbuka dan memutar disc. Kontrol sentuh, gamepad, dan grafis diatur di ARMSX2.",
            14f, Warna.redup
        )
        steps.setPadding(0, dp(8), 0, 0)
        c.addView(steps)
        add(c)

        val n = Ui.card(this)
        n.addView(Ui.text(this, "Jika ARMSX2 hanya membuka perpustakaannya", 16f, Warna.teks, true))
        val t = Ui.text(
            this,
            "Pastikan BIOS sudah terpasang. Jika game tetap tidak mulai, tambahkan file ISO asli secara manual di ARMSX2 (simpan file aslinya), lalu bagikan log di bawah agar cara peluncurannya bisa disesuaikan dengan versi ARMSX2-mu.",
            14f, Warna.redup
        )
        t.setPadding(0, dp(8), 0, 0)
        n.addView(t)
        add(n)

        val l = Ui.card(this)
        l.addView(Ui.text(this, "Catatan", 16f, Warna.teks, true))
        val lt = Ui.text(
            this,
            "Aplikasi ini tidak menyertakan game, BIOS, maupun emulator. Gunakan salinan disc dan BIOS dari konsol milikmu sendiri. Format yang didukung: .iso (sektor 2048 byte).",
            14f, Warna.redup
        )
        lt.setPadding(0, dp(8), 0, 0)
        l.addView(lt)
        add(l)

        add(Ui.text(this, "UFE3 Revived $ver", 13f, Warna.redup))
        add(Ui.button(this, "Bagikan file log") { shareLog() })
    }

    private companion object {
        const val REQ_DISC = 41
    }
}

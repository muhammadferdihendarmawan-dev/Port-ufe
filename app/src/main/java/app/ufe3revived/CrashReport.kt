package app.ufe3revived

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Log sederhana ke filesDir/logs/ufe3.log (maks ~512 KB, lalu dikosongkan). */
object AppLog {
    private var file: File? = null

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val dir = File(ctx.applicationContext.filesDir, "logs")
        dir.mkdirs()
        val f = File(dir, "ufe3.log")
        try {
            if (f.length() > 512 * 1024) f.writeText("")
        } catch (_: Exception) {
        }
        file = f
    }

    fun i(tag: String, msg: String) {
        Log.i("ufe3", "$tag: $msg")
        append("I", tag, msg)
    }

    fun e(tag: String, t: Throwable) {
        Log.e("ufe3", tag, t)
        append("E", tag, Log.getStackTraceString(t))
    }

    @Synchronized
    private fun append(level: String, tag: String, msg: String) {
        val f = file ?: return
        try {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            f.appendText("$stamp $level/$tag: $msg\n")
        } catch (_: Exception) {
        }
    }
}

object CrashReport {
    @Volatile
    private var installed = false

    @Suppress("DEPRECATION")
    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        AppLog.init(app)
        val ver = try {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName
        } catch (_: Exception) {
            "?"
        }
        AppLog.i("sistem", "UFE3 Revived $ver | ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            AppLog.e("crash", e)
            prev?.uncaughtException(t, e)
        }
    }
}

object LogShare {
    fun share(ctx: Context) {
        AppLog.init(ctx)
        val uri = Uri.parse("content://app.ufe3revived.logs/ufe3.log")
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Log UFE3 Revived")
            clipData = ClipData.newRawUri("log", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Bagikan log")
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(chooser)
    }
}

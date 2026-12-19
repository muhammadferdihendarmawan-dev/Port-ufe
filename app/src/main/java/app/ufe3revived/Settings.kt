package app.ufe3revived

import android.content.Context
import java.io.File

/**
 * Pengaturan disimpan di filesDir/ufe3.ini (baris key=value) supaya inti native
 * bisa membacanya langsung. Kunci: scale, aspect, fps, perf, fps_counter, touch,
 * touch_opacity, touch_size, vibration, disc_serial, disc_size, disc_name.
 */
class Settings private constructor(private val file: File) {
    private val map = LinkedHashMap<String, String>()

    init {
        load()
    }

    @Synchronized
    fun get(key: String, def: String): String = map[key] ?: def

    @Synchronized
    fun int(key: String, def: Int): Int = map[key]?.toIntOrNull() ?: def

    @Synchronized
    fun bool(key: String, def: Boolean): Boolean = when (map[key]) {
        "1", "true", "on" -> true
        "0", "false", "off" -> false
        else -> def
    }

    @Synchronized
    fun set(key: String, value: String) {
        map[key] = value
        save()
    }

    @Synchronized
    fun setAll(pairs: Map<String, String>) {
        map.putAll(pairs)
        save()
    }

    @Synchronized
    fun remove(vararg keys: String) {
        for (k in keys) map.remove(k)
        save()
    }

    private fun load() {
        if (!file.exists()) return
        try {
            file.forEachLine { line ->
                val t = line.trim()
                if (t.isEmpty() || t.startsWith("#")) return@forEachLine
                val i = t.indexOf('=')
                if (i > 0) map[t.substring(0, i).trim()] = t.substring(i + 1).trim()
            }
        } catch (e: Exception) {
            AppLog.e("settings", e)
        }
    }

    private fun save() {
        try {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(buildString {
                append("# UFE3 Revived - dibuat otomatis\n")
                for ((k, v) in map) append(k).append('=').append(v).append('\n')
            })
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (e: Exception) {
            AppLog.e("settings", e)
        }
    }

    companion object {
        @Volatile
        private var inst: Settings? = null

        fun get(ctx: Context): Settings = inst ?: synchronized(this) {
            inst ?: Settings(iniFile(ctx)).also { inst = it }
        }

        fun iniFile(ctx: Context): File = File(ctx.applicationContext.filesDir, "ufe3.ini")
    }
}

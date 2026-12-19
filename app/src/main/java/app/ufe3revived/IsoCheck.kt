package app.ufe3revived

import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import java.io.FileDescriptor

/**
 * Memeriksa disc PS2 (ISO 2048 byte/sektor): membaca ISO9660, SYSTEM.CNF, lalu
 * mencocokkan serial BOOT2 dengan UFE3 (NTSC-J). Padanan Kotlin dari validator C++ yang sudah diuji.
 */
object IsoCheck {
    const val SERIAL = "SLPS-25421"
    const val SERIAL_25441 = "SLPS-25441"
    const val SUPPORTED_SERIALS = "$SERIAL / $SERIAL_25441"
    private const val SECTOR = 2048

    /** serial != null berarti disc valid; selain itu code = READ | NOT_ISO | NO_CNF | NO_BOOT | WRONG. */
    class Res(val serial: String?, val code: String = "", val detail: String = "")

    fun isSupportedSerial(serial: String?): Boolean =
        serial == SERIAL || serial == SERIAL_25441

    fun check(pfd: ParcelFileDescriptor): Res = check(pfd.fileDescriptor)

    private fun readAt(fd: FileDescriptor, offset: Long, buf: ByteArray, len: Int): Boolean {
        var done = 0
        try {
            while (done < len) {
                val n = Os.pread(fd, buf, done, len - done, offset + done)
                if (n <= 0) return false
                done += n
            }
        } catch (e: ErrnoException) {
            return false
        }
        return true
    }

    private fun le32(b: ByteArray, o: Int): Long =
        ((b[o].toLong() and 0xFF) or
                ((b[o + 1].toLong() and 0xFF) shl 8) or
                ((b[o + 2].toLong() and 0xFF) shl 16) or
                ((b[o + 3].toLong() and 0xFF) shl 24))

    private fun normalize(raw: String): String {
        val sb = StringBuilder()
        for (c in raw) {
            when {
                c == '_' -> sb.append('-')
                c == '.' || c == ' ' || c == '\t' -> Unit
                else -> sb.append(c.uppercaseChar())
            }
        }
        return sb.toString()
    }

    private fun check(fd: FileDescriptor): Res {
        val pvd = ByteArray(SECTOR)
        if (!readAt(fd, 16L * SECTOR, pvd, SECTOR)) return Res(null, "READ")
        if (pvd[0].toInt() != 1 || String(pvd, 1, 5, Charsets.US_ASCII) != "CD001") return Res(null, "NOT_ISO")

        val rootLba = le32(pvd, 156 + 2)
        val rootLen = le32(pvd, 156 + 10)
        if (rootLen == 0L || rootLen > (1L shl 20)) return Res(null, "NOT_ISO")

        val dir = ByteArray(rootLen.toInt())
        if (!readAt(fd, rootLba * SECTOR, dir, dir.size)) return Res(null, "READ")

        var cnfLba = 0L
        var cnfLen = 0L
        var found = false
        var pos = 0
        while (pos < dir.size) {
            val len = dir[pos].toInt() and 0xFF
            if (len == 0) {
                pos = (pos / SECTOR + 1) * SECTOR
                continue
            }
            if (len < 34 || pos + len > dir.size) break
            val nameLen = dir[pos + 32].toInt() and 0xFF
            if (33 + nameLen <= len) {
                val name = String(dir, pos + 33, nameLen, Charsets.US_ASCII)
                if (name == "SYSTEM.CNF;1" || name == "SYSTEM.CNF") {
                    cnfLba = le32(dir, pos + 2)
                    cnfLen = le32(dir, pos + 10)
                    found = true
                    break
                }
            }
            pos += len
        }
        if (!found || cnfLen == 0L) return Res(null, "NO_CNF")

        val n = minOf(cnfLen, 4096L).toInt()
        val buf = ByteArray(n)
        if (!readAt(fd, cnfLba * SECTOR, buf, n)) return Res(null, "READ")
        val cnf = String(buf, Charsets.US_ASCII)

        val boot = cnf.indexOf("BOOT2")
        if (boot < 0) return Res(null, "NO_BOOT")
        val eq = cnf.indexOf('=', boot)
        if (eq < 0) return Res(null, "NO_BOOT")
        var eol = cnf.indexOfAny(charArrayOf('\r', '\n'), eq)
        if (eol < 0) eol = cnf.length
        var v = cnf.substring(eq + 1, eol)
        val cut = v.lastIndexOfAny(charArrayOf('\\', ':', '/'))
        if (cut >= 0) v = v.substring(cut + 1)
        val semi = v.indexOf(';')
        if (semi >= 0) v = v.substring(0, semi)

        val serial = normalize(v)
        if (serial.isEmpty()) return Res(null, "NO_BOOT")
        if (!isSupportedSerial(serial)) return Res(null, "WRONG", serial)
        return Res(serial)
    }
}

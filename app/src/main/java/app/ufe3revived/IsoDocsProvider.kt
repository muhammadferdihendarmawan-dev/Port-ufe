package app.ufe3revived

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import java.io.File
import java.io.FileNotFoundException

/**
 * Menyajikan salinan disc sebagai satu "dokumen" read-only supaya emulator bisa membukanya
 * lewat content URI tanpa izin penyimpanan. Tidak punya root, jadi tidak muncul di aplikasi File.
 */
class IsoDocsProvider : DocumentsProvider() {
    companion object {
        const val AUTHORITY = "app.ufe3revived.docs"
        const val DOC_ID = "ufe3.iso"
        private val DOC_COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS, Document.COLUMN_SIZE
        )
    }

    override fun onCreate(): Boolean = true

    private fun isoFile(documentId: String): File {
        val c = context ?: throw FileNotFoundException()
        val f = DiscImport.isoFile(c)
        if (documentId != DOC_ID || !f.exists()) throw FileNotFoundException("Disc tidak ada")
        return f
    }

    override fun queryRoots(projection: Array<out String>?): Cursor =
        MatrixCursor(if (projection != null) arrayOf(*projection) else arrayOf(Root.COLUMN_ROOT_ID))

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val f = isoFile(documentId)
        val cols: Array<String> = if (projection != null) arrayOf(*projection) else DOC_COLUMNS
        val cursor = MatrixCursor(cols)
        val row = cursor.newRow()
        for (col in cols) {
            val value: Any? = when (col) {
                Document.COLUMN_DOCUMENT_ID -> DOC_ID
                Document.COLUMN_MIME_TYPE -> "application/x-iso9660-image"
                Document.COLUMN_DISPLAY_NAME -> "ufe3.iso"
                Document.COLUMN_LAST_MODIFIED -> f.lastModified()
                Document.COLUMN_FLAGS -> 0
                Document.COLUMN_SIZE -> f.length()
                else -> null
            }
            row.add(col, value)
        }
        return cursor
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor = MatrixCursor(if (projection != null) arrayOf(*projection) else DOC_COLUMNS)

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        val f = isoFile(documentId)
        if (mode.contains('w') || mode.contains('a')) throw SecurityException("Hanya baca")
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }
}

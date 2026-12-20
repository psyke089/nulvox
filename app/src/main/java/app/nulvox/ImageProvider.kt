package app.nulvox

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID

// Keep just the current share, including while the chooser opens its preview.
// A recipient that already opened its pipe can finish reading after expiry.
class ImageProvider : ContentProvider() {
    companion object {
        @Volatile private var current: Pair<Uri, ByteArray>? = null

        internal fun publish(png: ByteArray): Uri {
            val uri = Uri.parse("content://app.nulvox.image/${UUID.randomUUID()}/Nulvox.png")
            current = uri to png
            Handler(Looper.getMainLooper()).postDelayed({ discard(uri) }, 5 * 60_000L)
            return uri
        }

        internal fun discard(uri: Uri?) {
            if (current?.first == uri) current = null
        }
    }

    private fun image(uri: Uri) = current?.takeIf { it.first == uri }?.second
    override fun onCreate() = true
    override fun getType(uri: Uri) = "image/png"

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val bytes = image(uri) ?: return null
        val values = mapOf(OpenableColumns.DISPLAY_NAME to "Nulvox.png", OpenableColumns.SIZE to bytes.size)
        val columns = projection?.filter { it in values } ?: values.keys.toList()
        return MatrixCursor(columns.toTypedArray()).apply { addRow(columns.map { values[it] }) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val png = image(uri)?.takeIf { mode == "r" } ?: throw FileNotFoundException()
        return openPipeHelper(uri, "image/png", null, png) { fd, _, _, _, data ->
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(fd).use { it.write(data) }
            } catch (_: IOException) {
                // The chooser may close a preview early.
            }
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
}

package com.wakanakinme.aiservise.record

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.wakanakinme.aiservise.core.Dbg
import java.io.File
import java.io.IOException

/** Creates, publishes, and cleans up video recording output targets. */
object StorageTarget {
    const val DEFAULT_DIR = "Wakana Kinme"

    class Doc(
        @JvmField val uri: Uri,
        @JvmField val pfd: ParcelFileDescriptor,
        @JvmField val name: String,
        val mediaStore: Boolean,
        @JvmField val fellBack: Boolean,
        val file: File? = null
    )

    @JvmStatic
    @Throws(IOException::class)
    fun create(c: Context, treeUri: String?, displayName: String): Doc {
        var fell = false
        if (!treeUri.isNullOrEmpty()) {
            try {
                return createInTree(c, Uri.parse(treeUri), displayName)
            } catch (e: Exception) {
                Dbg.d("rec", "folder pilihan gagal, pakai folder bawaan: $e")
                fell = true
            }
        }
        return if (Build.VERSION.SDK_INT < 29) createLegacy(displayName, fell)
        else createInMovies(c, displayName, fell)
    }

    @Suppress("DEPRECATION")
    @Throws(IOException::class)
    private fun createLegacy(displayName: String, fell: Boolean): Doc {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            DEFAULT_DIR
        )
        if (!dir.isDirectory && !dir.mkdirs()) {
            throw IOException("Folder Movies/$DEFAULT_DIR tidak bisa dibuat (izin penyimpanan?)")
        }
        var f = File(dir, displayName)
        var i = 2
        while (f.exists() && i < 1000) {
            f = File(dir, displayName.replace(".mp4", "_$i.mp4"))
            i++
        }
        return try {
            val pfd = ParcelFileDescriptor.open(
                f,
                ParcelFileDescriptor.MODE_READ_WRITE or
                    ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE
            )
            Doc(Uri.fromFile(f), pfd, f.name, false, fell, f)
        } catch (e: Exception) {
            throw IOException("Tidak bisa membuat file: ${e.message}")
        }
    }

    @Throws(IOException::class)
    private fun createInMovies(c: Context, displayName: String, fell: Boolean): Doc {
        val r = c.contentResolver
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$DEFAULT_DIR")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = r.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v)
            ?: throw IOException("MediaStore menolak membuat file")
        val pfd = try {
            r.openFileDescriptor(uri, "rw")
        } catch (e: Exception) {
            try {
                r.delete(uri, null, null)
            } catch (_: Exception) {
            }
            throw IOException("Tidak bisa membuka file: ${e.message}")
        }
        if (pfd == null) {
            try {
                r.delete(uri, null, null)
            } catch (_: Exception) {
            }
            throw IOException("Tidak bisa membuka file")
        }
        return Doc(uri, pfd, displayName, true, fell)
    }

    @Throws(IOException::class)
    private fun createInTree(c: Context, tree: Uri, displayName: String): Doc {
        val r = c.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree)
        )
        val doc = DocumentsContract.createDocument(r, parent, "video/mp4", displayName)
            ?: throw IOException("Folder menolak membuat file")
        val pfd = try {
            r.openFileDescriptor(doc, "rw")
        } catch (e: Exception) {
            try {
                DocumentsContract.deleteDocument(r, doc)
            } catch (_: Exception) {
            }
            throw IOException("Tidak bisa membuka file: ${e.message}")
        } ?: throw IOException("Tidak bisa membuka file")
        return Doc(doc, pfd, displayName, false, false)
    }

    @JvmStatic
    fun close(d: Doc?) {
        if (d == null) return
        try {
            d.pfd.close()
        } catch (_: Exception) {
        }
    }

    @JvmStatic
    fun publish(c: Context, d: Doc?) {
        if (d?.file != null) {
            try {
                MediaScannerConnection.scanFile(
                    c,
                    arrayOf(d.file.absolutePath),
                    arrayOf("video/mp4"),
                    null
                )
            } catch (_: Exception) {
            }
            return
        }
        if (d == null || !d.mediaStore) return
        try {
            val v = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            c.contentResolver.update(d.uri, v, null, null)
        } catch (e: Exception) {
            Dbg.d("rec", "publish gagal: $e")
        }
    }

    @JvmStatic
    fun delete(c: Context, d: Doc?) {
        if (d == null) return
        try {
            if (d.file != null) {
                d.file.delete()
                return
            }
            if (d.mediaStore) c.contentResolver.delete(d.uri, null, null)
            else DocumentsContract.deleteDocument(c.contentResolver, d.uri)
        } catch (_: Exception) {
        }
    }

    @JvmStatic
    fun label(treeUri: String?, savedLabel: String?): String {
        if (treeUri.isNullOrEmpty()) return "Movies/$DEFAULT_DIR (bawaan)"
        return if (savedLabel.isNullOrEmpty()) "Folder pilihan" else savedLabel
    }

    @JvmStatic
    fun labelFor(tree: Uri): String = try {
        val id = DocumentsContract.getTreeDocumentId(tree)
        val i = id.indexOf(':')
        val vol = if (i < 0) id else id.substring(0, i)
        val path = if (i < 0) "" else id.substring(i + 1)
        val root = if ("primary" == vol) "Penyimpanan internal" else "Penyimpanan lain ($vol)"
        if (path.isEmpty()) root else "$root/$path"
    } catch (_: Exception) {
        "Folder pilihan"
    }

    @JvmStatic
    fun treeUsable(c: Context, treeUri: String?): Boolean {
        if (treeUri.isNullOrEmpty()) return true
        return try {
            c.contentResolver.persistedUriPermissions.any {
                it.uri.toString() == treeUri && it.isWritePermission
            }
        } catch (_: Exception) {
            false
        }
    }

    @JvmStatic
    @Suppress("DEPRECATION")
    fun freeBytes(c: Context, treeUri: String?): Long = try {
        if (!treeUri.isNullOrEmpty()) {
            val id = DocumentsContract.getTreeDocumentId(Uri.parse(treeUri))
            if (!id.startsWith("primary")) -1L
            else StatFs(Environment.getExternalStorageDirectory().path).availableBytes
        } else {
            StatFs(Environment.getExternalStorageDirectory().path).availableBytes
        }
    } catch (_: Exception) {
        -1L
    }
}

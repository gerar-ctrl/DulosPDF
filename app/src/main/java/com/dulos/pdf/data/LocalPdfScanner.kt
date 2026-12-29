package com.dulos.pdf.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.dulos.pdf.model.DocumentSource
import com.dulos.pdf.model.PdfDocumentItem
import java.io.File

/**
 * Scans device local storage for PDF documents using MediaStore, SAF persisted URIs,
 * and optional external storage directory traversal when granted.
 */
class LocalPdfScanner(private val context: Context) {

    fun scanLocalPdfs(): List<PdfDocumentItem> {
        val discovered = LinkedHashMap<String, PdfDocumentItem>()

        // 1. Persisted SAF documents explicitly picked by the user
        scanPersistedSafUris(discovered)

        // 2. MediaStore PDFs (Downloads, Documents, external volumes)
        scanMediaStore(discovered)

        // 3. Direct filesystem scan when All Files Access (Android 11+) is granted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            scanExternalDirectories(discovered)
        }

        return discovered.values.sortedByDescending { it.lastModifiedMs }
    }

    fun resolveDocumentMetadata(uri: Uri, fallbackSource: DocumentSource = DocumentSource.SAF): PdfDocumentItem? {
        return try {
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Documento.pdf"
            var size = 0L
            var modified = System.currentTimeMillis()

            if (uri.scheme == "file") {
                val file = File(uri.path ?: return null)
                if (!file.exists() || !file.canRead()) return null
                name = file.name
                size = file.length()
                modified = file.lastModified()
            } else {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            name = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            size = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }

            PdfDocumentItem(
                uriString = uri.toString(),
                displayName = name,
                sizeBytes = size,
                lastModifiedMs = modified,
                source = fallbackSource
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun scanPersistedSafUris(out: MutableMap<String, PdfDocumentItem>) {
        val persisted = try {
            context.contentResolver.persistedUriPermissions
        } catch (_: Exception) {
            emptyList()
        }

        for (perm in persisted) {
            if (!perm.isReadPermission) continue
            val uri = perm.uri
            val item = resolveDocumentMetadata(uri, DocumentSource.SAF) ?: continue
            if (isPdfFile(item.displayName, uri)) {
                out[item.uriString] = item
            }
        }
    }

    private fun scanMediaStore(out: MutableMap<String, PdfDocumentItem>) {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )

        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} = ? OR LOWER(${MediaStore.Files.FileColumns.DISPLAY_NAME}) LIKE ?"
        val selectionArgs = arrayOf("application/pdf", "%.pdf")
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    val modifiedSec = cursor.getLong(modCol)
                    if (size <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val uriStr = contentUri.toString()
                    out.putIfAbsent(
                        uriStr,
                        PdfDocumentItem(
                            uriString = uriStr,
                            displayName = name,
                            sizeBytes = size,
                            lastModifiedMs = modifiedSec * 1000L,
                            source = DocumentSource.MEDIA_STORE
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet; SAF and MediaStore Downloads remain functional.
        } catch (_: Exception) {
            // Avoid crashing on OEM-specific MediaStore quirks.
        }
    }

    private fun scanExternalDirectories(out: MutableMap<String, PdfDocumentItem>) {
        val seenNameSize = out.values.map { "${it.displayName.lowercase()}|${it.sizeBytes}" }.toMutableSet()
        val roots = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            Environment.getExternalStorageDirectory()
        ).distinctBy { it.absolutePath }

        for (root in roots) {
            if (!root.exists() || !root.canRead()) continue
            walkLimited(root, maxDepth = 4) { file ->
                if (file.isFile && file.name.endsWith(".pdf", ignoreCase = true) && file.length() > 0L) {
                    val key = "${file.name.lowercase()}|${file.length()}"
                    if (seenNameSize.add(key)) {
                        val uriStr = Uri.fromFile(file).toString()
                        out.putIfAbsent(
                            uriStr,
                            PdfDocumentItem(
                                uriString = uriStr,
                                displayName = file.name,
                                sizeBytes = file.length(),
                                lastModifiedMs = file.lastModified(),
                                source = DocumentSource.MEDIA_STORE
                            )
                        )
                    }
                }
            }
        }
    }

    private fun walkLimited(dir: File, maxDepth: Int, onFile: (File) -> Unit) {
        if (maxDepth < 0) return
        val name = dir.name
        if (name.startsWith(".") || name == "Android") return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                walkLimited(child, maxDepth - 1, onFile)
            } else {
                onFile(child)
            }
        }
    }

    private fun isPdfFile(displayName: String, uri: Uri): Boolean {
        if (displayName.endsWith(".pdf", ignoreCase = true)) return true
        val mime = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        return mime == "application/pdf"
    }
}

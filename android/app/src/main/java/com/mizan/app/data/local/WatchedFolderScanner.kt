package com.mizan.app.data.local

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns

/**
 * Reads Gemini `mizan_import_v1` JSON/TXT files from a user-selected SAF folder (e.g. Downloads/Mizan)
 * or from a single opened document Uri, with zero dangerous legacy storage permissions on Android 15.
 */
class WatchedFolderScanner(context: Context) {

    private val appContext = context.applicationContext

    fun scanFolderForNewBatch(
        treeUriString: String,
        processedFingerprints: Set<String>,
    ): PendingImportBatch? {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
        )

        data class DocCandidate(
            val docId: String,
            val name: String,
            val lastModified: Long,
        )

        val candidates = mutableListOf<DocCandidate>()
        runCatching {
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                    val lastMod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L

                    if (docId.isNullOrBlank() || name.isNullOrBlank()) continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (size > MAX_FILE_BYTES) continue

                    val lower = name.lowercase()
                    val isSupported = lower.endsWith(".json") ||
                        lower.endsWith(".txt") ||
                        lower.endsWith(".md") ||
                        mime.contains("json", ignoreCase = true) ||
                        mime.startsWith("text/", ignoreCase = true)
                    if (isSupported) {
                        candidates.add(DocCandidate(docId, name, lastMod))
                    }
                }
            }
        }

        // Check newest files first
        for (cand in candidates.sortedByDescending { it.lastModified }) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cand.docId)
            val content = readTextFromUri(docUri) ?: continue
            val parsed = MizanJsonImporter.parse(
                rawText = content,
                sourceLabel = "Klasör: ${cand.name}",
                requireFormatMarker = false,
            ) ?: continue
            if (parsed.fingerprint !in processedFingerprints) {
                return parsed
            }
        }
        return null
    }

    fun readSingleFile(uri: Uri): PendingImportBatch? {
        val content = readTextFromUri(uri) ?: return null
        val displayName = resolveDisplayName(uri) ?: "Gemini Dosyası"
        return MizanJsonImporter.parse(
            rawText = content,
            sourceLabel = "Dosya: $displayName",
            requireFormatMarker = false,
        )
    }

    private fun readTextFromUri(uri: Uri): String? = runCatching {
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            if (bytes.size > MAX_FILE_BYTES) return null
            bytes.toString(Charsets.UTF_8)
        }
    }.getOrNull()

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        private const val MAX_FILE_BYTES = 512 * 1024

        fun friendlyFolderLabel(treeUri: Uri): String {
            val rawId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                .getOrElse { treeUri.lastPathSegment ?: "Seçili Klasör" }
            val cleaned = rawId.substringAfter(':', rawId)
            return cleaned.ifBlank { "Seçili Klasör" }
        }
    }
}

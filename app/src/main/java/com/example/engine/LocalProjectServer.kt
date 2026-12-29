package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.Locale

data class LocalProjectAsset(
    val uri: Uri,
    val relativePath: String,
    val mimeType: String
)

data class LocalProjectBundle(
    val treeUri: Uri,
    val folderName: String,
    val entryPath: String,
    val assetsByLowerPath: Map<String, LocalProjectAsset>
)

/**
 * Indexes a user-selected SAF directory tree (zero storage permissions) and serves its files
 * to WebView via shouldInterceptRequest over the virtual http://perisai.localhost/ origin.
 */
object LocalProjectServer {

    private const val MAX_DEPTH = 8
    private const val MAX_FILES = 2000
    private val SKIPPED_DIRS = setOf("node_modules", ".git", ".gradle", "build")

    suspend fun scanFolder(context: Context, treeUri: Uri): LocalProjectBundle? =
        withContext(Dispatchers.IO) {
            runCatching {
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val folderName = queryDisplayName(context, treeUri, rootDocId)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Proyek Lokal"

                val assets = LinkedHashMap<String, LocalProjectAsset>()
                walkDirectory(
                    context = context,
                    treeUri = treeUri,
                    parentDocId = rootDocId,
                    prefix = "",
                    depth = 0,
                    out = assets
                )

                val entryPath = pickEntryHtml(assets)
                    ?: pickEntryJsx(assets)
                    ?: return@withContext null
                val entryDirPrefix = entryPath.substringBeforeLast('/', "").lowercase(Locale.ROOT)
                val rebasedAssets = if (entryDirPrefix.isEmpty()) {
                    assets
                } else {
                    val prefixWithSlash = "$entryDirPrefix/"
                    LinkedHashMap<String, LocalProjectAsset>().apply {
                        assets.forEach { (key, value) ->
                            if (key.startsWith(prefixWithSlash)) {
                                val trimmedKey = key.removePrefix(prefixWithSlash)
                                val trimmedRel = value.relativePath.drop(prefixWithSlash.length)
                                put(trimmedKey, value.copy(relativePath = trimmedRel))
                            }
                        }
                    }
                }
                val finalEntryName = entryPath.substringAfterLast('/')
                LocalProjectBundle(
                    treeUri = treeUri,
                    folderName = folderName,
                    entryPath = finalEntryName,
                    assetsByLowerPath = rebasedAssets
                )
            }.getOrNull()
        }

    fun buildResponse(context: Context, bundle: LocalProjectBundle, requestUri: Uri): WebResourceResponse {
        val normalized = normalizeRequestPath(requestUri.path, bundle.entryPath)
        if (normalized == null) {
            return notFoundResponse()
        }

        val lastSegment = normalized.substringAfterLast('/')
        val looksLikeRoute = !lastSegment.contains('.')
        val asset = bundle.assetsByLowerPath[normalized]
            ?: bundle.assetsByLowerPath["$normalized/index.html"]
            ?: bundle.assetsByLowerPath["$normalized/index.htm"]
            ?: (if (looksLikeRoute) bundle.assetsByLowerPath[bundle.entryPath.lowercase(Locale.ROOT)] else null)
            ?: return notFoundResponse()

        val stream = runCatching { context.contentResolver.openInputStream(asset.uri) }.getOrNull()
            ?: return notFoundResponse()

        val headers = mapOf(
            "Cache-Control" to "no-store",
            "Access-Control-Allow-Origin" to "*"
        )

        // Wrap entry JSX/TSX files into a runnable preview HTML shell when requested as the page
        if (normalized == bundle.entryPath.lowercase(Locale.ROOT) &&
            JsxPreviewRunner.isJsxOrTsxFile(asset.relativePath)
        ) {
            val source = runCatching { stream.use { it.bufferedReader(Charsets.UTF_8).readText() } }
                .getOrNull()
                ?: return notFoundResponse()
            val previewHtml = JsxPreviewRunner.buildPreviewHtml(asset.relativePath, source)
            return WebResourceResponse(
                "text/html",
                "UTF-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream(previewHtml.toByteArray(Charsets.UTF_8))
            )
        }

        val encoding = if (isTextMimeType(asset.mimeType)) "UTF-8" else null
        return WebResourceResponse(asset.mimeType, encoding, 200, "OK", headers, stream)
    }

    private fun walkDirectory(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        prefix: String,
        depth: Int,
        out: MutableMap<String, LocalProjectAsset>
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val subDirs = mutableListOf<Pair<String, String>>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext() && out.size < MAX_FILES) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    if (docId.isNullOrBlank() || name.isNullOrBlank()) continue
                    val relPath = if (prefix.isEmpty()) name else "$prefix/$name"
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (name.lowercase(Locale.ROOT) !in SKIPPED_DIRS) {
                            subDirs.add(docId to relPath)
                        }
                    } else {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val resolvedMime = guessWebMimeType(name, mime)
                        out[relPath.lowercase(Locale.ROOT)] = LocalProjectAsset(
                            uri = fileUri,
                            relativePath = relPath,
                            mimeType = resolvedMime
                        )
                    }
                }
            }
        }
        subDirs.forEach { (dirId, relPath) ->
            if (out.size < MAX_FILES) {
                walkDirectory(context, treeUri, dirId, relPath, depth + 1, out)
            }
        }
    }

    private fun queryDisplayName(context: Context, treeUri: Uri, docId: String): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun pickEntryHtml(assets: Map<String, LocalProjectAsset>): String? {
        assets["index.html"]?.let { return it.relativePath }
        assets["index.htm"]?.let { return it.relativePath }
        assets["dist/index.html"]?.let { return it.relativePath }
        assets["web-build/index.html"]?.let { return it.relativePath }
        assets["public/index.html"]?.let { return it.relativePath }
        assets.values.firstOrNull { asset ->
            !asset.relativePath.contains('/') && isHtmlFile(asset.relativePath)
        }?.let { return it.relativePath }
        return assets.values.firstOrNull { isHtmlFile(it.relativePath) }?.relativePath
    }

    private fun pickEntryJsx(assets: Map<String, LocalProjectAsset>): String? {
        val preferred = listOf(
            "app.tsx", "app.jsx", "index.tsx", "index.jsx",
            "src/app.tsx", "src/app.jsx", "src/main.tsx", "src/main.jsx"
        )
        preferred.forEach { key -> assets[key]?.let { return it.relativePath } }
        assets.values.firstOrNull { asset ->
            !asset.relativePath.contains('/') && JsxPreviewRunner.isJsxOrTsxFile(asset.relativePath)
        }?.let { return it.relativePath }
        return assets.values.firstOrNull { JsxPreviewRunner.isJsxOrTsxFile(it.relativePath) }?.relativePath
    }

    private fun isHtmlFile(path: String): Boolean {
        val lower = path.lowercase(Locale.ROOT)
        return lower.endsWith(".html") || lower.endsWith(".htm")
    }

    private fun normalizeRequestPath(rawPath: String?, entryPath: String): String? {
        val trimmed = rawPath.orEmpty().replace('\\', '/').trimStart('/')
        if (trimmed.isEmpty()) return entryPath.lowercase(Locale.ROOT)
        val segments = trimmed.split('/').filter { it.isNotEmpty() }
        if (segments.any { it == ".." || it == "." }) return null
        return segments.joinToString("/").lowercase(Locale.ROOT)
    }

    private fun guessWebMimeType(fileName: String, providerMime: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val explicit = when (ext) {
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js", "mjs", "cjs", "jsx", "ts", "tsx" -> "application/javascript"
            "json", "map" -> "application/json"
            "webmanifest" -> "application/manifest+json"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "ico" -> "image/x-icon"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "wasm" -> "application/wasm"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "xml" -> "application/xml"
            "txt", "md" -> "text/plain"
            else -> null
        }
        if (explicit != null) return explicit
        if (!providerMime.isNullOrBlank() && providerMime != "application/octet-stream") {
            return providerMime
        }
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun isTextMimeType(mimeType: String): Boolean {
        val lower = mimeType.lowercase(Locale.ROOT)
        return lower.startsWith("text/") ||
            lower == "application/javascript" ||
            lower == "application/json" ||
            lower == "application/xml" ||
            lower == "image/svg+xml"
    }

    private fun notFoundResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "UTF-8",
        404,
        "Not Found",
        mapOf("Cache-Control" to "no-store"),
        ByteArrayInputStream("File tidak ditemukan".toByteArray(Charsets.UTF_8))
    )
}

package com.mea.todoapp.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Folders from the system's file picker. The app sees nothing outside of them. */
class DocumentFolders @Inject constructor(@ApplicationContext context: Context) : BackupFolders {
    private val resolver = context.contentResolver

    override fun keep(folder: String) = resolver.takePersistableUriPermission(folder.toUri(), ACCESS)

    override fun release(folder: String) {
        try {
            resolver.releasePersistableUriPermission(folder.toUri(), ACCESS)
        } catch (_: SecurityException) {
            // The user took it back already.
        }
    }

    override suspend fun nameOf(folder: String): String = withContext(Dispatchers.IO) {
        query(root(folder), Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID).firstOrNull()?.first.orEmpty()
    }

    override suspend fun files(folder: String): List<String> = withContext(Dispatchers.IO) { list(folder).map { it.first } }

    override suspend fun write(folder: String, file: String, text: String) = withContext(Dispatchers.IO) {
        val uri = find(folder, file)
            ?: DocumentsContract.createDocument(resolver, root(folder), "application/json", file)
            ?: throw IOException("Cannot create $file")
        // "wt" truncates: without it, overwriting a longer file leaves its tail behind.
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        stream.bufferedWriter().use { it.write(text) }
        // A backup that cannot be read is none.
        val written = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (written != text) throw IOException("$file is not what was written")
    }

    override suspend fun delete(folder: String, file: String): Unit = withContext(Dispatchers.IO) {
        find(folder, file)?.let { DocumentsContract.deleteDocument(resolver, it) }
    }

    private fun root(folder: String): Uri = folder.toUri().let { DocumentsContract.buildDocumentUriUsingTree(it, DocumentsContract.getTreeDocumentId(it)) }

    private fun find(folder: String, file: String): Uri? =
        list(folder).firstOrNull { it.first == file }?.let { DocumentsContract.buildDocumentUriUsingTree(folder.toUri(), it.second) }

    /** Names and ids. */
    private fun list(folder: String): List<Pair<String, String>> {
        val tree = folder.toUri()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return query(children, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID)
    }

    private fun query(uri: Uri, name: String, id: String): List<Pair<String, String>> = buildList {
        val rows = resolver.query(uri, arrayOf(name, id), null, null, null) ?: throw IOException("Cannot read $uri")
        rows.use { while (it.moveToNext()) add(it.getString(0).orEmpty() to it.getString(1)) }
    }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

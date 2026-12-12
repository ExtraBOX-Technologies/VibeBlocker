package tech.extrabox.vibeblocker.storage

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.FileNotFoundException
import tech.extrabox.vibeblocker.list.ListStore
import tech.extrabox.vibeblocker.list.textToAppend

/**
 * The list file inside the folder picked with Android's file picker. Which app provides the folder
 * (the phone's storage today, Nextcloud later) makes no difference here.
 */
internal class FolderListStore(
    private val resolver: ContentResolver,
    private val treeUri: Uri,
) : ListStore {

    private val folderUri: Uri = DocumentsContract.buildDocumentUriUsingTree(
        treeUri,
        DocumentsContract.getTreeDocumentId(treeUri),
    )

    override fun readLines(): List<String> {
        return findDocument()?.let(::readText)?.lines().orEmpty()
    }

    override fun appendLines(lines: List<String>) {
        if (lines.isNotEmpty()) {
            val document = findDocument() ?: createDocument()
            val existingText = readText(document)
            val addition = textToAppend(existingText = existingText, lines = lines)
            try {
                write(document = document, mode = "wa", text = addition)
            } catch (exception: Exception) {
                // Not every document provider supports appending. Rewriting the whole file is the
                // fallback; if the folder is truly unreachable, this throws the real error.
                write(document = document, mode = "wt", text = existingText + addition)
            }
        }
    }

    fun folderName(): String? {
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME)
        return resolver.query(folderUri, columns, null, null, null)?.use { cursor ->
            when {
                cursor.moveToFirst() -> cursor.getString(0)
                else -> null
            }
        }
    }

    private fun findDocument(): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)
        val documentId = resolver.query(children, columns, null, null, null)?.use { cursor ->
            generateSequence { cursor.takeIf { it.moveToNext() } }
                .firstOrNull { it.getString(1) == FILE_NAME }
                ?.getString(0)
        }
        return documentId?.let { DocumentsContract.buildDocumentUriUsingTree(treeUri, it) }
    }

    private fun createDocument(): Uri {
        val document = DocumentsContract.createDocument(resolver, folderUri, MIME_TYPE, FILE_NAME)
        return requireNotNull(document) { "The folder's app refused to create $FILE_NAME" }
    }

    private fun readText(document: Uri): String {
        val bytes = resolver.openInputStream(document)?.use { stream -> stream.readBytes() }
        return bytes?.toString(Charsets.UTF_8).orEmpty()
    }

    private fun write(document: Uri, mode: String, text: String) {
        val stream = resolver.openOutputStream(document, mode)
            ?: throw FileNotFoundException("No stream for $document")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    companion object {
        const val FILE_NAME = "vibeblocker.txt"
        private const val MIME_TYPE = "text/plain"
    }
}

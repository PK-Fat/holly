package org.stypox.dicio.skills.quick_note

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The folder where notes are saved. It is picked once in the settings, and Android then lets Holly
 * write in that folder and nowhere else.
 */
object NoteFolder {
    private val TAG = NoteFolder::class.simpleName
    private const val PREFERENCES = "skill_settings_quick_note"
    private const val KEY_FOLDER = "folder_uri"

    /** Where the folder picker opens, relative to the phone's internal storage. */
    private const val SUGGESTED_PATH = "Fort/My Notes/00 - Scratchpad/Quick Notes"

    /** Android and Obsidian don't allow ":" in file names, hence 09-34 instead of 09:34. */
    private val FILE_NAME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd hh-mm a", Locale.US)
    /** The format Obsidian recognizes as a "Date & time" property. */
    private val FRONTMATTER_DATE_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    private val FORBIDDEN_IN_NAME = Regex("[\\\\/:*?\"<>|#^\\[\\]\\p{Cntrl}]")
    private const val MAX_NAME_LENGTH = 100

    val suggestedUri: Uri = DocumentsContract.buildDocumentUri(
        "com.android.externalstorage.documents", "primary:$SUGGESTED_PATH"
    )

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    /** @return the picked folder, or null if none was picked or the access to it was revoked */
    fun get(context: Context): Uri? {
        val uri = preferences(context).getString(KEY_FOLDER, null)?.let(Uri::parse) ?: return null
        return uri.takeIf {
            context.contentResolver.persistedUriPermissions
                .any { it.uri == uri && it.isWritePermission }
        }
    }

    fun set(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        preferences(context).edit().putString(KEY_FOLDER, uri.toString()).apply()
    }

    /** e.g. "Fort/My Notes/00 - Scratchpad/Quick Notes" */
    fun describe(uri: Uri): String =
        DocumentsContract.getTreeDocumentId(uri).substringAfter(':')

    /** A saved note. [name] is the file name without ".md". */
    data class SavedNote(val uri: Uri, val name: String, val date: LocalDateTime)

    /**
     * Creates a new note with [frontmatter], without ever overwriting an existing one.
     * @throws IOException if the note could not be saved
     */
    fun create(context: Context, folder: Uri, title: String?, text: String): SavedNote =
        orIOException {
            val now = LocalDateTime.now()
            val folderId = DocumentsContract.getTreeDocumentId(folder)
            val name = uniqueName(
                title?.let(::toFileName)?.takeIf { it.isNotEmpty() }
                    ?: now.format(FILE_NAME_FORMAT),
                listNames(context, folder, folderId),
            )
            val uri = DocumentsContract.createDocument(
                context.contentResolver,
                DocumentsContract.buildDocumentUriUsingTree(folder, folderId),
                // Android 9 and older don't know about Markdown and would add another extension
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "text/markdown"
                else "application/octet-stream",
                "$name.md",
            ) ?: throw IOException("Could not create $name.md")
            write(context, uri, frontmatter(now) + text, "wt")
            SavedNote(uri, name, now)
        }

    /** The properties at the top of each note. To add another one, add a line here. */
    internal fun frontmatter(date: LocalDateTime): String = """
        ---
        date: ${date.format(FRONTMATTER_DATE_FORMAT)}
        source: Holly
        ---
    """.trimIndent() + "\n\n"

    /** @throws IOException if the text could not be added */
    fun append(context: Context, note: SavedNote, text: String) =
        orIOException { write(context, note.uri, text, "wa") }

    /** @throws IOException if the text could not be replaced */
    fun replace(context: Context, note: SavedNote, text: String) =
        orIOException { write(context, note.uri, frontmatter(note.date) + text, "wt") }

    /** @throws IOException if the note could not be deleted */
    fun delete(context: Context, note: SavedNote) = orIOException {
        if (!DocumentsContract.deleteDocument(context.contentResolver, note.uri)) {
            throw IOException("Could not delete ${note.name}.md")
        }
    }

    private fun write(context: Context, uri: Uri, text: String, mode: String) {
        val stream = context.contentResolver.openOutputStream(uri, mode)
            ?: throw IOException("Could not open $uri")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** If the folder was moved or deleted, Android throws all sorts of exceptions. */
    private fun <T> orIOException(block: () -> T): T = try {
        block()
    } catch (e: Exception) {
        Log.e(TAG, "Could not write the note", e)
        throw e as? IOException ?: IOException(e)
    }

    private fun listNames(context: Context, folder: Uri, folderId: String): Set<String> {
        val names = HashSet<String>()
        context.contentResolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(folder, folderId),
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                cursor.getString(0)?.let { names.add(it.lowercase()) }
            }
        }
        return names
    }

    internal fun uniqueName(name: String, existing: Set<String>): String =
        generateSequence(1) { it + 1 }
            .map { if (it == 1) name else "$name ($it)" }
            .first { "$it.md".lowercase() !in existing }

    internal fun toFileName(title: String): String = title
        .replace(FORBIDDEN_IN_NAME, " ")
        .replace(Regex("\\s+"), " ")
        .take(MAX_NAME_LENGTH)
        .trim(' ', '.')
}

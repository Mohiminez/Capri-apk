package app.capri.mobile

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/** Coding mode's Android side: the project folder is one the person picked (Storage Access Framework), so nothing else on the phone is reachable. */
class CodeSaf(private val ctx: Context, private val tree: Uri) : CodeProject.Fs {
    private val root = DocumentsContract.getTreeDocumentId(tree)
    private val ids = HashMap<String, String>()          // relative path -> document id
    private var listed = false

    private fun children(docId: String): List<Triple<String, String, Boolean>> {
        val out = ArrayList<Triple<String, String, Boolean>>()
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        try {
            ctx.contentResolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { c ->
                while (c.moveToNext()) out.add(Triple(c.getString(0), c.getString(1) ?: "", c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR))
            }
        } catch (e: Exception) { Swallow.note(e) }
        return out
    }

    override fun list(): List<String> {
        if (listed) return ids.keys.toList()
        ids.clear()
        fun walk(docId: String, prefix: String, depth: Int) {
            if (depth > 6 || ids.size > 3000) return
            for ((id, name, dir) in children(docId)) {
                if (dir) { if (!CodeProject.skipDir(name)) walk(id, "$prefix$name/", depth + 1) }
                else ids[prefix + name] = id
            }
        }
        walk(root, "", 0); listed = true
        return ids.keys.toList()
    }

    private fun docUri(id: String) = DocumentsContract.buildDocumentUriUsingTree(tree, id)

    override fun read(path: String): String? {
        if (!listed) list()
        val id = ids[path] ?: return null
        return try { ctx.contentResolver.openInputStream(docUri(id))?.use { it.readBytes().take(CodeProject.MAX_FILE).toByteArray().toString(Charsets.UTF_8) } } catch (e: Exception) { Swallow.note(e); null }
    }

    override fun write(path: String, content: String): Boolean {
        if (!listed) list()
        try {
            val existing = ids[path]
            if (existing != null) {
                ctx.contentResolver.openOutputStream(docUri(existing), "wt")?.use { it.write(content.toByteArray(Charsets.UTF_8)) } ?: return false
                return true
            }
            // a new file goes into a folder that already exists
            val dir = path.substringBeforeLast('/', "")
            var parent = root
            if (dir.isNotEmpty()) for (part in dir.split('/')) parent = children(parent).firstOrNull { it.third && it.second == part }?.first ?: return false
            val created = DocumentsContract.createDocument(ctx.contentResolver, docUri(parent), "text/plain", path.substringAfterLast('/')) ?: return false
            ctx.contentResolver.openOutputStream(created, "wt")?.use { it.write(content.toByteArray(Charsets.UTF_8)) } ?: return false
            listed = false
            return true
        } catch (e: Exception) { Swallow.note(e); return false }
    }

    /** The last few saves, kept in a private file so an undo still works after the app restarts. */
    class Revs(private val file: java.io.File) : CodeProject.Revisions {
        private fun load(): MutableList<Pair<String, String?>> = try {
            if (!file.exists()) mutableListOf() else file.readLines().joinToString("\n").split("\u0001").filter { it.isNotEmpty() }.map {
                val p = it.split("\u0002", limit = 3); p[0] to (if (p[1] == "0") null else p.getOrElse(2) { "" })
            }.toMutableList()
        } catch (e: Exception) { mutableListOf() }
        private fun store(l: List<Pair<String, String?>>) { try { file.writeText(l.takeLast(10).joinToString("\u0001") { it.first + "\u0002" + (if (it.second == null) "0" else "1") + "\u0002" + (it.second ?: "") }) } catch (e: Exception) { Swallow.note(e) } }
        override fun push(path: String, previous: String?) { val l = load(); l.add(path to previous); store(l) }
        override fun pop(): Pair<String, String?>? { val l = load(); if (l.isEmpty()) return null; val x = l.removeAt(l.size - 1); store(l); return x }
    }

    companion object {
        fun open(ctx: Context, prefs: Prefs): CodeSaf? {
            if (!prefs.getB("codeOn", false)) return null
            val u = prefs.getS("codeTree", "").ifBlank { return null }
            return try { CodeSaf(ctx, Uri.parse(u)) } catch (e: Exception) { null }
        }
        fun revs(ctx: Context) = Revs(java.io.File(ctx.filesDir, "code-revisions.txt"))
    }
}

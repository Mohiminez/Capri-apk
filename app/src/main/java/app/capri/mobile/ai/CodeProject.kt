package app.capri.mobile

/**
 * Coding mode on a phone, after CapriCore's coding mode (project folder, find files and text, read, change with a way back).
 * This file is the pure part: path safety, search, reading, saving with a revision, undo. The Android side (CodeSaf) only moves bytes
 * to and from the folder the person picked. Writing always asks first, and every save keeps the previous text so it can be undone.
 */
object CodeProject {
    interface Fs {
        fun list(): List<String>
        fun read(path: String): String?
        fun write(path: String, content: String): Boolean
    }
    interface Revisions {
        fun push(path: String, previous: String?)   // null = the file did not exist
        fun pop(): Pair<String, String?>?
    }

    const val MAX_READ = 6000
    const val MAX_FILE = 200_000
    private val SKIP_DIRS = setOf("node_modules", ".git", "build", ".gradle", "dist", "venv", ".venv", "__pycache__", ".idea", "target", "out")
    private val TEXT_EXT = setOf("kt", "kts", "java", "py", "js", "mjs", "cjs", "ts", "tsx", "jsx", "json", "md", "txt", "xml", "html", "css", "scss", "yml", "yaml", "toml", "gradle", "properties",
        "sh", "bat", "cmd", "c", "h", "cpp", "hpp", "cs", "go", "rs", "rb", "php", "sql", "swift", "dart", "lua", "ini", "cfg", "csv", "gitignore")

    fun skipDir(name: String) = name in SKIP_DIRS || name.startsWith(".") && name != ".github"
    fun isText(path: String): Boolean {
        val n = path.substringAfterLast('/')
        val ext = if ('.' in n) n.substringAfterLast('.').lowercase() else ""
        return ext in TEXT_EXT || n in setOf("Makefile", "Dockerfile", "LICENSE", "README")
    }

    /** A clean relative path inside the project, or null (no "..", no absolute paths, no hidden files, no odd characters). */
    fun safePath(raw: String): String? {
        val p = raw.trim().replace('\\', '/').trimStart('/')
        if (p.isEmpty() || p.length > 300 || p.contains('\u0000')) return null
        val parts = p.split('/')
        if (parts.any { it.isEmpty() || it == "." || it == ".." || (it.startsWith(".") && it != ".github") }) return null
        if (parts.dropLast(1).any { skipDir(it) }) return null
        return p
    }

    fun tree(fs: Fs): String {
        val files = fs.list().filter { isText(it) }.sorted()
        if (files.isEmpty()) return "The project folder has no text files I can read."
        val shown = files.take(80).joinToString("\n")
        return "Project files (${files.size}):\n" + shown + if (files.size > 80) "\n... and ${files.size - 80} more. Use find to narrow it." else ""
    }

    /** File names and source lines that contain the query (case-insensitive), at most 20 hits. */
    fun find(fs: Fs, query: String): String {
        val q = query.trim().lowercase()
        if (q.length < 2) return "Give me at least two letters to look for."
        val files = fs.list().filter { isText(it) }.sorted()
        val out = ArrayList<String>()
        for (f in files) if (q in f.lowercase() && out.size < 20) out.add("file: $f")
        for (f in files) {
            if (out.size >= 20) break
            val text = fs.read(f) ?: continue
            text.lineSequence().forEachIndexed { i, line -> if (out.size < 20 && q in line.lowercase()) out.add("$f:${i + 1}: ${line.trim().take(120)}") }
        }
        return if (out.isEmpty()) "Nothing matched \"$query\"." else out.joinToString("\n")
    }

    /** A file with line numbers; a start line lets her read further into a long one. */
    fun read(fs: Fs, rawPath: String, fromLine: Int = 1): String {
        val path = safePath(rawPath) ?: return "That is not a path inside the project."
        val text = fs.read(path) ?: return "I could not read $path."
        val lines = text.lines()
        val sb = StringBuilder("$path (${lines.size} lines)\n")
        var i = (fromLine - 1).coerceIn(0, maxOf(0, lines.size - 1))
        while (i < lines.size && sb.length < MAX_READ) { sb.append(i + 1).append(": ").append(lines[i]).append('\n'); i++ }
        if (i < lines.size) sb.append("... more from line ${i + 1}")
        return sb.toString().trimEnd()
    }

    /** The last fenced code block of a reply, without the fences, or null. */
    fun lastCodeBlock(reply: String): String? {
        val m = Regex("```[A-Za-z0-9_+-]*\\n([\\s\\S]*?)```").findAll(reply).lastOrNull() ?: return null
        return m.groupValues[1].trimEnd('\n').ifEmpty { null }
    }

    /** Saves [content] to [rawPath], keeping what was there. Returns a short answer. */
    fun save(fs: Fs, rev: Revisions, rawPath: String, content: String): String {
        val path = safePath(rawPath) ?: return "That is not a path inside the project."
        if (!isText(path)) return "I only change text and source files."
        if (content.length > MAX_FILE) return "That is too big to save in one go."
        val before = fs.read(path)
        rev.push(path, before)
        return if (fs.write(path, content)) (if (before == null) "Created $path." else "Saved $path. The old text is kept for undo.") else { rev.pop(); "I could not write $path." }
    }

    /** Puts the last saved file back. */
    fun undo(fs: Fs, rev: Revisions): String {
        val (path, previous) = rev.pop() ?: return "There is nothing to undo."
        return if (previous == null) "$path was created by me; delete it yourself if you do not want it." else if (fs.write(path, previous)) "Put $path back as it was." else "I could not restore $path."
    }

    /** The read-only lookups a model may ask for: "tree", "find|text", "read|path" or "read|path|line". */
    fun lookup(fs: Fs, arg: String): String {
        val p = arg.split('|').map { it.trim() }
        return when (p.firstOrNull()?.lowercase()) {
            "tree", "list", "" , null -> tree(fs)
            "find", "search" -> find(fs, p.getOrElse(1) { "" })
            "read", "open" -> read(fs, p.getOrElse(1) { "" }, p.getOrNull(2)?.toIntOrNull() ?: 1)
            else -> "Use tree, find|text or read|path."
        }
    }
}

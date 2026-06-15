package my.polik.musplay.repository

/**
 * Minimal .m3u/.m3u8 reader: playlists are prepared on a PC and dropped into
 * the public Music folder next to the tracks. Entries are matched to library
 * tracks by file name (basename, case-insensitive) — neither MediaStore nor
 * SAF uris expose a comparable path, so the basename is the only stable key.
 */
object M3uParser {

    /** A parsed playlist: display name (file name without extension) + entry basenames. */
    data class ParsedPlaylist(val name: String, val entryFileNames: List<String>)

    fun isPlaylistFileName(name: String?): Boolean {
        val ext = name?.substringAfterLast('.', "")?.lowercase() ?: return false
        return ext == "m3u" || ext == "m3u8"
    }

    /**
     * Parses playlist [content]: skips comments/directives (#EXTM3U, #EXTINF…)
     * and blank lines, reduces every entry (absolute path, relative path or
     * URL) to its basename.
     */
    fun parse(playlistFileName: String, content: String): ParsedPlaylist {
        val entries = content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { entryBaseName(it) }
            .filter { it.isNotEmpty() }
            .toList()
        return ParsedPlaylist(
            name = playlistFileName.substringBeforeLast('.'),
            entryFileNames = entries
        )
    }

    /** "C:\Music\a.mp3", "../x/a.mp3", "file:///sd/a.mp3" -> "a.mp3" */
    private fun entryBaseName(entry: String): String =
        entry.substringAfterLast('/').substringAfterLast('\\').trim()

    /**
     * Resolves entry basenames to track uris using a name->uri index built from
     * the scanned library. Missing files are silently skipped.
     */
    fun resolve(playlist: ParsedPlaylist, uriByFileName: Map<String, String>): List<String> =
        playlist.entryFileNames.mapNotNull { uriByFileName[it.lowercase()] }
}

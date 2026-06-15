package my.polik.musplay.service

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import my.polik.musplay.repository.MusicScanner

/**
 * A local HTTP server for receiving music over Wi-Fi: the user opens
 * `http://<watch-ip>:8080` in a phone/PC browser (same network) and drags
 * files onto the page. Files are written via MediaStore into the public Music
 * folder (RELATIVE_PATH + IS_PENDING) — the only way to write to shared
 * storage without broad permissions, and they end up indexed right away.
 * No tunnels/NAT traversal — local network only.
 */
class MusicUploadServer(
    private val context: Context,
    port: Int = PORT
) : NanoHTTPD(port) {

    private val _receivedCount = MutableStateFlow(0)
    val receivedCount: StateFlow<Int> = _receivedCount.asStateFlow()

    override fun serve(session: IHTTPSession): Response {
        return try {
            when {
                session.method == Method.POST && session.uri == "/upload" -> handleUpload(session)
                else -> newFixedLengthResponse(Response.Status.OK, "text/html", UPLOAD_PAGE)
            }
        } catch (e: Exception) {
            newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR,
                MIME_PLAINTEXT,
                "error: ${e.message}"
            )
        }
    }

    private fun handleUpload(session: IHTTPSession): Response {
        // NanoHTTPD writes multipart parts to temp files and returns their paths
        // in body; the file names come in parameters.
        val body = HashMap<String, String>()
        session.parseBody(body)
        val fileNames = session.parameters["file"] ?: emptyList()
        var saved = 0
        // The page sends one file per request, but just in case the parts are
        // sorted by key ("file", "file2", …) — HashMap doesn't preserve order.
        body.entries
            .filter { it.key == "file" || it.key.startsWith("file") }
            .sortedBy { it.key }
            .forEachIndexed { index, entry ->
                val name = fileNames.getOrNull(index)?.let(::sanitizeFileName) ?: return@forEachIndexed
                if (!MusicScanner.isMusicFileName(name)) return@forEachIndexed
                val tmp = File(entry.value)
                if (tmp.isFile && saveToMusic(name, tmp)) saved++
            }
        if (saved > 0) {
            _receivedCount.value += saved
        }
        return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "ok: $saved")
    }

    /** Streams [source] into the public Music collection via MediaStore. */
    private fun saveToMusic(displayName: String, source: File): Boolean {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val itemUri = resolver.insert(collection, values) ?: return false
        return runCatching {
            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(source).use { it.copyTo(out) }
            } ?: error("no output stream")
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            true
        }.getOrElse {
            resolver.delete(itemUri, null, null)
            false
        }
    }

    companion object {
        const val PORT = 8080

        /** Strips path components and characters MediaStore would reject. */
        fun sanitizeFileName(raw: String): String =
            raw.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("[\"*:<>?|\\x00-\\x1f]"), "_")
                .trim()

        // The page is deliberately simple and self-contained (no CDN: the watch
        // and the browser may have no internet at all, only the local network).
        private val UPLOAD_PAGE = """
            <!DOCTYPE html>
            <html><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>musplay — upload</title>
            <style>
              body { background:#111; color:#eee; font-family:sans-serif;
                     display:flex; flex-direction:column; align-items:center;
                     padding:2em; gap:1em; }
              #drop { border:2px dashed #FFA506; border-radius:16px;
                      padding:3em 2em; text-align:center; max-width:28em; }
              #drop.over { background:#221a08; }
              button { background:#FFA506; color:#000; border:none;
                       border-radius:8px; padding:0.8em 1.6em; font-size:1em; }
              #log { font-size:0.9em; color:#aaa; max-width:28em; }
              .ok { color:#8f8; } .err { color:#f88; }
            </style></head><body>
            <h2>musplay</h2>
            <div id="drop">
              <p>Drop audio files here<br>(mp3, flac, m4a, ogg, opus, wav)</p>
              <button onclick="document.getElementById('f').click()">Choose files</button>
              <input id="f" type="file" multiple accept="audio/*" hidden>
            </div>
            <div id="log"></div>
            <script>
              const drop = document.getElementById('drop');
              const log = document.getElementById('log');
              function send(files) {
                for (const file of files) {
                  const line = document.createElement('div');
                  line.textContent = file.name + ' …';
                  log.prepend(line);
                  const fd = new FormData();
                  fd.append('file', file, file.name);
                  fetch('/upload', { method:'POST', body: fd })
                    .then(r => r.ok ? r.text() : Promise.reject(r.status))
                    .then(t => {
                      const n = parseInt(t.replace('ok: ','')) || 0;
                      line.textContent = file.name + (n > 0 ? ' — done' : ' — rejected');
                      line.className = n > 0 ? 'ok' : 'err';
                    })
                    .catch(() => { line.textContent = file.name + ' — failed'; line.className = 'err'; });
                }
              }
              document.getElementById('f').onchange = e => send(e.target.files);
              drop.ondragover = e => { e.preventDefault(); drop.classList.add('over'); };
              drop.ondragleave = () => drop.classList.remove('over');
              drop.ondrop = e => { e.preventDefault(); drop.classList.remove('over');
                                   send(e.dataTransfer.files); };
            </script>
            </body></html>
        """.trimIndent()
    }
}

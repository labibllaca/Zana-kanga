package com.labix.navirom.player.wlan

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.labix.navirom.data.cache.OfflineDownloadManager
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.data.model.PlaybackState
import kotlinx.coroutines.*
import java.io.*
import java.net.*
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean

class WlanAudioServer(
    private val context: Context,
    private val downloadManager: OfflineDownloadManager,
    private val urlResolverProvider: () -> ((String) -> String)?,
    private val currentTrackProvider: () -> NaviromTrack?,
    private val currentQueueProvider: () -> List<NaviromTrack>,
    private val playbackStateProvider: () -> PlaybackState? = { null }
) {
    companion object {
        private const val TAG = "WlanAudioServer"
        const val DEFAULT_PORT = 8765

        private val WEB_PAGE = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Zana Live Receiver</title>
              <link rel="icon" href="data:,">
              <style>
                * { box-sizing: border-box; }
                body {
                  margin: 0;
                  min-height: 100vh;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  padding: 20px;
                  background: #111113;
                  color: #f5f5f7;
                  font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
                }
                main {
                  width: 100%;
                  max-width: 420px;
                  padding: 24px;
                  border: 1px solid #2c2c2e;
                  border-radius: 20px;
                  background: #1c1c1e;
                }
                .eyebrow {
                  margin: 0 0 18px;
                  color: #ff375f;
                  font-size: 12px;
                  font-weight: 700;
                  letter-spacing: 0.14em;
                  text-transform: uppercase;
                }
                h1 {
                  margin: 0;
                  font-size: 26px;
                  line-height: 1.2;
                  overflow-wrap: anywhere;
                }
                .artist { margin: 8px 0 0; font-size: 16px; color: #d1d1d6; }
                .album { margin: 4px 0 0; font-size: 13px; color: #8e8e93; }
                audio { width: 100%; margin-top: 22px; }
                .start {
                  width: 100%;
                  margin-top: 14px;
                  padding: 12px 16px;
                  border: 0;
                  border-radius: 12px;
                  background: #ff375f;
                  color: #fff;
                  font: inherit;
                  font-weight: 700;
                  cursor: pointer;
                }
                .status { margin: 12px 0 0; font-size: 12px; color: #8e8e93; }
              </style>
            </head>
            <body>
              <main>
                <p class="eyebrow">Zana Live Receiver</p>
                <h1 id="title">Loading...</h1>
                <p id="artist" class="artist"></p>
                <p id="album" class="album"></p>
                <audio id="audio" controls preload="none"></audio>
                <button id="start" class="start" type="button" hidden>Start Receiver</button>
                <p id="status" class="status">Connecting to phone...</p>
              </main>
              <script>
                (function () {
                  var audio = document.getElementById('audio');
                  var titleEl = document.getElementById('title');
                  var artistEl = document.getElementById('artist');
                  var albumEl = document.getElementById('album');
                  var statusEl = document.getElementById('status');
                  var startBtn = document.getElementById('start');
                  var currentId = '';
                  var latest = null;
                  var latestAt = 0;
                  var receiverStarted = false;
                  var forceSeek = true;
                  var autoplayTried = false;
                  var playPending = false;

                  function targetSeconds() {
                    if (!latest || !latest.currentTrack || !latest.currentTrack.id) return 0;
                    var posMs = Number(latest.positionMs) || 0;
                    if (latest.isPlaying) posMs += Math.max(0, Date.now() - latestAt);
                    var durationSec = (Number(latest.currentTrack.durationMs) || 0) / 1000;
                    var sec = Math.max(0, posMs / 1000);
                    if (durationSec > 0) sec = Math.min(sec, Math.max(0, durationSec - 0.2));
                    return sec;
                  }

                  function formatTime(seconds) {
                    var total = Math.max(0, Math.floor(seconds));
                    var mins = Math.floor(total / 60);
                    var secs = total % 60;
                    return mins + ':' + (secs < 10 ? '0' : '') + secs;
                  }

                  function seekAudio(seconds) {
                    if (audio.readyState < 1) return false;
                    var max = (isFinite(audio.duration) && audio.duration > 0.5) ? audio.duration : seconds + 1;
                    var target = Math.max(0, Math.min(seconds, Math.max(0, max - 0.2)));
                    try {
                      audio.currentTime = target;
                      return true;
                    } catch (e) {
                      return false;
                    }
                  }

                  function attemptPlay() {
                    if (playPending) return;
                    playPending = true;
                    var playing = audio.play();
                    if (playing && playing.then) {
                      playing.then(function () {
                        playPending = false;
                        receiverStarted = true;
                        startBtn.hidden = true;
                        updateStatus();
                      }).catch(function () {
                        playPending = false;
                        if (audio.paused) startBtn.hidden = false;
                        updateStatus();
                      });
                    } else {
                      playPending = false;
                      receiverStarted = true;
                      startBtn.hidden = true;
                    }
                  }

                  function syncPlayback() {
                    if (!latest || !latest.currentTrack || !latest.currentTrack.id) return;
                    var playing = !!latest.isPlaying;
                    var ready = audio.readyState >= 1;
                    if (ready && forceSeek) {
                      if (seekAudio(targetSeconds())) forceSeek = false;
                    }
                    if (!receiverStarted) {
                      if (playing && ready) {
                        if (!autoplayTried) {
                          autoplayTried = true;
                          attemptPlay();
                        } else if (!playPending && audio.paused) {
                          startBtn.hidden = false;
                        }
                      } else {
                        startBtn.hidden = true;
                      }
                      return;
                    }
                    if (!ready) return;
                    if (!forceSeek && Math.abs(audio.currentTime - targetSeconds()) > 0.85) {
                      seekAudio(targetSeconds());
                    }
                    if (playing) {
                      if (audio.paused) attemptPlay();
                    } else if (!audio.paused) {
                      audio.pause();
                    }
                  }

                  function updateStatus() {
                    if (!latest) {
                      statusEl.textContent = 'Phone not reachable';
                      return;
                    }
                    var track = latest.currentTrack || {};
                    var base = 'Live from ' + (latest.ip || 'phone') + ':' + (latest.port || '');
                    if (!track.id) {
                      statusEl.textContent = base + ' · Nothing playing';
                      return;
                    }
                    var state = latest.isPlaying
                      ? (receiverStarted ? 'Synced' : 'Tap Start Receiver')
                      : 'Phone paused';
                    statusEl.textContent = base + ' · ' + state + ' · ' + formatTime(targetSeconds());
                  }

                  audio.addEventListener('loadedmetadata', function () {
                    syncPlayback();
                    updateStatus();
                  });

                  startBtn.addEventListener('click', function () {
                    receiverStarted = true;
                    startBtn.hidden = true;
                    forceSeek = true;
                    syncPlayback();
                    if (latest && latest.isPlaying && audio.readyState >= 1 && audio.paused) {
                      attemptPlay();
                    }
                    updateStatus();
                  });

                  function poll() {
                    fetch('/status?t=' + Date.now(), { cache: 'no-store' })
                      .then(function (response) {
                        if (!response.ok) throw new Error('HTTP ' + response.status);
                        return response.json();
                      })
                      .then(function (data) {
                        latest = data;
                        latestAt = Date.now();
                        var track = data.currentTrack || {};
                        if (!track.id) {
                          titleEl.textContent = 'Nothing playing';
                          artistEl.textContent = 'Start a song on the phone.';
                          albumEl.textContent = '';
                          document.title = 'Zana Live Receiver';
                          startBtn.hidden = true;
                          if (currentId) {
                            currentId = '';
                            forceSeek = true;
                            autoplayTried = false;
                            audio.removeAttribute('src');
                            audio.load();
                          }
                          updateStatus();
                          return;
                        }
                        titleEl.textContent = track.title || 'Unknown title';
                        artistEl.textContent = track.artist || 'Unknown artist';
                        albumEl.textContent = track.album || '';
                        document.title = (track.title || 'Zana Live Receiver') + ' · Zana';
                        if (track.id !== currentId) {
                          currentId = track.id;
                          forceSeek = true;
                          autoplayTried = false;
                          audio.src = '/audio/current?track=' + encodeURIComponent(track.id) + '&t=' + Date.now();
                          audio.load();
                        }
                        syncPlayback();
                        updateStatus();
                      })
                      .catch(function () {
                        statusEl.textContent = 'Phone not reachable';
                      });
                  }

                  poll();
                  setInterval(poll, 1000);
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private var serverSocket: ServerSocket? = null
    private val isRunning = AtomicBoolean(false)
    private var serverJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    var actualPort: Int = DEFAULT_PORT
        private set

    fun getLocalIpAddress(): String {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                @Suppress("DEPRECATION")
                val ipInt = wifiManager.connectionInfo.ipAddress
                if (ipInt != 0) {
                    val ip = String.format(
                        Locale.US,
                        "%d.%d.%d.%d",
                        ipInt and 0xff,
                        ipInt shr 8 and 0xff,
                        ipInt shr 16 and 0xff,
                        ipInt shr 24 and 0xff
                    )
                    if (ip != "0.0.0.0") return ip
                }
            }
        } catch (_: Exception) {}

        try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                if (intf.isLoopback || !intf.isUp) continue
                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        } catch (_: Exception) {}

        return "127.0.0.1"
    }

    fun getTrackStreamUrl(trackId: String): String {
        val ip = getLocalIpAddress()
        return "http://$ip:$actualPort/audio/track/$trackId"
    }

    fun getCurrentTrackStreamUrl(): String {
        val ip = getLocalIpAddress()
        return "http://$ip:$actualPort/audio/current"
    }

    fun getPlaylistUrl(): String {
        val ip = getLocalIpAddress()
        return "http://$ip:$actualPort/playlist.m3u"
    }

    @Synchronized
    fun start(preferredPort: Int = DEFAULT_PORT) {
        if (isRunning.get()) return

        serverJob = scope.launch {
            var port = preferredPort
            var attempts = 0
            while (attempts < 10 && !isRunning.get()) {
                try {
                    val ss = ServerSocket(port, 50, InetAddress.getByName("0.0.0.0"))
                    serverSocket = ss
                    actualPort = ss.localPort
                    isRunning.set(true)
                    Log.i(TAG, "WLAN Audio Server started on http://${getLocalIpAddress()}:$actualPort")
                    listenForClients(ss)
                    break
                } catch (e: Exception) {
                    Log.w(TAG, "Port $port unavailable, trying next port: ${e.message}")
                    port++
                    attempts++
                }
            }
        }
    }

    private suspend fun listenForClients(ss: ServerSocket) = withContext(Dispatchers.IO) {
        while (isRunning.get() && !ss.isClosed) {
            try {
                val clientSocket = ss.accept()
                launch {
                    handleClient(clientSocket)
                }
            } catch (e: Exception) {
                if (isRunning.get()) {
                    Log.e(TAG, "ServerSocket accept exception: ${e.message}")
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.soTimeout = 30000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val firstLine = reader.readLine() ?: return
            val parts = firstLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase(Locale.US)
            val uri = parts[1]

            val headers = mutableMapOf<String, String>()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                if (line.isNullOrBlank()) break
                val headerIdx = line!!.indexOf(":")
                if (headerIdx != -1) {
                    val key = line!!.substring(0, headerIdx).trim().lowercase(Locale.US)
                    val value = line!!.substring(headerIdx + 1).trim()
                    headers[key] = value
                }
            }

            val rangeHeader = headers["range"]

            when {
                uri == "/" || uri.startsWith("/?") || uri == "/index.html" || uri.startsWith("/index.html?") -> {
                    serveWebPage(socket, method)
                }
                uri.startsWith("/audio/track/") -> {
                    val trackId = uri.removePrefix("/audio/track/").substringBefore("?").substringBefore(".mp3")
                    serveTrack(socket, method, trackId, rangeHeader)
                }
                uri.startsWith("/audio/current") -> {
                    val cur = currentTrackProvider()
                    if (cur != null) {
                        serveTrack(socket, method, cur.id, rangeHeader)
                    } else {
                        sendNotFound(socket)
                    }
                }
                uri.startsWith("/playlist.m3u") -> {
                    servePlaylist(socket)
                }
                uri.startsWith("/status") -> {
                    serveStatus(socket)
                }
                else -> {
                    sendNotFound(socket)
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Client socket handled/closed: ${e.message}")
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun findTrack(trackId: String): NaviromTrack? {
        val current = currentTrackProvider()
        if (current?.id == trackId) return current
        return currentQueueProvider().firstOrNull { it.id == trackId }
    }

    private fun serveTrack(socket: Socket, method: String, trackId: String, rangeHeader: String?) {
        val cachedFile = downloadManager.getLocalFileForTrack(trackId)
        if (cachedFile.exists() && cachedFile.length() > 0) {
            serveLocalFile(socket, method, cachedFile, rangeHeader)
            return
        }

        val rawStreamUrl = findTrack(trackId)?.streamUrl?.takeIf { it.isNotBlank() }
        val resolver = urlResolverProvider()
        val streamUrl = rawStreamUrl?.let { resolver?.invoke(it) ?: it }
        if (!streamUrl.isNullOrEmpty()) {
            serveProxyUrl(socket, method, streamUrl, rangeHeader)
            return
        }

        sendNotFound(socket)
    }

    private fun serveLocalFile(socket: Socket, method: String, file: File, rangeHeader: String?) {
        val totalLength = file.length()
        val mimeType = when {
            file.name.endsWith(".flac", ignoreCase = true) -> "audio/flac"
            file.name.endsWith(".wav", ignoreCase = true) -> "audio/wav"
            file.name.endsWith(".aac", ignoreCase = true) -> "audio/aac"
            file.name.endsWith(".m4a", ignoreCase = true) -> "audio/mp4"
            file.name.endsWith(".ogg", ignoreCase = true) -> "audio/ogg"
            else -> "audio/mpeg"
        }

        var startByte = 0L
        var endByte = totalLength - 1L
        var isPartial = false

        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
            val rangeVal = rangeHeader.removePrefix("bytes=").trim()
            val dashIdx = rangeVal.indexOf("-")
            if (dashIdx != -1) {
                val startStr = rangeVal.substring(0, dashIdx).trim()
                val endStr = rangeVal.substring(dashIdx + 1).trim()
                if (startStr.isNotEmpty()) {
                    startByte = startStr.toLongOrNull() ?: 0L
                }
                if (endStr.isNotEmpty()) {
                    endByte = endStr.toLongOrNull() ?: (totalLength - 1L)
                }
                if (startByte <= endByte && endByte < totalLength) {
                    isPartial = true
                }
            }
        }

        val contentLength = endByte - startByte + 1L
        val out = BufferedOutputStream(socket.getOutputStream())
        val writer = PrintWriter(OutputStreamWriter(out))

        if (isPartial) {
            writer.print("HTTP/1.1 206 Partial Content\r\n")
            writer.print("Content-Range: bytes $startByte-$endByte/$totalLength\r\n")
        } else {
            writer.print("HTTP/1.1 200 OK\r\n")
        }
        writer.print("Content-Type: $mimeType\r\n")
        writer.print("Content-Length: $contentLength\r\n")
        writer.print("Accept-Ranges: bytes\r\n")
        writer.print("Connection: keep-alive\r\n")
        writer.print("Access-Control-Allow-Origin: *\r\n")
        writer.print("\r\n")
        writer.flush()

        if (method != "HEAD") {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(startByte)
                val buffer = ByteArray(32 * 1024)
                var bytesRemaining = contentLength
                while (bytesRemaining > 0) {
                    val toRead = minOf(buffer.size.toLong(), bytesRemaining).toInt()
                    val read = raf.read(buffer, 0, toRead)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    bytesRemaining -= read
                }
                out.flush()
            }
        }
    }

    private fun serveProxyUrl(socket: Socket, method: String, urlString: String, rangeHeader: String?) {
        try {
            val url = URI(urlString).toURL()
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.requestMethod = method
            if (!rangeHeader.isNullOrBlank()) {
                conn.setRequestProperty("Range", rangeHeader)
            }
            conn.setRequestProperty("User-Agent", "Navirom/WlanAudioServer")
            conn.connect()

            val responseCode = conn.responseCode
            val out = BufferedOutputStream(socket.getOutputStream())
            val writer = PrintWriter(OutputStreamWriter(out))

            writer.print("HTTP/1.1 $responseCode ${conn.responseMessage ?: "OK"}\r\n")
            val contentType = conn.contentType ?: "audio/mpeg"
            writer.print("Content-Type: $contentType\r\n")
            val length = conn.contentLengthLong
            if (length > 0) {
                writer.print("Content-Length: $length\r\n")
            }
            conn.getHeaderField("Content-Range")?.let {
                writer.print("Content-Range: $it\r\n")
            }
            writer.print("Accept-Ranges: bytes\r\n")
            writer.print("Connection: keep-alive\r\n")
            writer.print("Access-Control-Allow-Origin: *\r\n")
            writer.print("\r\n")
            writer.flush()

            if (method != "HEAD") {
                val input = conn.inputStream
                val buffer = ByteArray(32 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    out.write(buffer, 0, read)
                }
                out.flush()
            }
            conn.disconnect()
        } catch (e: Exception) {
            Log.w(TAG, "Error proxying audio stream from $urlString: ${e.message}")
            try {
                val out = socket.getOutputStream()
                val writer = PrintWriter(OutputStreamWriter(out))
                writer.print("HTTP/1.1 502 Bad Gateway\r\n\r\n")
                writer.flush()
            } catch (_: Exception) {}
        }
    }

    private fun servePlaylist(socket: Socket) {
        val queue = currentQueueProvider()
        val ip = getLocalIpAddress()
        val out = BufferedOutputStream(socket.getOutputStream())
        val writer = PrintWriter(OutputStreamWriter(out))
        writer.print("HTTP/1.1 200 OK\r\n")
        writer.print("Content-Type: audio/x-mpegurl\r\n")
        writer.print("Access-Control-Allow-Origin: *\r\n")
        writer.print("\r\n")
        writer.print("#EXTM3U\r\n")
        queue.forEach { track ->
            val dur = track.durationSeconds.toLong().coerceAtLeast(0L)
            writer.print("#EXTINF:$dur,${track.artist} - ${track.title}\r\n")
            writer.print("http://$ip:$actualPort/audio/track/${track.id}\r\n")
        }
        writer.flush()
    }

    private fun jsonString(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append(String.format(Locale.US, "\\u%04x", ch.code)) else append(ch)
            }
        }
        append('"')
    }

    private fun serveWebPage(socket: Socket, method: String) {
        val html = WEB_PAGE.toByteArray(Charsets.UTF_8)
        val out = BufferedOutputStream(socket.getOutputStream())
        val writer = PrintWriter(OutputStreamWriter(out, Charsets.UTF_8))
        writer.print("HTTP/1.1 200 OK\r\n")
        writer.print("Content-Type: text/html; charset=utf-8\r\n")
        writer.print("Content-Length: ${html.size}\r\n")
        writer.print("Cache-Control: no-store\r\n")
        writer.print("Connection: close\r\n")
        writer.print("\r\n")
        writer.flush()
        if (method != "HEAD") {
            out.write(html)
            out.flush()
        }
    }

    private fun serveStatus(socket: Socket) {
        val track = currentTrackProvider()
        val playback = playbackStateProvider()
        val ip = getLocalIpAddress()
        val durationMs = playback?.durationMs?.takeIf { it > 0L }
            ?: ((track?.durationSeconds ?: 0) * 1000L)
        val positionMs = (playback?.currentPositionMs ?: 0L).coerceAtLeast(0L)
        val isPlaying = playback?.isPlaying == true
        val json = """
            {
                "status": "running",
                "ip": "$ip",
                "port": $actualPort,
                "isPlaying": $isPlaying,
                "positionMs": $positionMs,
                "currentTrack": {
                    "id": ${jsonString(track?.id ?: "")},
                    "title": ${jsonString(track?.title ?: "")},
                    "artist": ${jsonString(track?.artist ?: "")},
                    "album": ${jsonString(track?.album ?: "")},
                    "durationMs": $durationMs
                }
            }
        """.trimIndent()

        val out = BufferedOutputStream(socket.getOutputStream())
        val writer = PrintWriter(OutputStreamWriter(out, Charsets.UTF_8))
        writer.print("HTTP/1.1 200 OK\r\n")
        writer.print("Content-Type: application/json\r\n")
        writer.print("Content-Length: ${json.toByteArray(Charsets.UTF_8).size}\r\n")
        writer.print("Cache-Control: no-store\r\n")
        writer.print("Access-Control-Allow-Origin: *\r\n")
        writer.print("\r\n")
        writer.print(json)
        writer.flush()
    }

    private fun sendNotFound(socket: Socket) {
        try {
            val out = socket.getOutputStream()
            val writer = PrintWriter(OutputStreamWriter(out))
            writer.print("HTTP/1.1 404 Not Found\r\n")
            writer.print("Content-Type: text/plain\r\n")
            writer.print("Content-Length: 9\r\n\r\n")
            writer.print("Not Found")
            writer.flush()
        } catch (_: Exception) {}
    }

    @Synchronized
    fun stop() {
        isRunning.set(false)
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
        Log.i(TAG, "WLAN Audio Server stopped.")
    }
}

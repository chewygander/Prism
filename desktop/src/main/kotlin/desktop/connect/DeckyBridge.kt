package desktop.connect

import kotlinx.serialization.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import desktop.data.LibraryData
import com.prism.music.data.model.Song
import java.io.Closeable
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.security.SecureRandom

/** Local, same-user control. Never binds a LAN address or shares account secrets. */
class DeckyBridge(
    dataDir: File,
    private val remote: WebRemoteDesktop,
    private val ready: () -> Boolean,
    private val library: suspend () -> LibraryData,
    private val playlist: suspend (String) -> List<Song>,

    private val liked: () -> Boolean,
    private val toggleLike: () -> Unit,
    private val open: () -> Unit,
    private val hide: () -> Boolean,
    private val quit: () -> Unit,
) : Closeable {
    private val endpoint = File(dataDir, "decky-endpoint.json").toPath()
    private val token = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it.toInt() and 255) }
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    private val json = Json { ignoreUnknownKeys = true }

    private var collection: List<Song> = emptyList()
    private var libraryIds = emptySet<String>()

    init {
        try {
            val tmp = Files.createTempFile(endpoint.parent, ".decky-", ".tmp",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
            try {
                Files.writeString(tmp, buildJsonObject {
                    put("version", 1); put("port", server.localPort); put("token", token)
                }.toString())
                Files.move(tmp, endpoint, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } finally { Files.deleteIfExists(tmp) }
        } catch (e: Exception) {
            server.close()
            throw e
        }
        Thread({
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                client.use { socket ->
                    runCatching {
                        socket.soTimeout = 3000
                        val bytes = java.io.ByteArrayOutputStream()
                        val input = socket.getInputStream().buffered()
                        val deadline = System.nanoTime() + 3_000_000_000L
                        while (bytes.size() < 256 * 1024) {
                            if (System.nanoTime() > deadline) return@runCatching
                            val b = input.read()
                            if (b == -1) return@runCatching
                            if (b == 10) break
                            bytes.write(b)
                        }
                        if (bytes.size() >= 256 * 1024) return@runCatching
                        val request = json.parseToJsonElement(bytes.toString(Charsets.UTF_8)).jsonObject
                        val provided = request["token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val response = if (!MessageDigest.isEqual(token.toByteArray(), provided.toByteArray())) error("Unauthorized")
                            else runCatching { handle(request) }.getOrElse { error("Prism could not complete the action") }
                        socket.getOutputStream().apply { write((response + "\n").toByteArray(Charsets.UTF_8)); flush() }
                    }
                }
            }
        }, "prism-decky-local").apply { isDaemon = true; start() }
    }

    private fun error(message: String) = buildJsonObject { put("error", message) }.toString()
    private fun state(): String = buildJsonObject {
        val value = json.parseToJsonElement(remote.state()).jsonObject
        value.forEach { (k, v) -> put(k, v) }
        put("ready", ready())
        put("liked", liked())
    }.toString()

    private fun handle(r: JsonObject): String {
        fun string(key: String) = r[key]?.jsonPrimitive?.contentOrNull.orEmpty()
        val action = string("action")
        if (action == "state") return state()
        if (action == "search") return remote.search(string("query").take(300))
        if (action == "library") {
            val lib = runBlocking(Dispatchers.IO) { withTimeout(25_000) { library() } }
            val lists = lib.playlists.take(100)
            libraryIds = lists.map { it.id }.toSet()
            collection = lib.likedSongs
            return buildJsonObject {
                put("playlists", buildJsonArray { lists.forEach { list -> add(buildJsonObject {
                    put("id", list.id); put("title", list.title)
                }) } })
                put("songs", remote.deckySongs(collection)["songs"] ?: JsonArray(emptyList()))
            }.toString()
        }
        if (action == "playlist") {
            val id = string("id")
            if (id !in libraryIds) return error("Choose a playlist from your library")
            collection = runBlocking(Dispatchers.IO) { withTimeout(25_000) { playlist(id) } }
            return remote.deckySongs(collection).toString()
        }
        if (action == "open") { open(); return state() }
        if (action == "hide") { if (!hide()) return error("Only a Decky-started Prism can be hidden here"); return state() }
        if (action == "quit") { quit(); return """{"ok":true}""" }
        if (!ready()) return error("Prism is still restoring playback")
        val ok = when (action) {
            "playCollection" -> remote.deckyPlayList(collection, r["index"]?.jsonPrimitive?.intOrNull ?: -1)
            "playSong" -> remote.play(r["song"]?.jsonObject ?: return error("Choose a song"), string("mode"))
            "jump" -> remote.queue("jump", r["index"]?.jsonPrimitive?.intOrNull ?: -1, 0)
            "like" -> { toggleLike(); true }
            "play", "pause", "toggle", "next", "previous", "seek", "volume", "shuffle", "repeat" ->
                remote.control(action, r["value"]?.jsonPrimitive?.longOrNull)
            else -> false
        }
        return if (ok) state() else error("Prism could not perform that action")
    }

    override fun close() {
        runCatching { server.close() }
        runCatching { Files.deleteIfExists(endpoint) }
    }
}

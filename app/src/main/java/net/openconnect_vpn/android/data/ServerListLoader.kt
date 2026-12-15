package net.openconnect_vpn.android.data

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Xml
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

private const val MAX_BYTES = 256 * 1024
private const val TIMEOUT_MS = 10_000
private const val MAX_SERVERS = 512
private val SERVER_FIELDS = setOf("HostAddress", "HostName", "UserGroup", "Country", "Region", "City")

internal object ServerListLoader {
    fun bundled(context: Context, provider: BuiltInProvider): ServerList =
        context.assets.open("server-lists/${provider.asset}").use {
            ServerList(provider.source, parse(it.readBounded(), provider))
        }

    fun file(context: Context, uri: Uri): ServerList {
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBounded() }
        return ServerList(ServerListSource(ServerListSource.FILE, uri.toString()), parse(bytes))
    }

    fun refresh(source: ServerListSource): ServerList {
        val provider = if (source.kind == ServerListSource.BUILT_IN) {
            BuiltInProvider.valueOf(source.reference)
        } else {
            require(source.kind == ServerListSource.HTTPS)
            null
        }
        return ServerList(source, parse(download(provider?.url ?: source.reference), provider))
    }

    private fun download(address: String): ByteArray {
        var uri = URI(address)
        repeat(5) {
            require(uri.scheme.equals("https", ignoreCase = true) && uri.host != null &&
                uri.rawUserInfo == null && uri.rawFragment == null)
            val connection = uri.toURL().openConnection() as HttpsURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            try {
                when (connection.responseCode) {
                    200 -> {
                        require(connection.contentLengthLong <= MAX_BYTES)
                        return connection.inputStream.use { it.readBounded() }
                    }
                    301, 302, 303, 307, 308 ->
                        uri = uri.resolve(requireNotNull(connection.getHeaderField("Location")))
                    else -> throw IllegalArgumentException("Server list request failed")
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IllegalArgumentException("Too many server list redirects")
    }

    private fun InputStream.readBounded(): ByteArray {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            require(SystemClock.elapsedRealtime() <= deadline)
            val count = read(buffer)
            if (count == -1) return output.toByteArray()
            require(output.size() + count <= MAX_BYTES)
            output.write(buffer, 0, count)
        }
    }

    fun parse(bytes: ByteArray, provider: BuiltInProvider? = null): List<Server> {
        require(bytes.size <= MAX_BYTES)
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(bytes.inputStream(), null)

        val servers = mutableListOf<Server>()
        var listDepth = 0
        var seenList = false
        var fields: MutableMap<String, String>? = null
        var namespace = ""
        while (parser.advance() != XmlPullParser.END_DOCUMENT) {
            val depth = parser.depth
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    if (depth == 1) {
                        require(name == "AnyConnectProfile" || name == "ServerList")
                        namespace = parser.namespace
                    }
                    when {
                        name == "ServerList" && depth <= 2 && parser.namespace == namespace -> {
                            require(!seenList)
                            seenList = true
                            listDepth = depth
                        }
                        listDepth == 0 -> Unit
                        depth == listDepth + 1 -> {
                            require(name == "HostEntry" && parser.namespace == namespace)
                            fields = mutableMapOf()
                        }
                        depth == listDepth + 2 && parser.namespace == namespace &&
                            name in SERVER_FIELDS -> {
                            val entry = requireNotNull(fields)
                            require(name !in entry)
                            entry[name] = parser.fieldText()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (listDepth == 0) continue
                    if (depth == listDepth + 1) {
                        require(servers.size < MAX_SERVERS)
                        val entry = requireNotNull(fields)
                        val name = requireNotNull(entry["HostName"]).also { require(it.isNotBlank()) }
                        val address = vpnAddress(requireNotNull(entry["HostAddress"]), entry["UserGroup"].orEmpty())
                        val location = ServerLocation(
                            entry["Region"] ?: entry["Country"] ?: provider?.locationFor(name)?.region.orEmpty(),
                            entry["City"].orEmpty(),
                        )
                        servers += Server(address, name, location)
                        fields = null
                    }
                    if (depth == listDepth) listDepth = 0
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> {
                    if (listDepth != 0 && depth <= listDepth + 1) require(parser.text.isNullOrBlank())
                }
            }
        }
        require(servers.isNotEmpty())
        return servers
    }

    private fun XmlPullParser.advance(): Int = nextToken().also {
        if (it == XmlPullParser.DOCDECL || (it == XmlPullParser.ENTITY_REF && text == null)) {
            throw XmlPullParserException("Unsupported XML declaration or entity")
        }
    }

    private fun XmlPullParser.fieldText(): String = buildString {
        while (true) {
            when (advance()) {
                XmlPullParser.END_TAG -> break
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> append(text)
                XmlPullParser.COMMENT, XmlPullParser.PROCESSING_INSTRUCTION -> Unit
                else -> throw XmlPullParserException("Expected a server field value")
            }
            require(length <= 2048)
        }
    }.trim()
}

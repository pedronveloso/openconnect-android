package net.openconnect_vpn.android.data

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

/**
 * The mainland China address ranges: the list bundled with the app, or a newer
 * one downloaded and kept in the app's files. A download that does not parse is
 * thrown away, so the app always has a usable list.
 */
object ChinaRoutes {
    private const val SOURCE = "https://raw.githubusercontent.com/gaoyifan/china-operator-ip/ip-lists/china46.txt"
    private const val CACHE = "china-routes.txt"
    private const val ASSET = "china-routes.txt"
    private const val CONNECT_MS = 15_000
    private const val READ_MS = 30_000

    fun load(context: Context): ChinaRanges {
        val cached = File(context.filesDir, CACHE)
        if (cached.isFile) {
            DirectDomains.parseRanges(cached.readBytes())?.let { return it }
        }
        val bundled = context.assets.open(ASSET).use { it.readBytes() }
        return requireNotNull(DirectDomains.parseRanges(bundled)) { "The bundled China ranges are unusable" }
    }

    /** When the downloaded list was saved, or null if the bundled one is in use. */
    fun updatedAt(context: Context): Long? =
        File(context.filesDir, CACHE).takeIf { it.isFile }?.lastModified()

    /** Downloads, checks and keeps the list. Throws if anything is wrong; the old list stays. */
    @Throws(IOException::class)
    fun refresh(context: Context) {
        val bytes = download()
        if (DirectDomains.parseRanges(bytes) == null) throw IOException("The downloaded China ranges are unusable")
        val target = File(context.filesDir, CACHE)
        val temporary = File(context.filesDir, "$CACHE.tmp")
        temporary.writeBytes(bytes)
        if (!temporary.renameTo(target)) {
            temporary.delete()
            throw IOException("Could not save the China ranges")
        }
    }

    private fun download(): ByteArray {
        val uri = URI(SOURCE)
        val connection = uri.toURL().openConnection() as HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = CONNECT_MS
        connection.readTimeout = READ_MS
        try {
            if (connection.responseCode != 200) throw IOException("China ranges request failed")
            if (connection.contentLengthLong > DirectDomains.MAX_RANGE_BYTES) throw IOException("China ranges too big")
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            connection.inputStream.use { input ->
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    if (output.size() + count > DirectDomains.MAX_RANGE_BYTES) throw IOException("China ranges too big")
                    output.write(buffer, 0, count)
                }
            }
            return output.toByteArray()
        } finally {
            connection.disconnect()
        }
    }
}

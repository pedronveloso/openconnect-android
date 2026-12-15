package net.openconnect_vpn.android.data

import java.net.URI
import java.util.Locale

data class ServerLocation(val region: String = "", val city: String = "") {
    val label: String get() = listOf(city, region).filter(String::isNotBlank).joinToString(", ")
}

data class Server(
    val address: String,
    val name: String = address,
    val location: ServerLocation = ServerLocation(),
) {
    val identity: String get() = endpointIdentity(address)
}

data class ServerListSource(val kind: String, val reference: String) {
    val canRefresh: Boolean get() = kind != FILE

    companion object {
        const val BUILT_IN = "built-in"
        const val HTTPS = "https"
        const val FILE = "file"
    }
}

enum class BuiltInProvider(val asset: String) {
    CYBERFLY("profile.xml"),
    CYBERFLY_DIRECT("profile-direct.xml");

    val source: ServerListSource get() = ServerListSource(ServerListSource.BUILT_IN, name)
    val url: String get() = "https://download.cyberfly.org/$asset"

    fun locationFor(name: String): ServerLocation {
        val region = when (this) {
            CYBERFLY -> name.split('-', limit = 3).takeIf {
                it.size == 3 && it.first().matches(Regex("[A-Z]{2}"))
            }?.last().orEmpty()
            CYBERFLY_DIRECT -> name.removeSuffix("A").removeSuffix("B").removeSuffix("C")
        }
        return ServerLocation(region = region)
    }
}

data class ServerList(val source: ServerListSource, val servers: List<Server>)

data class ProfileServer(
    val selected: Server,
    val list: ServerList? = null,
    val overrides: Map<String, ServerLocation> = emptyMap(),
    val fromList: Boolean = list != null,
    val missing: Boolean = false,
) {
    fun location(server: Server): ServerLocation {
        val override = overrides[server.identity]
        return ServerLocation(
            override?.region?.ifBlank { server.location.region } ?: server.location.region,
            override?.city?.ifBlank { server.location.city } ?: server.location.city,
        )
    }

    fun refresh(updated: ServerList): ProfileServer {
        val previous = requireNotNull(list).source
        require(previous == updated.source ||
            (previous.kind == ServerListSource.FILE && updated.source.kind == previous.kind))
        if (!fromList) return copy(list = updated)
        val matches = updated.servers.filter { it.identity == selected.identity }
        val match = matches.firstOrNull { it.name == selected.name } ?: matches.firstOrNull()
        return copy(selected = match ?: selected, list = updated, missing = match == null)
    }
}

/** OpenConnect accepts an address with or without an HTTPS scheme. */
private fun endpointUri(address: String): URI? {
    val value = if ("://" in address) address else "https://$address"
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    return uri.takeIf {
        it.scheme == "https" && !it.host.isNullOrBlank() && it.rawUserInfo == null &&
            it.rawQuery == null && it.rawFragment == null && !it.rawAuthority.endsWith(":") &&
            (it.port == -1 || it.port in 1..65535)
    }
}

internal fun vpnAddress(address: String, group: String = ""): String {
    val value = address.trim()
    require(endpointUri(value) != null)
    if (group.isBlank()) return value
    val joined = value.trimEnd('/') + "/" + group.trim().trimStart('/').replace(" ", "%20")
    require(endpointUri(joined) != null)
    return joined
}

internal fun endpointIdentity(address: String): String {
    val uri = endpointUri(address) ?: return address
    val host = uri.host.lowercase(Locale.ROOT)
    val port = if (uri.port == -1) 443 else uri.port
    val path = uri.rawPath.removePrefix("/")
    return "https://$host:$port/$path"
}

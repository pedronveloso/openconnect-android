package net.openconnect_vpn.android.data

import android.content.SharedPreferences
import androidx.core.content.edit
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** A selection and all of its metadata are committed in one preference transaction. */
object ProfileServers {
    private const val ADDRESS = ProfileSettings.SERVER
    private const val DETAILS = "server_details"
    private const val ORIGINAL_ENDPOINT = "original_sign_in_endpoint"

    @JvmStatic
    fun session(prefs: SharedPreferences): ServerSession {
        val all = prefs.all
        val selection = read(all)
        val endpoint = selection.selected.identity
        val original = all[ORIGINAL_ENDPOINT] as? String ?: endpoint
        val scope = if (endpoint == original) "" else {
            val hash = MessageDigest.getInstance("SHA-256").digest(endpoint.toByteArray())
                .joinToString("") { "%02x".format(it) }
            "ENDPOINT-$hash-"
        }
        return ServerSession(
            selection.selected.address,
            selection.location(selection.selected).label,
            scope,
            selection.selected.name,
        )
    }

    fun read(prefs: SharedPreferences): ProfileServer = read(prefs.all)

    private fun read(all: Map<String, *>): ProfileServer {
        val address = all[ADDRESS] as? String ?: ""
        val details = all[DETAILS] as? String ?: return ProfileServer(Server(address))
        val json = JSONObject(details)
        val selected = json.getJSONObject("selected").server()
        val list = json.optJSONObject("list")?.let { saved ->
            val servers = saved.getJSONArray("servers")
            ServerList(
                ServerListSource(saved.getString("kind"), saved.getString("reference")),
                List(servers.length()) { servers.getJSONObject(it).server() },
            )
        }
        val overrides = json.getJSONObject("overrides")
        return ProfileServer(
            selected = if (selected.address == address) selected else Server(address),
            list = list,
            fromList = json.getBoolean("fromList"),
            missing = json.getBoolean("missing"),
            overrides = overrides.keys().asSequence().associateWith { overrides.getJSONObject(it).location() },
        )
    }

    fun save(prefs: SharedPreferences, selection: ProfileServer) {
        val json = JSONObject()
            .put("selected", selection.selected.json())
            .put("missing", selection.missing)
            .put("fromList", selection.fromList)
            .put("overrides", JSONObject(selection.overrides.mapValues { it.value.json() }))
        selection.list?.let { list ->
            json.put("list", JSONObject()
                .put("kind", list.source.kind)
                .put("reference", list.source.reference)
                .put("servers", JSONArray(list.servers.map { it.json() })))
        }
        prefs.edit {
            if (!prefs.contains(ORIGINAL_ENDPOINT)) {
                putString(ORIGINAL_ENDPOINT, endpointIdentity(prefs.getString(ADDRESS, "").orEmpty()))
            }
            putString(ADDRESS, selection.selected.address)
            putString(DETAILS, json.toString())
        }
    }

    fun forgetSaved(prefs: SharedPreferences) {
        prefs.edit { prefs.all.keys.filter { isSignInKey(it) || it.startsWith("ENDPOINT-") }.forEach(::remove) }
    }

    private fun JSONObject.server() = Server(getString("address"), getString("name"), location())
    private fun JSONObject.location() = ServerLocation(getString("region"), getString("city"))
    private fun Server.json() = location.json().put("address", address).put("name", name)
    private fun ServerLocation.json() = JSONObject().put("region", region).put("city", city)
}

internal fun isSignInKey(key: String): Boolean =
    key.startsWith("FORMDATA-") || key.startsWith("ACCEPTED-CERT-") ||
        key == "authgroup" || key == "password_field" || key == "password_field_save"

/** The address, display location and sign-in namespace are fixed for an entire VPN session. */
data class ServerSession(
    val address: String,
    val location: String,
    private val scope: String,
    /** What the server list calls it; may be blank. */
    val name: String = "",
) {
    fun key(key: String): String = if (isSignInKey(key)) scope + key else key

    fun signInPreferences(prefs: SharedPreferences): Map<String, *> = prefs.all
        .filterKeys { it.startsWith(scope) && isSignInKey(it.removePrefix(scope)) }
        .mapKeys { it.key.removePrefix(scope) }
}

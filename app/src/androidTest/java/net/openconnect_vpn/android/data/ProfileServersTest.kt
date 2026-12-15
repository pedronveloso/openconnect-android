package net.openconnect_vpn.android.data

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import java.io.File
import net.openconnect_vpn.android.core.ProfileManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.xmlpull.v1.XmlPullParserException

class ProfileServersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun bothProviderListsLoadFromAssets() {
        for (provider in BuiltInProvider.entries) {
            val list = ServerListLoader.bundled(context, provider)
            assertEquals(provider.source, list.source)
            assertTrue(list.servers.size >= 14)
            assertTrue(list.servers.all { it.location.region.isNotEmpty() })
        }
    }

    @Test
    fun fileImportKeepsNamePortGroupAndMissingLocationAndIgnoresClientSettings() {
        val file = File.createTempFile("server-list", ".xml", context.cacheDir)
        try {
            file.writeText("""
                <AnyConnectProfile xmlns="http://schemas.xmlsoap.org/encoding/">
                  <ClientInitialization><LocalLanAccess>true</LocalLanAccess></ClientInitialization>
                  <ServerList>
                    <HostEntry>
                      <HostName>Paris &amp; Lyon gateway</HostName><HostAddress>lab.example.com:8443</HostAddress>
                      <UserGroup>staff/engineering</UserGroup>
                    </HostEntry>
                  </ServerList>
                </AnyConnectProfile>
            """.trimIndent())
            val list = ServerListLoader.file(context, Uri.fromFile(file))
            val server = list.servers.single()
            assertEquals(ServerListSource.FILE, list.source.kind)
            assertEquals("Paris & Lyon gateway", server.name)
            assertEquals("lab.example.com:8443/staff/engineering", server.address)
            assertEquals("", server.location.label)
        } finally {
            file.delete()
        }
    }

    @Test
    fun malformedEmptyOversizedAndExternalEntityListsAreRejected() {
        assertThrows(Exception::class.java) { ServerListLoader.parse("<ServerList>".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { ServerListLoader.parse("<ServerList/>".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { ServerListLoader.parse(ByteArray(256 * 1024 + 1)) }
        val externalEntity = """
            <!DOCTYPE ServerList [<!ENTITY name SYSTEM "file:///dev/null">]>
            <ServerList><HostEntry><HostName>&name;</HostName><HostAddress>lab.example.com</HostAddress></HostEntry></ServerList>
        """.trimIndent()
        assertThrows(XmlPullParserException::class.java) { ServerListLoader.parse(externalEntity.toByteArray()) }
    }

    @Test
    fun switchingPreservesPreferencesAndScopesAllSavedSignInDataToTheStartingEndpoint() {
        val original = "vpn.example.com:8443/staff"
        val profile = ProfileManager.create(original)
        val prefs = profile.mPrefs
        try {
            val keys = listOf("FORMDATA-password", "FORMDATA-password-savePass", "ACCEPTED-CERT-pin",
                "authgroup", "password_field", "password_field_save")
            val included = setOf("test.example.app")
            prefs.edit {
                keys.forEach { putString(it, "original") }
                putString("per_app_mode", "include")
                putStringSet("per_app_list", included)
            }
            val active = ProfileServers.session(prefs)
            for (address in listOf("vpn.example.com:9443/staff", "vpn.example.com:8443/admin")) {
                ProfileServers.save(prefs, ProfileServer(Server(address, location = ServerLocation("United States"))))
                val next = ProfileServers.session(prefs)
                assertEquals(address, next.address)
                assertEquals("United States", next.location)
                assertTrue(next.signInPreferences(prefs).isEmpty())
                keys.forEach {
                    assertNotEquals(active.key(it), next.key(it))
                    assertNull(prefs.getString(next.key(it), null))
                }
            }
            assertEquals(original, active.address)
            assertEquals("", active.location)
            assertEquals("include", prefs.getString("per_app_mode", null))
            assertEquals(included, prefs.getStringSet("per_app_list", null))
            ProfileServers.save(prefs, ProfileServer(Server("https://VPN.EXAMPLE.COM:8443/staff")))
            val returned = ProfileServers.session(prefs)
            keys.forEach { assertEquals("original", prefs.getString(returned.key(it), null)) }
            ProfileServers.forgetSaved(prefs)
            assertTrue(returned.signInPreferences(prefs).isEmpty())
        } finally {
            ProfileManager.delete(profile.uuidString)
        }
    }

    @Test
    fun aFailedRefreshLeavesTheSavedSelectionUntouched() {
        val repository = ProfileRepository()
        val server = Server("lab.example.com:8443")
        val source = ServerListSource(ServerListSource.HTTPS, "https://user@localhost/profile.xml")
        val previous = ProfileServer(server, ServerList(source, listOf(server)))
        val profile = repository.create(previous)
        try {
            val prefs = ProfileManager.get(profile.uuid)!!.mPrefs
            assertThrows(IllegalArgumentException::class.java) { ServerListLoader.refresh(source) }
            assertEquals(previous, ProfileServers.read(prefs))
            assertFalse(ProfileServers.read(prefs).missing)
        } finally {
            repository.delete(profile.uuid)
        }
    }
}

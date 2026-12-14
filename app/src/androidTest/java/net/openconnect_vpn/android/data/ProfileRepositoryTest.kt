package net.openconnect_vpn.android.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import net.openconnect_vpn.android.core.ProfileManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfileRepositoryTest {
    private val repository = ProfileRepository()

    /** The editor looks a new profile up right after the list has been read again. */
    @Test
    fun aNewProfileSurvivesReadingTheProfilesAgain() {
        repeat(20) {
            val created = repository.create("vpn$it.example.com")
            val found = ProfileManager.get(created.uuid)
            repository.delete(created.uuid)
            assertNotNull("profile $it was lost", found)
        }
    }

    /** The connection reads a missing switch as off, so a new profile needs them all. */
    @Test
    fun aNewProfileHasItsDefaults() {
        val created = repository.create("defaults.example.com")
        val prefs = ProfileManager.get(created.uuid)!!.mPrefs

        assertTrue(prefs.getBoolean(ProfileSettings.DTLS, false))
        assertEquals("anyconnect", prefs.getString(ProfileSettings.PROTOCOL, null))
        assertEquals("defaults.example.com", prefs.getString(ProfileSettings.SERVER, null))
        repository.delete(created.uuid)
    }

    @Test
    fun importingALargeFileKeepsAllOfIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bytes = ByteArray(300_000) { (it % 251).toByte() }
        val source = File(context.cacheDir, "large.pem").apply { writeBytes(bytes) }
        val created = repository.create("files.example.com")
        val profile = ProfileManager.get(created.uuid)!!

        val stored = ProfileManager.storeFilePref(profile, ProfileSettings.CA_CERTIFICATE, Uri.fromFile(source))

        assertArrayEquals(bytes, File(context.filesDir, stored!!).readBytes())
        repository.delete(created.uuid)
        source.delete()
    }
}

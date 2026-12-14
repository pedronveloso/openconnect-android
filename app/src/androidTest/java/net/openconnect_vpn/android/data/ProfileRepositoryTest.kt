package net.openconnect_vpn.android.data

import net.openconnect_vpn.android.core.ProfileManager
import org.junit.Assert.assertNotNull
import org.junit.Test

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
}

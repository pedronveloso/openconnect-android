package net.openconnect_vpn.android.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import net.openconnect_vpn.android.MainActivity
import net.openconnect_vpn.android.VpnProfile
import net.openconnect_vpn.android.data.LoginResponder
import net.openconnect_vpn.android.data.ProfileRepository
import net.openconnect_vpn.android.data.ProfileServers
import net.openconnect_vpn.android.data.Prompt
import net.openconnect_vpn.android.data.Prompts
import net.openconnect_vpn.android.data.TunnelBytes
import net.openconnect_vpn.android.data.TunnelTrafficSnapshot
import org.infradead.libopenconnect.LibOpenConnect.VPNStats
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Run with misc/test-server/test-traffic.sh on a disposable emulator. */
class VpnTrafficIntegrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = ProfileRepository()
    private val profiles = mutableListOf<VpnProfile>()
    private val binding = LinkedBlockingQueue<OpenVpnService>()
    private lateinit var activity: ActivityScenario<MainActivity>
    private lateinit var service: OpenVpnService
    private lateinit var certificateSha1: String
    private var bound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            binding.add((binder as OpenVpnService.LocalBinder).service)
        }

        override fun onServiceDisconnected(name: ComponentName) = Unit
    }

    @Before
    fun connectService() {
        val fingerprint = InstrumentationRegistry.getArguments().getString("ocservCertificateSha1")
        assumeTrue("Requires the emulator and local ocserv fixture", fingerprint != null)
        certificateSha1 = checkNotNull(fingerprint)
        assertNull("Grant VPN consent on the emulator before running this test", VpnService.prepare(context))
        activity = ActivityScenario.launch(MainActivity::class.java)
        bound = context.bindService(
            Intent(context, OpenVpnService::class.java).setAction(OpenVpnService.START_SERVICE),
            connection,
            Context.BIND_AUTO_CREATE,
        )
        assertTrue(bound)
        service = checkNotNull(binding.poll(10, TimeUnit.SECONDS)) { "VPN service did not bind" }
        assertEquals(OpenConnectManagementThread.STATE_DISCONNECTED, service.connectionState)
    }

    @After
    fun disconnectService() {
        try {
            if (::service.isInitialized) {
                activity.onActivity {
                    when (val prompt = Prompts.current.value) {
                        is Prompt.Login -> prompt.responder.cancel()
                        is Prompt.Certificate -> prompt.responder.reject()
                        null -> Unit
                    }
                    service.stopVPN()
                }
                waitFor("VPN disconnect") {
                    Unit.takeIf { service.connectionState == OpenConnectManagementThread.STATE_DISCONNECTED }
                }
            }
        } finally {
            if (bound) context.unbindService(connection)
            if (::activity.isInitialized) activity.close()
            profiles.forEach { repository.delete(it.uuidString) }
        }
    }

    @Test
    fun failedLoginAndProfileSwitchKeepTrafficInItsOwnSession() {
        val first = profile()
        val second = profile()
        start(first)
        submitCredentials(PASSWORD)
        connectedTraffic()
        transferAndWait()

        start(second)
        val failed = submitCredentials("incorrect")
        val retry = loginPrompt(after = failed)
        assertEquals(second.uuidString, service.profile?.uuidString)
        assertNull(service.tunnelTraffic)
        activity.onActivity { retry.responder.cancel() }
        waitFor("the failed attempt to stop") {
            Unit.takeIf { service.connectionState == OpenConnectManagementThread.STATE_DISCONNECTED }
        }
        assertNull(service.tunnelTraffic)

        start(second)
        submitCredentials(PASSWORD)
        assertEquals(TunnelBytes(), connectedTraffic().appBytes())
        val secondTraffic = transferAndWait()

        // An older management thread can finish after the service starts its replacement.
        val stale = OpenConnectManagementThread(context, first, service, ProfileServers.session(first.mPrefs))
        service.setStats(stale, VPNStats().apply { rxBytes = Long.MAX_VALUE })
        service.setConnectionState(stale, OpenConnectManagementThread.STATE_DISCONNECTED)
        service.threadDone(stale)
        assertEquals(OpenConnectManagementThread.STATE_CONNECTED, service.connectionState)
        assertTrue(service.stats.rxBytes != Long.MAX_VALUE)
        assertTrue(requireNotNull(service.tunnelTraffic).appBytes().total >= secondTraffic.total)

        activity.onActivity { service.stopVPN() }
        waitFor("VPN disconnect") {
            Unit.takeIf { service.connectionState == OpenConnectManagementThread.STATE_DISCONNECTED }
        }
        assertNull(service.tunnelTraffic)
    }

    @Test
    fun liveAppFilterChangePreservesTrafficAndResumesWithoutLogin() {
        val profile = profile()
        start(profile)
        submitCredentials(PASSWORD)
        connectedTraffic()
        val before = transferAndWait()
        val startedAt = requireNotNull(service.startTime).time
        val oldInterface = waitFor("VPN interface", ::vpnInterface)

        activity.onActivity {
            profile.mPrefs.edit()
                .putString("per_app_mode", "exclude")
                .putStringSet("per_app_list", setOf("com.android.settings"))
                .apply()
            service.applyAppFilter()
        }

        waitFor("replacement VPN interface") { vpnInterface()?.takeIf { it != oldInterface } }
        val afterSwap = connectedTraffic().appBytes()
        assertTrue(afterSwap.received >= before.received)
        assertTrue(afterSwap.sent >= before.sent)
        transferAndWait(afterSwap)
        assertEquals(startedAt, service.startTime?.time)
        assertNull(Prompts.current.value)
    }

    private fun profile(): VpnProfile =
        requireNotNull(ProfileManager.get(repository.create(SERVER).uuid)).also(profiles::add)

    private fun start(profile: VpnProfile) {
        activity.onActivity {
            it.startService(Intent(it, OpenVpnService::class.java).putExtra(OpenVpnService.EXTRA_UUID, profile.uuidString))
        }
    }

    private fun loginPrompt(after: LoginResponder? = null): Prompt.Login {
        var accepted: Prompt.Certificate? = null
        return waitFor("login prompt") {
            when (val prompt = Prompts.current.value) {
                is Prompt.Certificate -> {
                    if (prompt !== accepted) {
                        assertTrue("Unexpected fixture certificate", certificateSha1.equals(prompt.sha1, ignoreCase = true))
                        activity.onActivity { prompt.responder.acceptOnce() }
                        accepted = prompt
                    }
                    null
                }
                is Prompt.Login -> prompt.takeIf { it.responder !== after }
                null -> null
            }
        }
    }

    private fun submitCredentials(password: String): LoginResponder {
        var prompt = loginPrompt()
        repeat(2) {
            val form = prompt
            activity.onActivity {
                form.fields.forEach { field -> form.responder.edit(field.id, if (field.secret) password else "tester") }
                form.responder.setSavePassword(false)
                form.responder.submit()
            }
            if (form.fields.any { it.secret }) return form.responder
            prompt = loginPrompt(after = form.responder)
        }
        throw AssertionError("Fixture login did not prompt for a password")
    }

    private fun connectedTraffic(): TunnelTrafficSnapshot =
        waitFor("available VPN traffic counters") { service.tunnelTraffic?.takeIf { it.available } }

    private fun transferAndWait(before: TunnelBytes = TunnelBytes()): TunnelBytes {
        // Send a transfer from Shell so the test exercises attribution to an app outside the VPN process.
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
            "/data/local/tmp/pnv-traffic-curl -fsS --connect-timeout 3 --max-time 10 " +
                "--retry 2 --retry-all-errors -o /dev/null -w %{size_download} http://192.168.99.1:8000/sample.bin",
        )
        val received = ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use {
            it.readText().trim().toLongOrNull()
        }
        assertEquals("The fixture download should complete", FIXTURE_SIZE, received)
        return waitFor("traffic attributed to Shell") {
            service.tunnelTraffic?.appBytes()?.takeIf {
                it.received >= before.received + FIXTURE_SIZE && it.sent > before.sent
            }
        }
    }

    private fun TunnelTrafficSnapshot.appBytes(): TunnelBytes = apps[SHELL_UID] ?: TunnelBytes()

    private fun vpnInterface(): String? {
        val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        return connectivity.getLinkProperties(connectivity.activeNetwork)?.interfaceName?.takeIf { it.startsWith("tun") }
    }

    private fun <T : Any> waitFor(description: String, found: () -> T?): T {
        val deadline = SystemClock.elapsedRealtime() + 20_000
        do {
            found()?.let { return it }
            SystemClock.sleep(50)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("Timed out waiting for $description (state ${service.connectionStateName})")
    }

    private companion object {
        const val SERVER = "10.0.2.2:4443"
        const val PASSWORD = "test-pass"
        const val SHELL_UID = 2000
        const val FIXTURE_SIZE = 4L * 1024 * 1024
    }
}

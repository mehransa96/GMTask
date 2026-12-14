package com.example.security

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.AppContainer
import com.example.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * App lock on a device: while locked no app content is composed, the lock survives an activity
 * recreation (rotation), and with a 0-minute timeout the app locks again after going to the
 * background. The lock only applies when the device can authenticate, so the test sets a
 * temporary screen-lock PIN (a device credential, supported through AndroidX) and removes it afterwards;
 * without one the app must stay usable instead of locking the user out.
 */
@RunWith(AndroidJUnit4::class)
class AppLockInstrumentedTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val container = AppContainer.from(InstrumentationRegistry.getInstrumentation().targetContext)
    private val lock = container.appLock
    private val timeoutMs = 15_000L

    private val lockScreen = hasTestTag("btn_biometric_unlock")
    private val appContent = hasTestTag("fab_add_task") or hasTestTag("auth_welcome_dialog")

    private fun visible(m: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    private fun waitVisible(m: androidx.compose.ui.test.SemanticsMatcher) = compose.waitUntil(timeoutMs) { visible(m) }

    @Before
    fun enableLock(): Unit = runBlocking {
        container.preferences.setBiometricLockEnabled(true)
        container.preferences.setAutoLockTimeoutMinutes(0)
        lock.lockNow()
    }

    @After
    fun disableLock(): Unit = runBlocking {
        container.preferences.setBiometricLockEnabled(false)
        lock.unlock()
        shell("locksettings clear --old $PIN")
    }

    private fun shell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes().decodeToString() }
    }

    private fun setDevicePin() {
        shell("locksettings set-pin $PIN")
        assertTrue(
            "device credential not available after setting a PIN",
            BiometricAuthManager(InstrumentationRegistry.getInstrumentation().targetContext).checkCapability() ==
                BiometricCapability.AVAILABLE
        )
    }

    @Test
    fun withoutDeviceCredentialTheLockNeverLocksTheUserOut() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitVisible(appContent)
            assertTrue(!visible(lockScreen))
        }
    }

    @Test
    fun lockedAppShowsNoContentSurvivesRecreationAndRelocksAfterBackground() {
        setDevicePin()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitVisible(lockScreen)
            assertTrue("app content composed while locked", !visible(appContent))

            scenario.recreate()
            waitVisible(lockScreen)
            assertTrue("rotation revealed app content", !visible(appContent))

            lock.unlock()
            waitVisible(appContent)

            scenario.moveToState(Lifecycle.State.CREATED) // onStop: backgrounded
            scenario.moveToState(Lifecycle.State.RESUMED) // onStart: 0-minute timeout -> lock
            waitVisible(lockScreen)
            assertTrue(!visible(appContent))
        }
    }

    private companion object {
        const val PIN = "4826"
    }
}

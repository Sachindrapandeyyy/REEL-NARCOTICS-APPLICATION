package com.zenith.focus

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.zenith.focus.core.designsystem.ZenithFocusTheme
import com.zenith.focus.core.update.*
import com.zenith.focus.domain.model.*
import com.zenith.focus.domain.nuclear.*
import com.zenith.focus.feature.home.HomeScreen
import com.zenith.focus.feature.applock.*
import com.zenith.focus.feature.settings.SettingsScreen
import com.zenith.focus.feature.stats.StatisticsScreen
import java.io.File
import org.junit.*
import org.junit.runner.RunWith
import org.junit.Assert.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h851dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UiCheck {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private fun save(name: String) {
        ui.waitForIdle()
        val bitmap = ui.runOnIdle {
            val view = ui.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val output = File(requireNotNull(System.getProperty("uiOutput"))).apply { mkdirs() }
        val small = Bitmap.createScaledBitmap(bitmap, 393, 851, true)
        File(output, name + "-small.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG,100,it) }
        File(output, name + ".png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }

    @Test fun settingsAndPledge() {
        var mode = ""
        var frozen = true
        var savedPhrase = ""
        ui.setContent {
            ZenithFocusTheme(false) {
                Scaffold(bottomBar = { ZenithBottomNavigation(3, {}, {}) }) { padding ->
                    Box(Modifier.padding(padding)) {
                        SettingsScreen(ProtectionConfig(), isServiceConnected = true,
                            onSetTheme = { mode = it }, onUpdateProtectionConfig = {
                                frozen = it.protectFromFreezer
                                savedPhrase = it.unlockPhrase
                            })
                    }
                }
            }
        }
        ui.onNodeWithText("Battery optimization").assertIsDisplayed()
        save("freezer")
        ui.onNodeWithText("Battery optimization").performClick()
        val opened = org.robolectric.Shadows.shadowOf(ui.activity).nextStartedActivity
        assertEquals(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, opened.action)
        ui.onNodeWithText("Freezer protection").performScrollTo().performClick()
        ui.runOnIdle { assertFalse(frozen) }
        ui.onNodeWithText("Pledge Unlock Phrase").assertExists()
        ui.onNodeWithText("About", substring=true).performScrollTo()
        ui.onNodeWithText("Installed version").performScrollTo()
        ui.onNodeWithText("Dark").performClick()
        ui.runOnIdle { assertEquals("DARK", mode) }
        ui.onNodeWithText("GOD MODE", substring=true).assertDoesNotExist()
        ui.onNodeWithText("ADB", substring=true).assertDoesNotExist()
        save("settings")
        ui.onNodeWithText("Pledge Unlock Phrase").performScrollTo().performClick()
        ui.onNode(hasSetTextAction()).performTextReplacement("  I choose quiet mornings  ")
        ui.onNodeWithText("SAVE").performClick()
        ui.runOnIdle { assertEquals("I choose quiet mornings", savedPhrase) }
    }
    @Test fun activeFocusCannotChangePin() {
        ui.setContent {
            ZenithFocusTheme(true) {
                SettingsScreen(ProtectionConfig(), isServiceConnected = true, isLockActive = true, appTheme = "DARK")
            }
        }
        ui.onNodeWithText("Focus PIN").performScrollTo().performClick()
        ui.onNodeWithText("Set Focus PIN").assertDoesNotExist()
        ui.onNodeWithText("Installed version").performScrollTo()
        save("dark")
    }
    @Test fun autoCheckPreservesOfferAndManualCheckBypassesCooldown() {
        var checks = 0
        var lastSuccess = 0L
        val repo = object : UpdateRepository {
            override suspend fun fetchLatestManifest(manifestUrl: String): Result<UpdateManifest> {
                checks++
                assertEquals("https://reel-narcotics.vercel.app/latest/update.json", manifestUrl)
                return Result.success(UpdateManifest(1, ui.activity.packageName, 9999, "future", 1, false, "",
                    ApkMetadata("https://example.org/future.apk", sizeBytes = 123, sha256 = "b".repeat(64)), emptyList()))
            }
            override suspend fun getLastCheckedTime() = lastSuccess
            override suspend fun saveLastCheckedTime(timestamp: Long) { lastSuccess = timestamp }
        }
        val manager = UpdateManager(ui.activity, repo)
        ui.runOnIdle { manager.onForeground() }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Checks=$checks, state=${manager.state.value}", manager.state.value is UpdateState.Available)
        ui.runOnIdle {
            manager.onForeground()
            assertEquals(1, checks)
            assertTrue(lastSuccess > 0L)
            manager.resetState()
            manager.onForeground()
        }
        ui.runOnIdle {
            assertEquals(1, checks)
            manager.checkForUpdates()
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Checks=$checks, state=${manager.state.value}", manager.state.value is UpdateState.Available)
        assertEquals(2, checks)
    }

    @Test fun shields() {
        ui.setContent {
            ZenithFocusTheme(false) {
                Scaffold(bottomBar = { ZenithBottomNavigation(1, {}, {}) }) { padding ->
                    Box(Modifier.padding(padding)) {
                        com.zenith.focus.feature.protection.ProtectionScreen(
                            NuclearSession(), ProtectionConfig(), onToggleCategory = { _, _ -> },
                            onToggleBrowserProtection = {}, onToggleStrictMode = {})
                    }
                }
            }
        }
        ui.onNode(hasText("Shields") and hasClickAction().not()).assertIsDisplayed()
        save("shields")
    }

    @Test fun stats() {
        ui.setContent { ZenithFocusTheme(false) { StatisticsScreen(1,2,emptyList(),0,0,0,1) } }
        ui.onNodeWithText("CSV", substring=true).assertDoesNotExist()
        ui.onNodeWithText("Clear", substring=true).assertDoesNotExist()
        save("stats")
    }
    @Test fun appLock() {
        val apps = AppLockConfig(true, mapOf("com.whatsapp" to LockedAppRule("com.whatsapp", "WhatsApp", AppLockMode.FOCUS)))
        var added = false
        ui.setContent {
            ZenithFocusTheme(false) {
                AppLockScreen(apps,false,false,true,{},{},{},{added=true},{_,_->},{})
            }
        }
        ui.onNodeWithText("Focus").performClick()
        ui.onNodeWithText("WhatsApp").assertIsDisplayed()
        save("apps")
        ui.onNodeWithText("Lock More Apps").performClick()
        ui.runOnIdle { assertTrue(added) }
    }
    @Test fun focusTimerAndUnlock() {
        var unlocked = false
        val now = System.currentTimeMillis()
        val lock = LockState(true, now-600000, now+900000)
        ui.setContent {
            ZenithFocusTheme(true) {
                Scaffold(bottomBar = { ZenithBottomNavigation(0, {}, {}) }) { padding ->
                    Box(Modifier.padding(padding)) {
                        HomeScreen(NuclearSession(),lock,true,3,
                            focusStreakDays=2, onArmNuclearClicked={}, onStartLockClicked={}, onUnlockClicked={unlocked=true},
                            onNavigateProtection={},onNavigateStats={})
                    }
                }
            }
        }
        ui.onNodeWithText("Choose duration").assertDoesNotExist()
        save("focus")
        ui.onNodeWithText("Unlock Focus Lock").performClick()
        ui.runOnIdle { assertTrue(unlocked) }
    }

    @Test fun appLockPicker() {
        val repo = object : com.zenith.focus.domain.repository.AppLockRepository {
            override val appLockConfig = kotlinx.coroutines.flow.MutableStateFlow(AppLockConfig())
            override suspend fun setAppLockEnabled(enabled:Boolean) {}
            override suspend fun lockApp(packageName:String,appName:String,mode:AppLockMode) {}
            override suspend fun lockApps(apps:List<Pair<String,String>>,mode:AppLockMode) {}
            override suspend fun updateAppLockMode(packageName:String,mode:AppLockMode) {}
            override suspend fun unlockApp(packageName:String) = true
            override suspend fun getInstalledApps() = listOf(
                InstalledAppInfo("org.telegram.messenger","Telegram"),
                InstalledAppInfo("com.whatsapp","WhatsApp"),
                InstalledAppInfo("com.google.android.gm","Gmail", isLocked=true, lockMode=AppLockMode.PERMANENT))
        }
        var outcome = emptyList<String>()
        var selectedMode: AppLockMode? = null
        ui.setContent { ZenithFocusTheme { AppPickerDialog(repo,AppLockMode.FOCUS,{}) { selected, mode ->
            outcome = selected.map { it.second }
            selectedMode = mode
        } } }
        ui.onNodeWithText("Gmail").assertDoesNotExist()
        ui.onNodeWithText("Telegram").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("whats")
        ui.onNodeWithText("Select All (1)").performClick()
        ui.onNodeWithText("Lock (2)").performClick()
        ui.runOnIdle {
            assertEquals(listOf("Telegram","WhatsApp"),outcome)
            assertEquals(AppLockMode.FOCUS,selectedMode)
        }
    }

    @Test fun appRulesReadOnlyDuringFocus() {
        val apps = AppLockConfig(true, mapOf("com.whatsapp" to LockedAppRule("com.whatsapp", "WhatsApp", AppLockMode.FOCUS)))
        ui.setContent {
            ZenithFocusTheme(false) { AppLockScreen(apps,false,true,true,{},{},{},{},{_,_->},{}) }
        }
        ui.onNodeWithText("Lock More Apps").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Unlock").assertIsNotEnabled()
    }

    @Test fun nuclearSetupReviewsSelectionBeforeStarting() {
        var duration = 0L
        var activated = false
        ui.setContent {
            ZenithFocusTheme {
                com.zenith.focus.feature.nuclear.NuclearArmingDialog(
                    nuclearAppsCount = 2, isServiceConnected = true, onDismiss = {},
                    onArmSession = { millis, _ -> duration = millis },
                    onConfirmActivation = { activated = true }
                )
            }
        }
        ui.onNodeWithText("5 MIN").performScrollTo().performClick()
        ui.onNodeWithText("ACTIVATE ADMIN", substring = true).assertDoesNotExist()
        ui.onNodeWithText("Review").performScrollTo().performClick()
        ui.onNodeWithText("FINAL CONFIRMATION").assertExists()
        ui.onNodeWithText("HOLD TO ACTIVATE").performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(300000L, duration)
            assertFalse(activated)
        }
    }

    @Test fun nuclearActionExtendsCurrentSession() {
        var extended = false
        val now = System.currentTimeMillis()
        val session = NuclearSession(status = NuclearSessionStatus.ACTIVE,
            startTimeMillis = now, endTimeMillis = now + 600000L, durationMillis = 600000L)
        ui.setContent {
            ZenithFocusTheme {
                HomeScreen(session,LockState(),true,0,
                    focusStreakDays=0, onArmNuclearClicked={ extended = true }, onStartLockClicked={},
                    onUnlockClicked={}, onNavigateProtection={}, onNavigateStats={})
            }
        }
        ui.onNodeWithText("Choose duration").assertDoesNotExist()
        ui.onNodeWithText("Unlock Focus Lock").assertDoesNotExist()
        ui.onNodeWithText("Extend Nuclear Mode").performClick()
        ui.runOnIdle { assertTrue(extended) }
    }

    @Test fun home() {
        ui.setContent {
            ZenithFocusTheme(false) {
                Scaffold(bottomBar = { ZenithBottomNavigation(0, {}, {}) }) { padding ->
                    Box(Modifier.padding(padding)) {
                        HomeScreen(NuclearSession(),LockState(),true,8,
                            focusStreakDays=4, onArmNuclearClicked={}, onStartLockClicked={}, onUnlockClicked={},
                            onNavigateProtection={},onNavigateStats={})
                    }
                }
            }
        }
        ui.onNodeWithText("Reel Narcotics").assertIsDisplayed()
        ui.onNodeWithText("GPay", substring=true).assertDoesNotExist()
        ui.onNodeWithText("UPI Safe", substring=true).assertDoesNotExist()
        ui.onNodeWithText("Choose duration").assertIsDisplayed().performClick()
        save("home")
    }
}

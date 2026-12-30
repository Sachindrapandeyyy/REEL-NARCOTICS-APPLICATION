package com.zenith.focus.accessibility

import com.zenith.focus.accessibility.analyzer.ScreenContext
import com.zenith.focus.accessibility.detector.TamperDetectionEngine
import com.zenith.focus.accessibility.detector.XosFreezerFlow
import org.junit.Assert.*
import org.junit.Test

class FreezerSessionTest {
    private val launcher = "com.transsion.xoslauncher"
    private val name = "Reel Narcotics"
    private val picker = ScreenContext(
        launcher, className = "SelectApps", visibleTexts = listOf("Add to Freezer", name)
    )
    private fun protects(
        context: ScreenContext, focus: Boolean = true, nuclear: Boolean = false, enabled: Boolean = true
    ) = TamperDetectionEngine.sessionIntervention(
        context, focus, nuclear, enabled, name, "com.zenith.focus"
    )?.isFreezerTamper == true

    @Test fun onlyDuringAnEnabledSession() {
        assertTrue(protects(picker))
        assertTrue(protects(picker, focus = false, nuclear = true))
        assertFalse(protects(picker, focus = false))
        assertFalse(protects(picker, enabled = false, nuclear = true))
    }

    @Test fun ordinaryFolderPickerAndLongPressAreNotFreezeActions() {
        listOf(
            picker.copy(visibleTexts = listOf(name, "Add apps", "Gallery"), viewIds = setOf("select_apps")),
            ScreenContext(launcher, "Workspace", visibleTexts = listOf(name, "Freezer", "Camera")),
            ScreenContext(launcher, "PopupMenu", visibleTexts = listOf(name, "App info")),
            ScreenContext("com.transsion.phonemaster", visibleTexts = listOf("Freezer", name, "Storage")),
            ScreenContext("com.catchingnow.icebox", visibleTexts = listOf(name, "Unfreeze")),
            ScreenContext("com.samsung.android.lool", visibleTexts = listOf(name, "Never sleeping apps"))
        ).forEach { assertFalse(it.toString(), protects(it, nuclear = true)) }
    }

    @Test fun matchesHindiAndEnglishActionsInAccessibilityDescriptions() {
        for (action in listOf("Freeze", "Add to Freezer", "फ्रीज़ करें", "फ्रीजर में जोड़ें")) {
            val screen = ScreenContext(launcher, "FrameLayout", classNames = setOf("PopupMenu"),
                contentDescriptions = listOf("Reel Narcotics, app", action, action))
            assertTrue(action, protects(screen))
        }
    }

    @Test fun requiresCurrentAppAndCorrectTarget() {
        assertFalse(protects(picker.copy(selectedTexts = setOf("Camera"))))
        assertTrue(protects(picker.copy(selectedTexts = setOf(name))))
        assertFalse(protects(picker.copy(visibleTexts = listOf("Add to Freezer", "Narcotics"))))
        assertFalse(protects(picker.copy(visibleTexts = listOf("Add to Freezer", "Reel Narcotics Preview"))))
        assertFalse(protects(picker.copy(visibleTexts = listOf("Add to Freezer", "Camera")), nuclear = true))
        assertFalse(protects(ScreenContext("com.catchingnow.icebox", visibleTexts = listOf("Camera")), nuclear = true))
    }

    @Test fun recognisesSupportedPowerAndFreezerScreens() {
        listOf(
            ScreenContext("com.samsung.android.lool", visibleTexts = listOf("Deep sleeping apps", name)),
            ScreenContext("com.oplus.battery", contentDescriptions = listOf("App Quick Freeze", name)),
            ScreenContext("com.miui.powerkeeper", visibleTexts = listOf("Restrict background activity", name)),
            ScreenContext("com.transsion.phonemaster", classNames = setOf("FreezerActivity"), visibleTexts = listOf(name)),
            ScreenContext("com.vendor.battery", classNames = setOf("AppFreezerActivity"),
                viewIds = setOf("freezer_app_list"), visibleTexts = listOf(name))
        ).forEach { assertTrue(it.toString(), protects(it)) }
    }

    @Test fun unrelatedMessagesAndRecoveryPagesAreNotFreezerScreens() {
        for (pkg in listOf("com.example.sms", "com.whatsapp", "com.android.chrome", "com.example.hailweather")) {
            val screen = ScreenContext(pkg, visibleTexts = listOf(name, "Freeze", "Deep sleeping apps"))
            assertFalse(protects(screen, nuclear = true))
        }
        val recovery = ScreenContext("com.android.settings", visibleTexts = listOf(name, "Accessibility", "Turn off"))
        assertNull(TamperDetectionEngine.sessionIntervention(recovery, true, false, true, name, "com.zenith.focus"))
    }

    private val folder = ScreenContext(launcher, viewIds = setOf("freezer_title", "folder_content"),
        visibleTexts = listOf("Freezer", "Add"))
    private val selection = ScreenContext(launcher, visibleTexts = listOf("Select App (1/46)", name),
        selectedTexts = setOf(name), viewIds = setOf("title", "dialog_container", "recycler_view",
            "icon", "btn_negative", "btn_positive"))

    @Test fun xosRequiresFreezerOriginAndSelectedSelf() {
        val flow = XosFreezerFlow()
        fun check(screen: ScreenContext, now: Long) = TamperDetectionEngine.sessionIntervention(
            screen, true, false, true, name, "com.zenith.focus", flow.observe(screen, now)
        ) != null
        assertFalse(check(selection, 1))
        assertFalse(check(folder, 2))
        assertFalse(check(selection.copy(selectedTexts = emptySet()), 1200))
        assertFalse(check(selection.copy(selectedTexts = setOf("Camera")), 6000))
        assertTrue(check(selection, 9500))
        assertFalse(check(selection, 130000))
    }

    @Test fun unrelatedPickerDoesNotInheritFreezerOrigin() {
        for (interrupt in listOf(ScreenContext(launcher, viewIds = setOf("workspace")),
            ScreenContext("com.android.settings"), ScreenContext(launcher, viewIds = setOf("folder_content")))) {
            val flow = XosFreezerFlow()
            flow.observe(folder, 1)
            flow.observe(interrupt, 2)
            assertFalse(flow.observe(selection, 500))
        }
        val flow = XosFreezerFlow()
        flow.observe(folder, 1)
        assertFalse(flow.observe(selection, 5000))
    }
    @Test fun pickerOverFolderNeedsPriorOriginAndSelection() {
        val flow = XosFreezerFlow()
        val modal = selection.copy(viewIds = selection.viewIds + folder.viewIds,
            visibleTexts = selection.visibleTexts + folder.visibleTexts)
        assertFalse(flow.observe(modal, 1))
        assertFalse(protects(modal))
        flow.observe(folder, 2)
        assertTrue(flow.observe(modal, 30))
        assertTrue(TamperDetectionEngine.sessionIntervention(modal, true, false, true, name,
            "com.zenith.focus", true)?.isFreezerTamper == true)
        assertNull(TamperDetectionEngine.sessionIntervention(modal.copy(selectedTexts = setOf("Camera")),
            true, false, true, name, "com.zenith.focus", true))
    }

    @Test fun batteryChoicesAndLauncherBackgroundStayUsable() {
        val cases = listOf(
            ScreenContext("com.android.settings", "AppBatteryUsageActivity",
                visibleTexts = listOf(name, "App battery usage", "Restricted", "Optimized", "Unrestricted")),
            ScreenContext("com.miui.powerkeeper", visibleTexts = listOf(name, "Restrict background activity", "No restrictions")),
            picker.copy(viewIds = setOf("workspace"), visibleTexts = listOf(name, "Camera", "Add to freezer"))
        )
        cases.forEach { assertNull(TamperDetectionEngine.sessionIntervention(
            it, true, true, true, name, "com.zenith.focus")) }
    }
}

package com.zenith.focus.accessibility.detector

import com.zenith.focus.accessibility.analyzer.ScreenContext
import java.util.Locale

data class TamperDetectionResult(
    val isTamperAttempt: Boolean,
    val reason: String = "",
    val targetPackage: String = "",
    val isFreezerTamper: Boolean = false
)

object TamperDetectionEngine {

    private val EXPLICIT_LAUNCHER_ACTION_TEXTS = setOf(
        "freeze",
        "to freezer",
        "send to freezer",
        "add to freezer",
        "freeze apps",
        "quick freeze",
        "hibernate",
        "deep sleep",
        "put to sleep",
        "uninstall",
        "remove",
        "delete",
        "force stop",
        "clear data",
        "clear storage",
        "disable"
    )

    private val WIDGET_OR_DESKTOP_ID_MARKERS = setOf(
        "widget",
        "googleapp",
        "quicksearch",
        "search_box",
        "workspace",
        "hotseat",
        "apps_list",
        "all_apps",
        "folder_icon",
        "page_indicator"
    )

    private val EXPLICIT_POPUP_VIEW_IDS = setOf(
        "popup_menu",
        "popup_container",
        "deep_shortcuts_container",
        "system_shortcut",
        "shortcut_popup",
        "shortcuts_container",
        "action_freeze"
    )

    private val BASE_TAMPER_PACKAGES = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.android.settings",
        "com.google.android.settings",
        "com.android.vending",
        "android"
    )

    val DEDICATED_FREEZER_PACKAGES = setOf(
        // Transsion (Infinix, Tecno, itel) standalone freezer components
        "com.transsion.neofreezer",
        "com.transsion.freezer",
        "com.infinix.freezer",
        "com.tecno.freezer",
        "com.transsion.magicholder",
        "com.transsion.appfreeze",
        // Oppo / OnePlus / Realme dedicated app freezer
        "com.oplus.appfreezer",
        // Third-party dedicated app freezers & isolation utilities
        "com.catchingnow.icebox",
        "com.aistra.hail",
        "com.real.clearprocesses",
        "com.sunnychung.applicationfreezer",
        "catch_.me_.if_.you_.can_",
        "com.iamnotnd.freeze",
        "moe.shizuku.privileged.api",
        "com.rosan.dhizuku",
        "com.draco.island"
    )

    val THIRD_PARTY_FREEZERS_CLONERS_AND_SANDBOXES = setOf(
        "com.catchingnow.icebox",
        "com.aistra.hail",
        "com.oasisfeng.greenify",
        "me.piebridge.brevent",
        "com.tafayor.hibernator",
        "com.hy.freezer",
        "exa.free.f",
        "com.oasisfeng.island",
        "net.typeblog.shelter",
        "com.lbe.parallel.intl",
        "com.excelliance.dualaid",
        "com.ludashi.dualspace",
        "com.clone.android.dual.space",
        "com.vmos.pro",
        "com.pspace.vandroid",
        "com.applisto.appcloner"
    )

    private val SYSTEM_ACTIONS = setOf(
        "force stop", "uninstall", "disable", "clear data", "clear storage", "deactivate", "revoke"
    )

    val OEM_DEVICE_CARE_AND_POWER_PACKAGES = setOf(
        // Transsion PhoneMaster (contains Cleaner, Antivirus, Toolbox, and Freezer tab)
        "com.transsion.phonemaster",
        // Samsung Device Care
        "com.samsung.android.lool",
        "com.samsung.android.sm",
        "com.samsung.android.sm_cn",
        // Xiaomi / POCO / Redmi Security Center & Powerkeeper
        "com.miui.powerkeeper",
        "com.miui.securitycenter",
        "com.miui.cleanmaster",
        // Oppo / OnePlus / Realme SafeCenter & Battery
        "com.oplus.battery",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.coloros.oppoguardelf",
        "com.coloros.battery",
        "com.oplus.deepthinker",
        // Vivo / iQOO Security & Permission Manager
        "com.iqoo.secure",
        "com.vivo.permissionmanager",
        "com.vivo.abe",
        "com.vivo.hybrid",
        // Huawei / Honor System Manager
        "com.huawei.systemmanager",
        "com.hihonor.systemmanager"
    )

    fun isLauncherPackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val lower = pkg.lowercase(Locale.US)
        return lower.contains("launcher") ||
                lower == "com.miui.home" ||
                lower == "com.mi.android.globallauncher" ||
                lower == "com.coloros.home" ||
                lower == "com.oppo.launcher" ||
                lower == "com.oneplus.launcher" ||
                lower == "net.oneplus.launcher" ||
                lower == "com.vivo.home" ||
                lower == "com.vivo.upslide" ||
                lower == "com.transsion.desktop" ||
                lower == "org.lineageos.trebuchet" ||
                lower.contains("quickstep") ||
                lower.contains("trebuchet")
    }

    private val target = Regex(
        """(?<![\p{L}\p{N}_.])(?:reel\s*narcotics|zenith\s+focus|com\.zenith\.focus)(?![\p{L}\p{N}_.])""",
        RegexOption.IGNORE_CASE
    )
    private val freezeActions = setOf(
        "freeze", "freeze app", "freeze apps", "freeze now", "to freezer", "send to freezer",
        "add to freezer", "quick freeze", "app quick freeze", "deep sleep", "put to sleep",
        "hibernate", "फ्रीज", "फ्रीज़", "फ्रीज करें", "फ्रीज़ करें", "फ्रीजर में जोड़ें", "फ्रीज़र में जोड़ें"
    )

    fun isDedicatedFreezerPackage(pkg: String): Boolean {
        val lower = pkg.lowercase(Locale.US)
        return lower in DEDICATED_FREEZER_PACKAGES
    }

    fun isFreezerPackage(pkg: String): Boolean {
        val lower = pkg.lowercase(Locale.US)
        return isDedicatedFreezerPackage(lower) ||
                lower in OEM_DEVICE_CARE_AND_POWER_PACKAGES ||
                lower.contains("powerkeeper") ||
                lower.contains("phonemaster")
    }

    fun isFreezeActionText(text: String): Boolean = text.trim().lowercase(Locale.US) in freezeActions

    fun mentionsTargetApp(text: String): Boolean = target.containsMatchIn(text)

    private fun containsWholePhrase(text: String, phrase: String): Boolean {
        if (text.isBlank()) return false
        val idx = text.indexOf(phrase)
        if (idx < 0) return false
        var searchFrom = idx
        while (searchFrom >= 0) {
            val endIdx = searchFrom + phrase.length
            val leftOk = searchFrom == 0 || !text[searchFrom - 1].isLetterOrDigit()
            val rightOk = endIdx == text.length || !text[endIdx].isLetterOrDigit()
            if (leftOk && rightOk) return true
            searchFrom = text.indexOf(phrase, searchFrom + 1)
        }
        return false
    }

    private fun isLauncherPopupMenu(context: ScreenContext): Boolean {
        val hasPopupClass = context.classNames.plus(context.className).any { cls ->
            val l = cls.lowercase(Locale.US)
            if (l.contains("workspace") || l.contains("bubbletextview") ||
                l.contains("widget") || l.contains("celllayout") || l.contains("foldericon")
            ) {
                false
            } else {
                l.contains("shortcutview") ||
                    l.contains("shortcutmenu") ||
                    l.contains("popupcontainer") ||
                    l.contains("popupmenu") ||
                    l.contains("deepshortcut") ||
                    l.contains("popup") ||
                    l.contains("shortcut") ||
                    l.contains("menu") ||
                    l.contains("bubble")
            }
        }

        val hasPopupViewId = context.viewIds.any { id ->
            val l = id.lowercase(Locale.US)
            if (WIDGET_OR_DESKTOP_ID_MARKERS.any { l.contains(it) }) {
                false
            } else {
                EXPLICIT_POPUP_VIEW_IDS.any { l.contains(it) } ||
                    l == "popup" || l == "shortcut" || l == "menu" ||
                    l.endsWith("_popup") || l.endsWith("_menu") || l.startsWith("popup_")
            }
        }

        return hasPopupClass || hasPopupViewId
    }

    private fun hasExplicitLauncherTamperAction(context: ScreenContext): Boolean {
        val allTexts = context.visibleTexts.map { it.lowercase(Locale.US).trim() }
        val allDescs = context.contentDescriptions.map { it.lowercase(Locale.US).trim() }
        val combined = allTexts + allDescs
        return combined.any { t ->
            EXPLICIT_LAUNCHER_ACTION_TEXTS.any { act -> containsWholePhrase(t, act) } ||
                (t.contains("फ्रीज") && !t.contains("फ्रीजर"))
        }
    }

    fun isLauncherTamperContext(context: ScreenContext): Boolean =
        isLauncherPackage(context.packageName) &&
            ((isLauncherPopupMenu(context) && hasExplicitLauncherTamperAction(context)) ||
                isFreezerScreenContext(context))

    // A launcher can expose the entire workspace behind a popup. FolderIcon, SelectApps,
    // and a label on the desktop alone are not evidence of a freeze operation.
    fun isFreezerScreenContext(context: ScreenContext): Boolean {
        val pkg = context.packageName.lowercase(Locale.US)
        val launcher = isLauncherPackage(pkg)
        val manager = isFreezerPackage(pkg) || pkg == "com.android.settings"
        val freezerView = context.hasAnyViewId("freezer_app_list", "add_to_freezer", "freezer_switch")
        val freezerActivity = context.hasClassName("FreezerActivity") || context.hasClassName("AppFreezeActivity")
        if (!launcher && !manager && !(freezerActivity && freezerView)) return false

        val labels = (context.visibleTexts + context.contentDescriptions)
            .map { it.trim().lowercase(Locale.US) }.toSet()
        if (labels.any { it in setOf("unfreeze", "unfreeze app", "never sleeping apps", "never auto sleeping apps") }) {
            return false
        }
        if (freezerActivity || freezerView || isDedicatedFreezerPackage(pkg)) return true

        val action = labels.any(::isFreezeActionText)
        val header = labels.any { it in setOf("freezer", "app freezer", "फ्रीजर", "फ्रीज़र") }
        if (launcher) {
            if (isLauncherPopupMenu(context) && (action || context.hasViewId("action_freeze"))) return true
            if ("add to freezer" in labels || "freeze apps" in labels) return true
            if (!header) return false
            val folder = (context.classNames + context.className).any {
                it.contains("folder", true) && !it.contains("icon", true)
            } || context.hasAnyViewId("folder_content", "folder_paged_view", "folder_grid")
            val add = labels.any { it in setOf("+", "add", "add apps", "जोड़ें") }
            return (folder && add) || context.hasClassName("SelectApps") ||
                context.hasClassName("AddApps") || context.hasViewId("select_apps") ||
                "select apps" in labels || "choose apps" in labels
        }

        val sleepList = labels.any { it == "deep sleeping apps" || it == "sleeping apps" }
        val batteryRestriction = labels.any { it == "restrict background activity" || it == "restrict background" } ||
            ("restricted" in labels && ("app battery usage" in labels || context.hasClassName("Battery")))
        return action || sleepList || batteryRestriction || (header && "add apps" in labels)
    }

    fun isThirdPartyFreezerOrCloner(pkg: String): Boolean {
        val lower = pkg.lowercase(Locale.US)
        return lower in THIRD_PARTY_FREEZERS_CLONERS_AND_SANDBOXES ||
                lower.contains("parallel.space") || lower.contains("parallelspace") ||
                lower.contains("dualspace") || lower.contains("dual.space") ||
                lower.contains("appcloner") || lower.contains("greenify") ||
                lower.contains("brevent") || lower.contains("hibernator") ||
                lower.contains("vmos")
    }

    fun isUnknownFreezerOrCloner(context: ScreenContext): Boolean {
        val pkg = context.packageName.lowercase(Locale.US)
        if (pkg.startsWith("com.android.") || pkg.startsWith("com.google.android.") || pkg == "android") {
            return false
        }
        if (isLauncherPackage(pkg) ||
            BrowserUrlDetector.isBrowserPackage(pkg) ||
            pkg.contains("whatsapp") || pkg.contains("telegram") ||
            pkg.contains("instagram") || pkg.contains("youtube") ||
            pkg.contains("facebook") || pkg.contains("snapchat") ||
            pkg.contains("reddit") || pkg.contains("vending")
        ) {
            return false
        }
        val allTexts = context.visibleTexts.map { it.lowercase(Locale.US) }
        val allDescs = context.contentDescriptions.map { it.lowercase(Locale.US) }
        val titles = allTexts + allDescs
        return titles.any { text ->
            text.length <= 60 && (
                text.contains("app freezer") ||
                text.contains("app cloner") ||
                text.contains("parallel space") ||
                text.contains("dual space") ||
                text.contains("hibernator")
            )
        }
    }

    fun isDateTimeTamper(context: ScreenContext, isNuclearActive: Boolean): Boolean {
        if (!isNuclearActive) return false
        val pkg = context.packageName.lowercase(Locale.US)
        if (!pkg.contains("settings")) return false

        val isDateTimeActivity = context.className.contains("DateTime", ignoreCase = true) ||
                context.className.contains("ZonePicker", ignoreCase = true) ||
                context.className.contains("DatePicker", ignoreCase = true) ||
                context.className.contains("TimePicker", ignoreCase = true)

        val allTexts = context.visibleTexts.map { it.lowercase(Locale.US) }

        val hasExplicitDateTimeControl = allTexts.any { text ->
            text.contains("set time automatically") ||
            text.contains("use network-provided time") ||
            text.contains("automatic date & time") ||
            containsWholePhrase(text, "set date") ||
            containsWholePhrase(text, "set time") ||
            text.contains("automatic time zone")
        }

        val isDateTimeScreen = allTexts.any { text ->
            val trimmed = text.trim()
            trimmed == "date & time" || trimmed == "date and time" || trimmed == "तारीख और समय"
        } && (hasExplicitDateTimeControl || allTexts.any { it.contains("time zone") || it.contains("24-hour") })

        return isDateTimeActivity || hasExplicitDateTimeControl || isDateTimeScreen
    }

    private fun isPotentialTamperPackage(pkg: String): Boolean {
        return pkg in BASE_TAMPER_PACKAGES ||
                isFreezerPackage(pkg) ||
                isLauncherPackage(pkg) ||
                isThirdPartyFreezerOrCloner(pkg) ||
                pkg.contains("packageinstaller") ||
                pkg.contains("securitycenter") ||
                pkg.contains("safecenter") ||
                pkg.contains("permission") ||
                pkg.contains("phonemaster") ||
                pkg.contains("iqoo.secure") ||
                pkg.contains("cleanmaster") ||
                pkg.contains("freezer") ||
                pkg.contains("powerkeeper") ||
                pkg.contains("icebox") ||
                pkg.contains("appfreezer") ||
                pkg.contains("settings") ||
                pkg.contains("accessibility") ||
                pkg == "com.android.vending" ||
                pkg == "android"
    }

    /** Decisions for the foreground window only. Detection by itself is not permission to act. */
    fun sessionIntervention(
        context: ScreenContext,
        focusActive: Boolean,
        nuclearActive: Boolean,
        protectFromFreezer: Boolean,
        appLabel: String,
        appPackage: String,
        fromXosFreezer: Boolean = false
    ): TamperDetectionResult? {
        if (!focusActive && !nuclearActive) return null
        val pkg = context.packageName.lowercase(Locale.US)
        val labels = context.visibleTexts + context.contentDescriptions
        fun isSelf(raw: String): Boolean {
            val label = raw.substringBefore(',').trim()
            return label.equals(appLabel, true) || label.equals(appPackage, true)
        }

        // Android battery controls and recovery screens must remain available,
        // including when Restricted is one of several choices on screen.
        if (pkg == "com.android.settings" || pkg == "com.google.android.settings") return null
        if (isFreezerPackage(pkg) && labels.any {
                it.trim().lowercase(Locale.US) in setOf("unrestricted", "no restrictions", "optimized",
                    "battery optimization", "allow background activity", "don't optimize", "not optimized")
            }) return null

        if (XosFreezerFlow.isAppPicker(context)) {
            if (!fromXosFreezer) return null
            val selected = context.selectedTexts + context.selectedDescriptions
            if (!protectFromFreezer || selected.none(::isSelf)) return null
            return TamperDetectionResult(true, "This app selected in XOS Freezer", pkg, isFreezerTamper = true)
        }
        if (isFreezerScreenContext(context)) {
            if (!protectFromFreezer || labels.none(::isSelf)) return null
            val selected = context.selectedTexts + context.selectedDescriptions
            // Do not treat a background desktop icon or an app in a generic list as the target.
            if (isLauncherPackage(pkg) && context.viewIds.any { it == "workspace" || it == "hotseat" } &&
                selected.none(::isSelf)) return null
            if (selected.isNotEmpty() && selected.none(::isSelf)) return null
            return TamperDetectionResult(true, "Freeze menu for this app", pkg, isFreezerTamper = true)
        }

        // Never use a background icon, an app name in a chat, or a general management
        // page as a reason to close the foreground app. Keep recovery settings reachable.
        if (isLauncherPackage(pkg) || isFreezerPackage(pkg) || pkg == "android" ||
            pkg.contains("settings") || pkg.contains("permission") || pkg.contains("packageinstaller") ||
            pkg.contains("accessibility") || pkg == "com.android.vending") return null
        return evaluate(context, nuclearActive).takeIf { it.isTamperAttempt && !it.isFreezerTamper }
    }

    fun evaluate(context: ScreenContext): TamperDetectionResult {
        return evaluate(context, isNuclearActive = false)
    }

    fun evaluate(context: ScreenContext, isNuclearActive: Boolean): TamperDetectionResult {
        val pkg = context.packageName.lowercase(Locale.US)

        // 1. Third-party freezers, cloners & virtual sandboxes (Block immediately on launch during Nuclear Mode)
        if (isNuclearActive) {
            if (isThirdPartyFreezerOrCloner(pkg)) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "3rd-Party Freezer/Cloner ($pkg) blocked during Nuclear Mode",
                    targetPackage = pkg,
                    isFreezerTamper = true
                )
            }
            if (isUnknownFreezerOrCloner(context)) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Unknown Freezer/Cloner heuristic matched in $pkg during Nuclear Mode",
                    targetPackage = pkg,
                    isFreezerTamper = true
                )
            }
            if (isDateTimeTamper(context, isNuclearActive)) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Date & Time modification blocked during Nuclear Mode",
                    targetPackage = pkg
                )
            }
        }

        val mentionsTargetApp = context.visibleTexts.any(::mentionsTargetApp) ||
            context.contentDescriptions.any(::mentionsTargetApp)
        if (!mentionsTargetApp) return TamperDetectionResult(false)
        if (isFreezerScreenContext(context)) {
            return TamperDetectionResult(true, "Freezer targets Reel Narcotics", pkg, isFreezerTamper = true)
        }
        if (!isPotentialTamperPackage(pkg)) return TamperDetectionResult(false)

        val allTexts = context.visibleTexts.map { it.lowercase(Locale.US) }
        val allTokens = context.allNormalizedTokens
        if (!isLauncherPackage(pkg) || isLauncherTamperContext(context)) {
            val action = SYSTEM_ACTIONS.firstOrNull { word ->
                allTexts.any { containsWholePhrase(it, word) } ||
                    context.contentDescriptions.any { containsWholePhrase(it.lowercase(Locale.US), word) }
            }
            if (action != null) return TamperDetectionResult(true, "System action: $action", pkg)
        }

        // Case 1: Package installer attempting to delete/uninstall Reel Narcotics / Zenith
        if (pkg.contains("packageinstaller")) {
            val isUninstallPrompt = allTexts.any { it.contains("uninstall") || it.contains("delete") || it.contains("remove") } ||
                    allTokens.any { it in setOf("uninstall", "delete", "remove") }
            if (mentionsTargetApp && isUninstallPrompt) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Package uninstallation attempt intercepted",
                    targetPackage = pkg
                )
            }
        }

        // Case 2: Settings, Security Center, or System Framework ("android")
        val isSystemOrSettings = pkg == "android" ||
                pkg.contains("settings") ||
                pkg.contains("securitycenter") ||
                pkg.contains("safecenter") ||
                pkg.contains("permission") ||
                pkg.contains("phonemaster") ||
                pkg.contains("iqoo.secure") ||
                pkg.contains("accessibility")

        if (isSystemOrSettings && mentionsTargetApp) {
            // Explicit stop / turn off prompt (dialog or text)
            val hasExplicitStopPrompt = allTexts.any { text ->
                text.contains("stop reel narcotics") ||
                text.contains("turn off reel narcotics") ||
                text.contains("stop zenith") ||
                text.contains("turn off zenith") ||
                text.contains("stop service") ||
                text.contains("turn off service")
            }
            if (hasExplicitStopPrompt) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Accessibility service stop or turn off prompt intercepted",
                    targetPackage = pkg
                )
            }

            // Check for deactivation / destructive text actions
            val hasStopOrTurnOffAction = allTexts.any { text ->
                text.contains("stop app") ||
                text.contains("force stop") ||
                text.contains("deactivate") ||
                text.contains("disable") ||
                text.contains("turn off") ||
                text.contains("clear data") ||
                text.contains("clear storage") ||
                text.contains("remove device admin") ||
                text.trim() == "stop"
            } || allTokens.any { token ->
                token in setOf("deactivate", "forcestop", "disable")
            }

            // System confirmation dialog: Cancel alongside Stop / Turn off / OK / Disable / Determine
            val hasCancelButton = allTexts.any { it.trim() == "cancel" || it.contains("cancel") }
            val hasStopButton = allTexts.any {
                it.trim() == "stop" ||
                it.trim() == "turn off" ||
                it.trim() == "ok" ||
                it.trim() == "disable" ||
                it.trim() == "determine"
            }

            if (hasCancelButton && (hasStopButton || hasStopOrTurnOffAction)) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Accessibility service or app stop confirmation dialog intercepted",
                    targetPackage = pkg
                )
            }

            // Accessibility service detail screen: "Use Reel Narcotics Shield", "Use service", switch widgets, capabilities
            val isAccessibilityServiceScreen = allTexts.any { text ->
                text.contains("use reel narcotics") ||
                text.contains("use zenith") ||
                text.contains("use service") ||
                text.contains("accessibility shortcut") ||
                text.contains("shield shortcut") ||
                text.contains("observe your actions") ||
                text.contains("retrieve window content") ||
                text.contains("view and control screen") ||
                text.contains("interact with your apps") ||
                text.contains("full control of your device")
            } || context.className.contains("ToggleAccessibility", ignoreCase = true) ||
                 context.className.contains("AccessibilityDetails", ignoreCase = true) ||
                 context.className.contains("ToggleFeature", ignoreCase = true) ||
                 context.className.contains("AccessibilityServiceWarning", ignoreCase = true) ||
                 context.viewIds.any { id ->
                     id.contains("main_switch_bar", ignoreCase = true) ||
                     id.contains("switch_widget", ignoreCase = true) ||
                     id.contains("switch_bar", ignoreCase = true) ||
                     id.contains("switch_root", ignoreCase = true)
                 }

            if (isAccessibilityServiceScreen) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Accessibility service toggle/detail screen tamper intercepted",
                    targetPackage = pkg
                )
            }

            // Device Admin screen deactivation
            val isDeviceAdminScreen = context.className.contains("DeviceAdmin", ignoreCase = true) ||
                    allTexts.any { it.contains("device admin") || it.contains("device administrator") }
            val isDeactivationAttempt = allTexts.any {
                it.contains("deactivate") ||
                it.contains("remove device admin") ||
                it.contains("turn off")
            } || allTokens.any { it in setOf("deactivate", "remove", "disable") }

            if (isDeviceAdminScreen && (isDeactivationAttempt || hasStopOrTurnOffAction)) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "Device Administrator tamper/deactivation attempt intercepted",
                    targetPackage = pkg
                )
            }

            // App Info screen: Force Stop, Clear Data, Uninstall
            val isAppInfoScreen = context.className.contains("InstalledAppDetails", ignoreCase = true) ||
                    context.className.contains("AppInfo", ignoreCase = true) ||
                    context.className.contains("ApplicationsDetailsActivity", ignoreCase = true) ||
                    context.className.contains("AppControl", ignoreCase = true) ||
                    context.className.contains("ManageApp", ignoreCase = true) ||
                    allTexts.any { it.contains("force stop") || it.contains("storage & cache") || it.contains("app info") }

            if (isAppInfoScreen && (hasStopOrTurnOffAction || allTexts.any { it.contains("force stop") || it.contains("clear data") || it.contains("uninstall") })) {
                return TamperDetectionResult(
                    isTamperAttempt = true,
                    reason = "App Info settings tamper/deactivation attempt intercepted",
                    targetPackage = pkg
                )
            }
        }

        // Case 3: Google Play Store uninstall button for Reel Narcotics / Zenith Focus
        if (pkg == "com.android.vending") {
            if (mentionsTargetApp) {
                val hasUninstall = allTexts.any { it.trim().equals("uninstall", ignoreCase = true) } ||
                        allTokens.contains("uninstall")
                if (hasUninstall) {
                    return TamperDetectionResult(
                        isTamperAttempt = true,
                        reason = "Play Store uninstallation attempt intercepted",
                        targetPackage = pkg
                    )
                }
            }
        }

        return TamperDetectionResult(false)
    }
}

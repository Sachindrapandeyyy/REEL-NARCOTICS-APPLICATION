package com.zenith.focus.accessibility.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.zenith.focus.ZenithApplication
import com.zenith.focus.accessibility.analyzer.HierarchyTraverser
import com.zenith.focus.accessibility.analyzer.ScreenContext
import com.zenith.focus.accessibility.detector.DetectionEngine
import com.zenith.focus.accessibility.detector.TamperDetectionEngine
import com.zenith.focus.accessibility.detector.XosFreezerFlow
import com.zenith.focus.accessibility.overlay.OverlayWindowManager
import com.zenith.focus.data.nuclear.NuclearModeRepositoryImpl
import com.zenith.focus.data.repository.AppLockRepositoryImpl
import com.zenith.focus.data.repository.LockRepositoryImpl
import com.zenith.focus.data.repository.SettingsRepositoryImpl
import com.zenith.focus.domain.model.AppLockMode
import com.zenith.focus.domain.model.LockedAppRule
import com.zenith.focus.domain.model.BlockEvent
import com.zenith.focus.domain.model.ContentCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class ZenithAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val processMutex = Mutex()
    private lateinit var detectionEngine: DetectionEngine
    private lateinit var overlayWindowManager: OverlayWindowManager
    private lateinit var buttonShield: com.zenith.focus.accessibility.overlay.ShortFormButtonShield
    private lateinit var timeBoxProgressShield: com.zenith.focus.feature.psychology.TimeBoxProgressShield

    @Volatile private var lastEventTime = 0L
    @Volatile private var lastPackageName = ""
    private var lastAppBlockAt = 0L
    @Volatile private var lastEjectTime = 0L
    @Volatile private var lastBlockedPkg = ""
    @Volatile private var consecutiveBlockCount = 0
    @Volatile private var lastBlockTimestamp = 0L
    @Volatile private var rulesLoaded = false
    private val xosFreezer = XosFreezerFlow()
    private val appLabel by lazy { applicationInfo.loadLabel(packageManager).toString() }

    private val lastHapticTime = AtomicLong(0L)
    private val lastToastTime = AtomicLong(0L)
    private val lastTamperActionTime = AtomicLong(0L)
    private val lastGlobalEjectTime = AtomicLong(0L)

    private val screenOffReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                xosFreezer.reset()
                if (::buttonShield.isInitialized) {
                    buttonShield.removeShield()
                }
                if (::timeBoxProgressShield.isInitialized) {
                    timeBoxProgressShield.remove()
                }
                if (::overlayWindowManager.isInitialized) {
                    overlayWindowManager.dismissOverlay()
                }
            }
        }
    }

    companion object {
        @Volatile
        var isServiceRunning: Boolean = false
            private set

        private const val FAST_DEBOUNCE_MS = 60L
        private const val EJECT_COOLDOWN_MS = 750L
        private const val EJECT_GLOBAL_COOLDOWN_MS = 450L
        private const val HAPTIC_COOLDOWN_MS = 1500L
        private const val TOAST_COOLDOWN_MS = 1800L
        private const val TAMPER_ACTION_COOLDOWN_MS = 500L

        // Core system communication, essential utility, and educational packages that must never be blocked or intercepted
        val ESSENTIAL_WHITELISTED_PACKAGES = setOf(
            "com.google.android.googlequicksearchbox", // Google App / Search
            "com.android.phone",
            "com.google.android.dialer",
            "com.google.android.incallui",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
            "com.google.android.gm", // Gmail
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "com.google.android.calculator",
            // Educational and learning platforms
            "xyz.penpencil.physicswala",
            "com.physicswallah",
            "com.unacademyapp",
            "org.khanacademy.android",
            "org.coursera.android",
            "com.udemy.android",
            "com.byjus.thelearningapp",
            "com.vedantu.student",
            "com.doubtnut",
            "com.allen.allenapp",
            "com.testbook.tbapp",
            "com.sec.android.app.popupcalculator",
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.google.android.apps.maps",
            // Xiaomi / POCO
            "com.android.contacts",
            "com.miui.calculator",
            // Vivo / iQOO
            "com.vivo.calculator",
            "com.android.BBKClock",
            // Oppo / Realme / OnePlus
            "com.coloros.calculator",
            "com.coloros.alarmclock",
            "com.oneplus.calculator",
            "com.oneplus.deskclock",
            // Transsion / Infinix / Tecno
            "com.transsion.calculator",
            "com.transsion.deskclock",
            "com.sh.smart.caller"
        )

        fun isEssentialUtility(pkg: String): Boolean {
            if (pkg.isBlank()) return false
            if (ESSENTIAL_WHITELISTED_PACKAGES.contains(pkg)) return true
            return pkg.contains("dialer") || pkg.contains("incallui") || pkg.contains("telecom") ||
                   pkg.contains("calculator") || pkg.contains("deskclock") || pkg.contains("clockpackage") ||
                   pkg.contains("bbkclock") || pkg.contains("camera") || pkg.contains("gallery") ||
                   pkg.contains("alarmclock") || pkg.contains("emergency") ||
                   pkg.contains("penpencil") || pkg.contains("physicswalla") || pkg.contains("unacademy") ||
                   pkg.contains("khanacademy") || pkg.contains("coursera") || pkg.contains("udemy") ||
                   pkg.contains("byjus") || pkg.contains("vedantu") || pkg.contains("doubtnut") ||
                   pkg.startsWith("com.allen.") || pkg.contains("allenapp") || pkg.contains("testbook")
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        detectionEngine = DetectionEngine(applicationContext)
        buttonShield = com.zenith.focus.accessibility.overlay.ShortFormButtonShield(this)
        timeBoxProgressShield = com.zenith.focus.feature.psychology.TimeBoxProgressShield(this)
        overlayWindowManager = OverlayWindowManager(this) {
            ejectToHomeScreen()
        }
        val filter = android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOffReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenOffReceiver, filter)
            }
        } catch (e: Exception) {
            android.util.Log.w("ZenithAccessibility", "Could not register screenOffReceiver: ${e.message}")
        }
        ServiceStateBroadcaster.updateConnected(true)
        serviceScope.launch {
            val app = runCatching { ZenithApplication.instance }.getOrNull() ?: return@launch
            (app.container.nuclearModeRepository as? NuclearModeRepositoryImpl)?.ensureInitialized()
            (app.container.lockRepository as? LockRepositoryImpl)?.ensureInitialized()
            (app.container.settingsRepository as? SettingsRepositoryImpl)?.ensureInitialized()
            (app.container.appLockRepository as? AppLockRepositoryImpl)?.ensureInitialized()
            rulesLoaded = true
            val isNuclearActive = app.container.nuclearModeRepository.checkAndUpdateExpiration()
            app.container.lockRepository.refreshLockState()
            if (isNuclearActive && app.container.settingsRepository.protectionConfig.value.enableAutoGrayscale) {
                com.zenith.focus.feature.sensory.GrayscaleController.applyGrayscaleIfEnabled(applicationContext, true)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        var eventSrc: android.view.accessibility.AccessibilityNodeInfo? = null
        var activeWindowRoot: android.view.accessibility.AccessibilityNodeInfo? = null
        try {
            if (event == null) return
            if (!::detectionEngine.isInitialized) {
                detectionEngine = DetectionEngine(applicationContext)
            }

            val pkg = event.packageName?.toString() ?: return
            val lowerPkg = pkg.lowercase(Locale.US)
            if (lowerPkg != "com.transsion.xoslauncher" && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                xosFreezer.reset()
            }
            if (lowerPkg.isBlank() || lowerPkg == packageName.lowercase(Locale.US)) {
                if (::buttonShield.isInitialized) {
                    buttonShield.removeShield()
                }
                if (::timeBoxProgressShield.isInitialized) {
                    timeBoxProgressShield.remove()
                }
                return
            }
            if (lowerPkg.contains("systemui")) {
                val cls = event.className?.toString()?.lowercase(Locale.US) ?: ""
                val isShadeOrRecents = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                    !cls.contains("volume") && !cls.contains("toast")
                if (isShadeOrRecents && ::buttonShield.isInitialized) {
                    buttonShield.removeShield()
                }
                return
            }

            val elapsed = SystemClock.elapsedRealtime()

            val app = runCatching { ZenithApplication.instance }.getOrNull()
            val nowTime = System.currentTimeMillis()
            val isNuclear = app?.container?.nuclearModeRepository?.session?.value?.isCurrentlyActive(nowTime, elapsed) == true
            val isLockActive = app?.container?.lockRepository?.lockState?.value?.isCurrentlyActive(nowTime) == true

            if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && app != null) {
                val protectionConfig = app.container.settingsRepository.protectionConfig.value
                val mindfulMgr = app.container.mindfulPauseManager
                val isAppLocked = app.container.appLockRepository.appLockConfig.value.isPackageLocked(lowerPkg, isNuclear, isLockActive)
                if (!isAppLocked && protectionConfig.enableDoomscrollGuard && mindfulMgr.isMonitoredPackage(lowerPkg)) {
                    if (app.container.doomscrollDetector.onScroll(lowerPkg)) {
                        triggerHapticAlert()
                        if (::buttonShield.isInitialized) {
                            buttonShield.removeShield()
                        }
                        if (::timeBoxProgressShield.isInitialized) {
                            timeBoxProgressShield.remove()
                        }
                        val doomIntent = Intent(this, com.zenith.focus.feature.psychology.DoomscrollWarningActivity::class.java).apply {
                            putExtra(com.zenith.focus.feature.psychology.DoomscrollWarningActivity.EXTRA_TARGET_PACKAGE, lowerPkg)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        runCatching { startActivity(doomIntent) }
                        return
                    }
                }
            }

            if (app != null) {
                val timeBoxMgr = app.container.intentTimeBoxManager
                val activeSession = timeBoxMgr.getActiveSession(lowerPkg)
                if (activeSession != null) {
                    if (::timeBoxProgressShield.isInitialized) {
                        timeBoxProgressShield.show(activeSession.progressFraction(elapsed))
                    }
                } else {
                    if (::timeBoxProgressShield.isInitialized) {
                        timeBoxProgressShield.remove()
                    }
                    val expiredSession = timeBoxMgr.consumeRecentlyExpiredSession(lowerPkg)
                    if (expiredSession != null) {
                        ejectToHomeScreen()
                        triggerHapticAlert()
                        showThrottledToast("⏳ Time's up! Your ${expiredSession.purpose} session ended.", Toast.LENGTH_SHORT)
                        serviceScope.launch {
                            app.container.statisticsRepository.recordBlockEvent(
                                BlockEvent(
                                    timestamp = System.currentTimeMillis(),
                                    packageName = lowerPkg,
                                    category = ContentCategory.IMPULSE_DEFEATED,
                                    confidence = 1.0f,
                                    ruleId = "time_box_expired"
                                )
                            )
                        }
                        return
                    }
                }
            }

            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val isTargetSocialApp = lowerPkg.contains("youtube") || lowerPkg.contains("instagram") ||
                        lowerPkg.contains("facebook") || lowerPkg.contains("snapchat")
                if (!isTargetSocialApp && ::buttonShield.isInitialized) {
                    buttonShield.removeShield()
                }
            }

            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && app != null) {
                val mindfulMgr = app.container.mindfulPauseManager
                val timeBoxMgr = app.container.intentTimeBoxManager
                val protectionConfig = app.container.settingsRepository.protectionConfig.value

                mindfulMgr.onForegroundPackageChanged(lowerPkg)

                val isLockedByAppLock = app.container.appLockRepository.appLockConfig.value.isPackageLocked(lowerPkg, isNuclear, isLockActive)
                val isLauncher = TamperDetectionEngine.isLauncherPackage(lowerPkg)
                val isEssential = isEssentialUtility(lowerPkg)
                val isOurApp = lowerPkg == packageName.lowercase(Locale.US)

                if (!isNuclear && !isLockActive && !isLockedByAppLock && !isLauncher && !isEssential && !isOurApp) {
                    if (mindfulMgr.shouldTriggerPause(lowerPkg, protectionConfig.enableMindfulPause, timeBoxMgr.isCurrentlyActive(lowerPkg))) {
                        if (mindfulMgr.tryLockTrigger(lowerPkg)) {
                            val pauseIntent = Intent(this, com.zenith.focus.feature.psychology.MindfulPauseActivity::class.java).apply {
                                putExtra(com.zenith.focus.feature.psychology.MindfulPauseActivity.EXTRA_TARGET_PACKAGE, lowerPkg)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                            runCatching { startActivity(pauseIntent) }
                            return
                        }
                    }
                }
            }

            val rules = app?.container?.appLockRepository?.appLockConfig?.value
            if (rules?.isPackageLocked(lowerPkg, isNuclear, isLockActive) == true) {
                val rule = rules.getRule(lowerPkg) ?: return
                blockSelectedApp(rule, isNuclear, nowTime)
                return
            }

            // Whole-app rules, scroll warnings and time boxes above only need the
            // event package. Avoid retrieving any window trees when shields are idle.
            if (rulesLoaded && !isNuclear && !isLockActive &&
                app?.container?.settingsRepository?.habitConfig?.value?.isBedtimeActive(nowTime) == false
            ) {
                xosFreezer.reset()
                if (::buttonShield.isInitialized) buttonShield.removeShield()
                return
            }

            // Launcher & Essential Utility performance & safety guard:
            val isLauncherPkg = TamperDetectionEngine.isLauncherPackage(lowerPkg)
            val isEssential = isEssentialUtility(lowerPkg)
            if (isEssential && !TamperDetectionEngine.isFreezerPackage(lowerPkg)) {
                if (::buttonShield.isInitialized) {
                    buttonShield.removeShield()
                }
                return
            }
            if (isLauncherPkg && ((!isNuclear && !isLockActive) ||
                    app?.container?.settingsRepository?.protectionConfig?.value?.protectFromFreezer == false)) {
                xosFreezer.reset()
                if (::buttonShield.isInitialized) buttonShield.removeShield()
                return
            }

            // Debounce rapid non-window-state events within 60ms
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
                event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                if (pkg == lastPackageName && elapsed - lastEventTime < FAST_DEBOUNCE_MS) {
                    return
                }
            }

            lastEventTime = elapsed
            lastPackageName = pkg

            activeWindowRoot = runCatching { rootInActiveWindow }.getOrNull()
            if (activeWindowRoot == null) eventSrc = runCatching { event.source }.getOrNull()
            val rootNode = activeWindowRoot ?: eventSrc
            val screenContext = try {
                val inspected = HierarchyTraverser.inspect(rootNode)
                // Window events often have the real activity name while the root is a FrameLayout.
                val activity = event.className?.toString()
                if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                    !activity.isNullOrBlank() && inspected.packageName.equals(pkg, ignoreCase = true)
                ) inspected.copy(classNames = inspected.classNames + activity) else inspected
            } catch (t: Throwable) {
                android.util.Log.w("ZenithAccessibility", "Hierarchy inspection error: ${t.message}")
                ScreenContext(packageName = pkg)
            }

            val fromXosFreezer = if ((isLockActive || isNuclear) &&
                app?.container?.settingsRepository?.protectionConfig?.value?.protectFromFreezer == true) {
                xosFreezer.observe(screenContext, elapsed)
            } else {
                xosFreezer.reset()
                false
            }

            val extraWindowContexts = mutableListOf<Pair<String, ScreenContext>>()
            // Multi-Window & Floating Window Scanning (Samsung Pop-up view, Xiaomi Floating, Split-Screen)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val interactiveAppWindows = runCatching {
                    windows.filter { win ->
                        win.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION &&
                        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) !win.isInPictureInPictureMode else true)
                    }.take(3)
                }.getOrDefault(emptyList())

                for (win in interactiveAppWindows) {
                    val winRoot = runCatching { win.root }.getOrNull() ?: continue
                    try {
                        if (winRoot == rootNode) continue
                        val winPkg = winRoot.packageName?.toString() ?: ""
                        val winLower = winPkg.lowercase(Locale.US)
                        if (winLower.isNotBlank() &&
                            winLower != packageName.lowercase(Locale.US) &&
                            !winLower.contains("systemui") &&
                            !(isLauncherPkg && TamperDetectionEngine.isLauncherPackage(winLower))
                        ) {
                            val winContext = runCatching { HierarchyTraverser.inspect(winRoot) }.getOrNull()
                            if (winContext != null) {
                                extraWindowContexts.add(winPkg to winContext)
                            }
                        }
                    } finally {
                        if (Build.VERSION.SDK_INT < 34 && winRoot !== rootNode && winRoot !== eventSrc) {
                            @Suppress("DEPRECATION")
                            runCatching { winRoot.recycle() }
                        }
                    }
                }
            }

            // Execute sequential processing under mutex so parallel windows never race vibrations or ejections
            serviceScope.launch {
                processMutex.withLock {
                    try {
                        val interrupted = processScreenContext(pkg, screenContext, fromXosFreezer = fromXosFreezer)
                        if (!interrupted) {
                            for ((winPkg, winContext) in extraWindowContexts) {
                                if (processScreenContext(winPkg, winContext, foreground = false)) break
                            }
                        }
                    } catch (t: Throwable) {
                        android.util.Log.e("ZenithAccessibility", "processScreenContext failed: ${t.message}", t)
                    }
                }
            }
        } catch (t: Throwable) {
            android.util.Log.e("ZenithAccessibility", "Unhandled error in onAccessibilityEvent safely caught: ${t.message}", t)
        } finally {
            if (Build.VERSION.SDK_INT < 34) {
                if (activeWindowRoot != null) {
                    @Suppress("DEPRECATION")
                    runCatching { activeWindowRoot.recycle() }
                }
                if (eventSrc != null && eventSrc !== activeWindowRoot) {
                    @Suppress("DEPRECATION")
                    runCatching { eventSrc.recycle() }
                }
            }
        }
    }

    private suspend fun processScreenContext(
        pkg: String,
        screenContext: ScreenContext,
        foreground: Boolean = true,
        fromXosFreezer: Boolean = false
    ): Boolean {
        val app = runCatching { ZenithApplication.instance }.getOrNull() ?: return false
        val nuclearRepo = app.container.nuclearModeRepository
        val lockRepo = app.container.lockRepository
        val settingsRepo = app.container.settingsRepository
        val appLockRepo = app.container.appLockRepository
        (nuclearRepo as? NuclearModeRepositoryImpl)?.ensureInitialized()
        (lockRepo as? LockRepositoryImpl)?.ensureInitialized()
        (settingsRepo as? SettingsRepositoryImpl)?.ensureInitialized()
        (appLockRepo as? AppLockRepositoryImpl)?.ensureInitialized()
        val statsRepo = app.container.statisticsRepository

        val targetPkg = if (screenContext.packageName.isNotBlank()) screenContext.packageName.lowercase(Locale.US) else pkg.lowercase(Locale.US)
        if (targetPkg.isBlank() || targetPkg == packageName.lowercase(Locale.US) || targetPkg.contains("systemui")) {
            return false
        }

        val effectiveContext = if (screenContext.packageName.isBlank()) screenContext.copy(packageName = targetPkg) else screenContext

        val nuclearSession = nuclearRepo.session.value
        val lockState = lockRepo.lockState.value
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val isNuclear = nuclearSession.isCurrentlyActive(now, elapsed)
        val isLockActive = lockState.isCurrentlyActive(now)

        if (::buttonShield.isInitialized) {
            withContext(Dispatchers.Main) {
                val stealthCover = settingsRepo.protectionConfig.value.stealthButtonCover
                buttonShield.updateShield(targetPkg, effectiveContext.shortFormTabBounds, isNuclear || isLockActive, stealthCover)
            }
        }

        val intervention = if (foreground) {
            TamperDetectionEngine.sessionIntervention(
                effectiveContext, isLockActive, isNuclear, settingsRepo.protectionConfig.value.protectFromFreezer,
                appLabel, packageName, fromXosFreezer
            )
        } else null
        if (intervention != null) {
            // Do not act on a stale queued window or on a session that has already ended.
            val dismissed = withContext(Dispatchers.Main) {
                val root = runCatching { rootInActiveWindow }.getOrNull() ?: return@withContext false
                try {
                    if (!root.packageName?.toString().equals(targetPkg, true) ||
                        (!lockRepo.lockState.value.isCurrentlyActive() && !nuclearRepo.session.value.isCurrentlyActive()) ||
                        (intervention.isFreezerTamper && !settingsRepo.protectionConfig.value.protectFromFreezer)
                    ) return@withContext false
                    if (intervention.isFreezerTamper) {
                        val current = HierarchyTraverser.inspect(root)
                        val stillInPicker = fromXosFreezer &&
                            xosFreezer.observe(current, SystemClock.elapsedRealtime())
                        if (fromXosFreezer && !stillInPicker) return@withContext false
                        val confirmed = TamperDetectionEngine.sessionIntervention(
                            current, isLockActive, isNuclear, true, appLabel, packageName, stillInPicker
                        )
                        if (confirmed?.isFreezerTamper != true) return@withContext false
                    }
                    canRunTamperAction() && performGlobalAction(GLOBAL_ACTION_BACK)
                } finally {
                    @Suppress("DEPRECATION")
                    if (Build.VERSION.SDK_INT < 33) root.recycle()
                }
            }
            if (!dismissed) return true
            triggerHapticAlert()
            showThrottledToast(
                if (intervention.isFreezerTamper) "Freeze menu closed during your session. Change this in Settings."
                else "Focus session active."
            )
            statsRepo.recordBlockEvent(
                BlockEvent(
                    timestamp = now,
                    packageName = targetPkg,
                    category = ContentCategory.SYSTEM_TAMPER,
                    confidence = 1.0f,
                    ruleId = if (intervention.isFreezerTamper) "tamper_freezer_intercepted" else "tamper_protection"
                )
            )
            return true
        }

        // An explicit whole-app rule takes priority over the automatic feed-scanning skip list.
        val rules = appLockRepo.appLockConfig.value
        if (rules.isPackageLocked(targetPkg, isNuclear, isLockActive)) {
            val rule = rules.getRule(targetPkg) ?: return false
            withContext(Dispatchers.Main) { blockSelectedApp(rule, isNuclear, now) }
            return true
        }
        if (TamperDetectionEngine.isLauncherPackage(targetPkg) || isEssentialUtility(targetPkg)) return false

        val config = settingsRepo.protectionConfig.value
        val habitConfig = settingsRepo.habitConfig.value

        // When Nuclear Mode is active, enforce all active nuclear session categories in effective config
        val effectiveProtectionConfig = if (isNuclear) {
            val cats = if (nuclearSession.enabledCategories.isNotEmpty()) {
                nuclearSession.enabledCategories
            } else {
                setOf(
                    ContentCategory.YOUTUBE_SHORTS,
                    ContentCategory.INSTAGRAM_REELS,
                    ContentCategory.SNAPCHAT_SPOTLIGHT,
                    ContentCategory.FACEBOOK_REELS,
                    ContentCategory.TIKTOK,
                    ContentCategory.OTHER_SHORT_VIDEO,
                    ContentCategory.ADULT_WEBSITE,
                    ContentCategory.ADULT_KEYWORD
                )
            }
            config.copy(
                blockYouTubeShorts = cats.contains(ContentCategory.YOUTUBE_SHORTS),
                blockInstagramReels = cats.contains(ContentCategory.INSTAGRAM_REELS),
                blockSnapchatSpotlight = cats.contains(ContentCategory.SNAPCHAT_SPOTLIGHT),
                blockFacebookReels = cats.contains(ContentCategory.FACEBOOK_REELS),
                blockTikTok = cats.contains(ContentCategory.TIKTOK),
                blockOtherShortVideo = cats.contains(ContentCategory.OTHER_SHORT_VIDEO),
                blockAdultWebsites = cats.contains(ContentCategory.ADULT_WEBSITE),
                blockAdultKeywords = cats.contains(ContentCategory.ADULT_KEYWORD) || cats.contains(ContentCategory.ADULT_WEBSITE),
                browserProtectionEnabled = true,
                strictMode = true
            )
        } else {
            config
        }

        val result = detectionEngine.evaluate(effectiveContext, effectiveProtectionConfig)

        if (result.isBlocked) {

            val isEnforced = com.zenith.focus.accessibility.policy.NuclearProtectionPolicy.shouldBlock(
                result = result,
                nuclearSession = nuclearSession,
                lockState = lockState,
                config = effectiveProtectionConfig,
                nowWallClock = now,
                nowElapsedRealtime = elapsed,
                habitConfig = habitConfig
            )

            if (!isEnforced) {
                return false
            }

            val isAdultCategory = result.category == ContentCategory.ADULT_WEBSITE ||
                                  result.category == ContentCategory.ADULT_KEYWORD

            // Adult content blocks must never be delayed or dropped by the surgical reel cooldown
            if (!isAdultCategory && elapsed - lastEjectTime < EJECT_COOLDOWN_MS) {
                return false
            }
            lastEjectTime = elapsed

            val isDedicatedTab = result.reason.contains("tab actively selected", ignoreCase = true)

            if (targetPkg == lastBlockedPkg && elapsed - lastBlockTimestamp in 750L..3500L) {
                consecutiveBlockCount++
            } else {
                consecutiveBlockCount = 1
            }
            lastBlockTimestamp = elapsed
            lastBlockedPkg = targetPkg

            // 1. PHYSICAL HAPTIC ALERT (debounced)
            triggerHapticAlert()

            // 2. SURGICAL SHORT CLOSE OR INSTANT HOME EJECTION
            withContext(Dispatchers.Main) {
                val isWholeAppCategory = result.category == ContentCategory.ADULT_WEBSITE ||
                                         result.category == ContentCategory.ADULT_KEYWORD ||
                                         result.category == ContentCategory.TIKTOK

                if (isWholeAppCategory) {
                    ejectToHomeScreen()
                    val feedbackText = if (result.category == ContentCategory.TIKTOK) {
                        "🎵 TIKTOK BLOCKED: Feed closed."
                    } else {
                        "🛡️ Explicit content blocked. Exiting to Home."
                    }
                    showThrottledToast(feedbackText, Toast.LENGTH_SHORT)
                } else {
                    if (isDedicatedTab || consecutiveBlockCount >= 3) {
                        ejectToHomeScreen()
                    } else {
                        closeActiveShortsOrReel()
                    }

                    val isBedtime = habitConfig.bedtimeShieldEnabled && habitConfig.isBedtimeActive(now)
                    val feedbackText = when {
                        isNuclear -> "☢️ NUCLEAR SHIELD: Reel/Short closed."
                        lockState.isCurrentlyActive(now) -> "🔒 FOCUS LOCK: Reel/Short closed."
                        isBedtime -> "🌙 BEDTIME SHIELD: Sleep is your superpower. Put your phone down!"
                        else -> "🛡️ SURGICAL SHIELD: Reel/Short closed."
                    }
                    showThrottledToast(feedbackText, Toast.LENGTH_SHORT)
                }
            }

            // 3. Record block event in local database
            statsRepo.recordBlockEvent(
                BlockEvent(
                    timestamp = System.currentTimeMillis(),
                    packageName = pkg,
                    category = result.category,
                    confidence = result.confidence,
                    ruleId = result.ruleId
                )
            )
            return true
        } else {
            // Clean non-blocked screen: reset consecutive block counter immediately
            consecutiveBlockCount = 0
            return false
        }
    }

    private fun blockSelectedApp(rule: LockedAppRule, nuclear: Boolean, timestamp: Long) {
        if (::buttonShield.isInitialized) buttonShield.removeShield()
        if (::timeBoxProgressShield.isInitialized) timeBoxProgressShield.remove()
        ejectToHomeScreen()
        triggerHapticAlert()
        val elapsed = SystemClock.elapsedRealtime()
        if (lastAppBlockAt > 0 && elapsed - lastAppBlockAt < EJECT_COOLDOWN_MS) return
        lastAppBlockAt = elapsed
        val mode = when {
            nuclear -> AppLockMode.NUCLEAR_ONLY
            rule.lockMode == AppLockMode.FOCUS -> AppLockMode.FOCUS
            else -> AppLockMode.PERMANENT
        }
        showThrottledToast("${rule.appName} is blocked · ${mode.displayName}")
        serviceScope.launch {
            ZenithApplication.instance.container.statisticsRepository.recordBlockEvent(
                BlockEvent(
                    timestamp = timestamp, packageName = rule.packageName,
                    category = ContentCategory.APP_LOCK, confidence = 1.0f,
                    ruleId = when (mode) {
                        AppLockMode.NUCLEAR_ONLY -> "app_lock_nuclear"
                        AppLockMode.FOCUS -> "app_lock_focus"
                        else -> "app_lock_permanent"
                    }
                )
            )
        }
    }

    private fun canRunTamperAction(elapsedNow: Long = SystemClock.elapsedRealtime()): Boolean {
        val prev = lastTamperActionTime.get()
        if (prev > 0L && elapsedNow - prev < TAMPER_ACTION_COOLDOWN_MS) {
            return false
        }
        return lastTamperActionTime.compareAndSet(prev, elapsedNow)
    }

    private fun showThrottledToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
        val elapsedNow = SystemClock.elapsedRealtime()
        val prev = lastToastTime.get()
        if (prev > 0L && elapsedNow - prev < TOAST_COOLDOWN_MS) return
        if (!lastToastTime.compareAndSet(prev, elapsedNow)) return

        val show = {
            runCatching { Toast.makeText(applicationContext, message, duration).show() }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            show()
        } else {
            mainHandler.post { show() }
        }
    }

    private fun closeActiveShortsOrReel() {
        // Press BACK to exit the short/reel player while keeping the main app open
        runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
    }

    private fun ejectToHomeScreen() {
        val elapsedNow = SystemClock.elapsedRealtime()
        val prev = lastGlobalEjectTime.get()
        if (prev > 0L && elapsedNow - prev < EJECT_GLOBAL_COOLDOWN_MS) return
        if (!lastGlobalEjectTime.compareAndSet(prev, elapsedNow)) return

        // Press BACK to dismiss dialog/player, then return to Home Screen
        runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
        runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }
        val launchHome = {
            runCatching {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(homeIntent)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            launchHome()
        } else {
            mainHandler.post { launchHome() }
        }
    }

    private fun triggerHapticAlert() {
        val elapsedNow = SystemClock.elapsedRealtime()
        val prev = lastHapticTime.get()
        if (prev > 0L && elapsedNow - prev < HAPTIC_COOLDOWN_MS) return
        if (!lastHapticTime.compareAndSet(prev, elapsedNow)) return

        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 180, 80, 250)
                val amplitudes = intArrayOf(0, 255, 0, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(400L)
            }
        }
    }

    override fun onInterrupt() {
        xosFreezer.reset()
        if (::overlayWindowManager.isInitialized) {
            overlayWindowManager.dismissOverlay()
        }
        if (::buttonShield.isInitialized) {
            buttonShield.removeShield()
        }
        if (::timeBoxProgressShield.isInitialized) {
            timeBoxProgressShield.remove()
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (::buttonShield.isInitialized) {
            buttonShield.removeShield()
        }
        if (::timeBoxProgressShield.isInitialized) {
            timeBoxProgressShield.remove()
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        ServiceStateBroadcaster.updateConnected(false)
        if (::overlayWindowManager.isInitialized) {
            overlayWindowManager.dismissOverlay()
        }
        if (::buttonShield.isInitialized) {
            buttonShield.removeShield()
        }
        if (::timeBoxProgressShield.isInitialized) {
            timeBoxProgressShield.remove()
        }
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {}
        serviceScope.cancel()
    }
}

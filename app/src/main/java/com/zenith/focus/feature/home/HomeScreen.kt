package com.zenith.focus.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.focus.core.designsystem.EarthTheme
import com.zenith.focus.core.designsystem.EtherealCanvas
import com.zenith.focus.core.designsystem.EtherealCanvasBlush
import com.zenith.focus.core.permission.OemNavigationManager
import com.zenith.focus.core.time.DateTimeUtils
import com.zenith.focus.domain.model.LockState
import com.zenith.focus.domain.nuclear.NuclearSession
import com.zenith.focus.feature.stats.FocusScoreCalculator
import kotlinx.coroutines.delay

private val secondaryText = Color(0xFF635D70)
private val focusViolet = Color(0xFF60439E)

@Composable
fun HomeScreen(
    nuclearSession: NuclearSession,
    lockState: LockState,
    isServiceConnected: Boolean,
    isDeviceAdminActive: Boolean,
    todayTotalBlocks: Int,
    todayImpulsesDefeated: Int,
    todayDoomscrollsBroken: Int,
    todayTamperAttempts: Int,
    focusStreakDays: Int,
    onArmNuclearClicked: () -> Unit,
    onStartLockClicked: () -> Unit,
    onUnlockClicked: () -> Unit,
    onNavigateProtection: () -> Unit,
    onNavigateStats: () -> Unit,
    onEnableAccessibility: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onOpenGuide: () -> Unit,
    onNavigateAppLock: () -> Unit,
    lockedAppsCount: Int
) {
    val earth = EarthTheme.colors
    val context = LocalContext.current
    var now by remember(nuclearSession, lockState) { mutableLongStateOf(System.currentTimeMillis()) }
    val isNuclearActive = nuclearSession.isCurrentlyActive(now)
    val isRegularLocked = lockState.isCurrentlyActive(now)

    LaunchedEffect(nuclearSession, lockState) {
        while (nuclearSession.isCurrentlyActive(now) || lockState.isCurrentlyActive(now)) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }

    val focusMetrics = remember(todayImpulsesDefeated, todayDoomscrollsBroken, todayTotalBlocks, todayTamperAttempts, focusStreakDays, isNuclearActive) {
        val shortFormCount = (todayTotalBlocks - todayImpulsesDefeated - todayDoomscrollsBroken - todayTamperAttempts).coerceAtLeast(0)
        FocusScoreCalculator.calculateMetrics(
            impulsesDefeated = todayImpulsesDefeated,
            doomscrollsBroken = todayDoomscrollsBroken,
            shortFormBlocks = shortFormCount,
            tamperAttempts = todayTamperAttempts,
            streakDays = focusStreakDays,
            isNuclearActive = isNuclearActive
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EtherealCanvas, EtherealCanvasBlush)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Reel Narcotics",
                modifier = Modifier.weight(1f),
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                color = earth.textPrimary
            )
            TextButton(onClick = onOpenGuide) {
                Icon(Icons.Outlined.HelpOutline, contentDescription = null, tint = focusViolet, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Guide", color = focusViolet)
            }
        }

        if (!isServiceConnected) {
            ShieldSetup(
                onAccessibility = onEnableAccessibility,
                onAppInfo = { OemNavigationManager.openAppInfo(context) },
                onBattery = { OemNavigationManager.openBatteryOptimization(context) }
            )
        }

        Surface(shape = RoundedCornerShape(24.dp), color = Color.Transparent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Color(0xFFE9DFFF), Color(0xFFFFE6DF))))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Timer, contentDescription = null, tint = focusViolet)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isNuclearActive -> "Nuclear Mode active"
                            isRegularLocked -> "Focus Lock active"
                            else -> "Focus Lock"
                        },
                        color = earth.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isNuclearActive || isRegularLocked) {
                    val remaining = if (isNuclearActive) nuclearSession.remainingMillis(now) else lockState.remainingMillis(now)
                    Text(
                        text = DateTimeUtils.formatRemaining(remaining),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = earth.textPrimary
                    )
                }
                Button(
                    onClick = when {
                        isNuclearActive -> onArmNuclearClicked
                        isRegularLocked -> onUnlockClicked
                        else -> onStartLockClicked
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = focusViolet),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        when {
                            isNuclearActive -> "Extend Nuclear Mode"
                            isRegularLocked -> "Unlock focus session"
                            else -> "Choose duration"
                        }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .clickable(role = Role.Button, onClickLabel = "View insights", onClick = onNavigateStats)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Daily focus score", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = secondaryText)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${focusMetrics.score}", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = focusViolet)
                    Text(" / 100", color = secondaryText)
                    if (isNuclearActive) {
                        Text("Nuclear +10", modifier = Modifier.padding(start = 12.dp), color = focusViolet, fontSize = 13.sp)
                    }
                }
                Text(
                    text = "$todayTotalBlocks blocked today  •  ${focusMetrics.timeReclaimedMinutes} min saved",
                    color = secondaryText,
                    fontSize = 14.sp
                )
                if (todayImpulsesDefeated > 0) {
                    Text("Impulses resisted today: $todayImpulsesDefeated", color = secondaryText, fontSize = 14.sp)
                }
            }
        }

        Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
            Column {
                HomeAction(Icons.Outlined.Shield, "Shields", "Feeds and websites", onNavigateProtection)
                Divider(color = earth.border)
                val appSummary = when (lockedAppsCount) {
                    0 -> "Choose apps"
                    1 -> "1 app selected"
                    else -> "$lockedAppsCount apps selected"
                }
                HomeAction(Icons.Outlined.Apps, "App Lock", appSummary, onNavigateAppLock)
                if (!isNuclearActive) {
                    Divider(color = earth.border)
                    HomeAction(Icons.Outlined.Lock, "Nuclear Mode", "No early unlock", onArmNuclearClicked)
                }
            }
        }

        if (!isDeviceAdminActive) {
            OutlinedButton(onClick = onEnableDeviceAdmin, modifier = Modifier.fillMaxWidth()) {
                Text("Enable uninstall protection", color = focusViolet)
            }
        }
    }
}

@Composable
private fun HomeAction(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = focusViolet)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(detail, color = secondaryText, fontSize = 13.sp)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = secondaryText)
    }
}

@Composable
private fun ShieldSetup(onAccessibility: () -> Unit, onAppInfo: () -> Unit, onBattery: () -> Unit) {
    val guidance = remember { OemNavigationManager.getGuidance() }
    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFFFEDE8)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Accessibility Shield is off", color = Color(0xFF982A20), fontWeight = FontWeight.Bold)
            Text(
                "Enable Reel Narcotics in Accessibility. If it’s already on, switch it off and on again.",
                fontSize = 14.sp
            )
            Button(
                onClick = onAccessibility,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA53126))
            ) { Text("Open Accessibility") }
            Text(
                "On ${guidance.brand.displayName}, allow restricted settings in App info if needed. Set battery usage to unrestricted if the shield keeps stopping.",
                fontSize = 13.sp,
                color = secondaryText
            )
            Row {
                TextButton(onClick = onAppInfo, modifier = Modifier.weight(1f)) { Text("App info", color = focusViolet) }
                TextButton(onClick = onBattery, modifier = Modifier.weight(1f)) { Text("Battery settings", color = focusViolet) }
            }
        }
    }
}

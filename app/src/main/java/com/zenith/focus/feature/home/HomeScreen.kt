package com.zenith.focus.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.focus.core.designsystem.*
import com.zenith.focus.core.time.DateTimeUtils
import com.zenith.focus.feature.stats.blockCount
import com.zenith.focus.domain.model.LockState
import com.zenith.focus.domain.nuclear.NuclearSession
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle

@Composable
fun HomeScreen(
    nuclearSession: NuclearSession,
    lockState: LockState,
    isServiceConnected: Boolean = true,
    todayTotalBlocks: Int,
    todayImpulsesDefeated: Int = 0,
    todayDoomscrollsBroken: Int = 0,
    todayTamperAttempts: Int = 0,
    focusStreakDays: Int,
    onArmNuclearClicked: () -> Unit,
    onStartLockClicked: () -> Unit,
    onUnlockClicked: () -> Unit,
    onNavigateProtection: () -> Unit,
    onNavigateStats: () -> Unit,
    onEnableAccessibility: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onNavigateAppLock: () -> Unit = {},
    lockedAppsCount: Int = 0
) {
    val earth = EarthTheme.colors
    var now by remember(lockState, nuclearSession) { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, lockState, nuclearSession) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            now = System.currentTimeMillis()
            while (lockState.isCurrentlyActive(now) || nuclearSession.isCurrentlyActive(now)) {
                delay(1000L)
                now = System.currentTimeMillis()
            }
        }
    }

    val isNuclearActive = nuclearSession.isCurrentlyActive(now)
    val isRegularLocked = lockState.isCurrentlyActive(now)
    val remainingNuclearMillis = nuclearSession.remainingMillis(now)
    val remainingLockMillis = lockState.remainingMillis(now)

    val focusMetrics = remember(todayImpulsesDefeated, todayDoomscrollsBroken, todayTotalBlocks, todayTamperAttempts, focusStreakDays, isNuclearActive) {
        val shortFormCount = (todayTotalBlocks - todayImpulsesDefeated - todayDoomscrollsBroken - todayTamperAttempts).coerceAtLeast(0)
        com.zenith.focus.feature.stats.FocusScoreCalculator.calculateMetrics(
            impulsesDefeated = todayImpulsesDefeated,
            doomscrollsBroken = todayDoomscrollsBroken,
            shortFormBlocks = shortFormCount,
            tamperAttempts = todayTamperAttempts,
            streakDays = focusStreakDays,
            isNuclearActive = isNuclearActive
        )
    }

    val active = isNuclearActive || isRegularLocked
    val action = when {
        !isServiceConnected -> onEnableAccessibility
        isNuclearActive -> onArmNuclearClicked
        isRegularLocked -> onUnlockClicked
        else -> onStartLockClicked
    }
    val actionLabel = when {
        !isServiceConnected -> "Enable Accessibility"
        isNuclearActive -> "Extend Nuclear Mode"
        isRegularLocked -> "Unlock Focus Lock"
        else -> "Choose duration"
    }
    val progress = when {
        isNuclearActive -> nuclearSession.progressFraction(now)
        isRegularLocked -> lockState.progressFraction(now)
        else -> 0f
    }
    val time = if (isNuclearActive) remainingNuclearMillis else remainingLockMillis
    val accent = if (isNuclearActive) OrbitalCoral else earth.camelOchre
    val background = remember(earth) { earth.canvasBrush }
    Column(
        modifier = Modifier.fillMaxSize().background(background)
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Reel Narcotics", color = earth.textPrimary, fontSize = 25.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))
        if (!isServiceConnected) {
            Text("Accessibility is off. Enable it to block apps and feeds.",
                color = earth.textMuted, fontSize = 14.sp, lineHeight = 20.sp,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
        }
        Box(
            modifier = Modifier.size(206.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent)))
                .clickable(onClick = action),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(accent.copy(alpha = 0.16f), style = stroke)
                if (active) drawArc(accent, -90f, 360f * progress, false, style = stroke)
                for (i in 0 until 60) {
                    val angle = Math.PI * i / 30
                    val direction = Offset(kotlin.math.sin(angle).toFloat(), -kotlin.math.cos(angle).toFloat())
                    val outer = size.minDimension / 2 - 9.dp.toPx()
                    val inner = outer - (if (i % 5 == 0) 8.dp else 4.dp).toPx()
                    drawLine(accent.copy(alpha = if (i % 5 == 0) 0.85f else 0.32f),
                        center + direction * inner, center + direction * outer,
                        strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (active) Icons.Outlined.Lock else Icons.Outlined.Timer,
                    contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    if (active) DateTimeUtils.formatRemaining(time) else "Focus Lock",
                    color = earth.textPrimary, fontSize = if (time >= 86400000L) 17.sp else 24.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Text(when {
                    isNuclearActive -> "Nuclear Mode"
                    isRegularLocked -> "Time left"
                    else -> "Ready to start"
                }, color = earth.textMuted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = action, shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = OrbitalCoral, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
        ) {
            Text(actionLabel, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.ArrowForward, null, modifier = Modifier.size(19.dp))
        }
        if (!isServiceConnected && active) {
            OutlinedButton(onClick = if (isNuclearActive) onArmNuclearClicked else onUnlockClicked) {
                Text(if (isNuclearActive) "Extend Nuclear Mode" else "Unlock Focus Lock")
            }
        }
        Spacer(Modifier.height(20.dp))
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = earth.surface),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigateStats)
        ) {
            Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Daily focus score", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = earth.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("${blockCount(todayTotalBlocks)} · ${focusMetrics.timeReclaimedMinutes} min saved (est.)",
                        fontSize = 13.sp, color = earth.textMuted)
                }
                Text("${focusMetrics.score}", color = earth.camelOchre,
                    fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Outlined.ChevronRight, null, tint = earth.textMuted)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeAction(Modifier.weight(1f), Icons.Outlined.Apps, "App Lock",
                if (lockedAppsCount == 0) "Choose apps" else "$lockedAppsCount selected", earth.camelOchre, onNavigateAppLock)
            HomeAction(Modifier.weight(1f), Icons.Outlined.Lock, "Nuclear Mode",
                if (isNuclearActive) "Extend timer" else "No early unlock", OrbitalCoral, onArmNuclearClicked)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeAction(Modifier.weight(1f), Icons.Outlined.Shield, "Shields",
                "Choose feeds", OrbitalMint, onNavigateProtection)
            HomeAction(Modifier.weight(1f), Icons.Outlined.MenuBook, "Guide",
                "How locks work", OrbitalSky, onOpenGuide)
        }
    }
}

@Composable
private fun HomeAction(
    modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String,
    caption: String, color: Color, onClick: () -> Unit
) {
    val earth = EarthTheme.colors
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(earth.surface)
        .clickable(onClick = onClick).padding(16.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = earth.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(caption, color = earth.textMuted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

package com.zenith.focus.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.focus.R
import com.zenith.focus.core.designsystem.*
import com.zenith.focus.core.ui.OemPermissionCard
import com.zenith.focus.core.ui.RestrictedSettingsGuideDialog
import com.zenith.focus.domain.model.ContentCategory
import com.zenith.focus.domain.model.ProtectionConfig
import com.zenith.focus.feature.protection.EtherealDivider
import com.zenith.focus.feature.protection.EtherealToggle

@Composable
fun OnboardingScreen(
    config: ProtectionConfig,
    isServiceConnected: Boolean,
    onToggleCategory: (ContentCategory, Boolean) -> Unit,
    onCompleteOnboarding: () -> Unit
) {
    val earth = EarthTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    var currentPage by remember { mutableIntStateOf(0) }
    var showRestrictedDialog by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    val totalPages = 3
    val scrollState = rememberScrollState()

    if (showRestrictedDialog) {
        RestrictedSettingsGuideDialog(onDismiss = { showRestrictedDialog = false })
    }

    if (showAccessibilityDisclosure) {
        com.zenith.focus.core.ui.AccessibilityDisclosureDialog(
            onDismiss = { showAccessibilityDisclosure = false },
            onConfirm = {
                showAccessibilityDisclosure = false
                com.zenith.focus.core.permission.OemNavigationManager.openAccessibilitySettings(context)
            }
        )
    }

    // Warm Ivory Linen & Peach Mist Gradient Canvas
    val canvasBrush = remember(earth) { earth.canvasBrush }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBrush)
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Page Indicators
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                for (i in 0 until totalPages) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (i == currentPage) 26.dp else 8.dp, 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (i == currentPage) OrbitalCoral else earth.border)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Brand Logo with refined border
            Image(
                painter = painterResource(id = R.drawable.ic_reel_narcotics_logo),
                contentDescription = "Reel Narcotics",
                modifier = Modifier
                    .size(86.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.5.dp, earth.border, RoundedCornerShape(24.dp))
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Page Content Container
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (currentPage) {
                    // STEP 1: VALUE PROPOSITION HERO
                    0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "REEL NARCOTICS",
                            color = OrbitalCoral,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Break the Scroll.\nTake Back Attention.",
                            color = earth.textPrimary,
                            fontSize = 26.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            lineHeight = 32.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Choose the apps and feeds you want to pause, then set a timer.",
                            color = earth.textMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))

                        // 3 Value Pillars
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = earth.surface.copy(alpha = 0.90f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, earth.border, RoundedCornerShape(22.dp))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                ValuePillarRow("🛡️", "Feed controls", "Block Shorts and Reels while keeping regular videos and chats available.")
                                Spacer(modifier = Modifier.height(14.dp))
                                ValuePillarRow("🔒", "Local storage", "Your app rules and focus history stay on this device.")
                                Spacer(modifier = Modifier.height(14.dp))
                                ValuePillarRow("⚡", "App Lock", "Choose Focus, Nuclear or 24/7 for each app.")
                            }
                        }
                    }

                    // STEP 2: SMART SHIELD SETUP
                    1 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "STEP 2 OF 3 • ACCESSIBILITY",
                            color = OrbitalCoral,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Activate Reel Shield",
                            color = earth.textPrimary,
                            fontSize = 24.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "The shield checks visible screen labels and web addresses on your device. It can use Back or Home to block selected apps, feeds and supported Freeze menus.",
                            color = earth.textMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(18.dp))

                        OemPermissionCard(
                            isServiceConnected = isServiceConnected,
                            onOpenGuideDialog = { showRestrictedDialog = true },
                            onOpenAccessibility = { showAccessibilityDisclosure = true }
                        )
                    }

                    // STEP 3: CUSTOMIZE TARGETS & READY
                    2 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "STEP 3 OF 3 • CUSTOMIZE",
                            color = OrbitalCoral,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Choose Your Targets",
                            color = earth.textPrimary,
                            fontSize = 24.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Choose what to block. You can change these settings later.",
                            color = earth.textMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = earth.surface.copy(alpha = 0.90f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, earth.border, RoundedCornerShape(22.dp))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                                OnboardingToggleRow("YouTube Shorts", config.blockYouTubeShorts) {
                                    onToggleCategory(ContentCategory.YOUTUBE_SHORTS, it)
                                }
                                com.zenith.focus.feature.protection.EtherealDivider()
                                OnboardingToggleRow("Instagram Reels", config.blockInstagramReels) {
                                    onToggleCategory(ContentCategory.INSTAGRAM_REELS, it)
                                }
                                com.zenith.focus.feature.protection.EtherealDivider()
                                OnboardingToggleRow("Facebook Reels", config.blockFacebookReels) {
                                    onToggleCategory(ContentCategory.FACEBOOK_REELS, it)
                                }
                                com.zenith.focus.feature.protection.EtherealDivider()
                                OnboardingToggleRow("Snapchat Spotlight", config.blockSnapchatSpotlight) {
                                    onToggleCategory(ContentCategory.SNAPCHAT_SPOTLIGHT, it)
                                }
                                com.zenith.focus.feature.protection.EtherealDivider()
                                OnboardingToggleRow("TikTok", config.blockTikTok) {
                                    onToggleCategory(ContentCategory.TIKTOK, it)
                                }
                                com.zenith.focus.feature.protection.EtherealDivider()
                                OnboardingToggleRow("Adult Websites", config.blockAdultWebsites) {
                                    onToggleCategory(ContentCategory.ADULT_WEBSITE, it)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Bottom Navigation Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentPage > 0) {
                    OutlinedButton(
                        onClick = { currentPage-- },
                        border = BorderStroke(1.dp, earth.border),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("BACK", color = earth.textMuted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                } else {
                    Spacer(modifier = Modifier.width(60.dp))
                }

                Button(
                    onClick = {
                        if (currentPage < totalPages - 1) {
                            currentPage++
                        } else {
                            onCompleteOnboarding()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrbitalCoral,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = if (currentPage == totalPages - 1) "ENTER FOCUS MODE ➔" else "NEXT ➔",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ValuePillarRow(icon: String, title: String, description: String) {
    val earth = EarthTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(icon, fontSize = 18.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                color = earth.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                color = earth.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun OnboardingToggleRow(title: String, isChecked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val earth = EarthTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!isChecked) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, color = earth.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        com.zenith.focus.feature.protection.EtherealToggle(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            activeColor = OrbitalCoral
        )
    }
}

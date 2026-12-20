package com.zenith.focus.feature.physical

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zenith.focus.core.designsystem.EarthTheme
import com.zenith.focus.domain.model.ProtectionConfig

@Composable
fun PhysicalAnchorSetupDialog(
    config: ProtectionConfig,
    scannedNfcTagHash: String? = null,
    onClearScannedNfcTag: () -> Unit = {},
    onSaveNfcHash: (String) -> Unit,
    onSaveQrHash: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val earth = EarthTheme.colors
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isNfcSupported = remember { PhysicalAnchorManager.isNfcSupported(context) }

    LaunchedEffect(scannedNfcTagHash) {
        if (!scannedNfcTagHash.isNullOrBlank()) {
            onSaveNfcHash(scannedNfcTagHash)
            Toast.makeText(context, "NFC key linked", Toast.LENGTH_SHORT).show()
            onClearScannedNfcTag()
        }
    }

    var selectedTab by remember { mutableIntStateOf(if (isNfcSupported) 0 else 1) } // 0 = NFC, 1 = QR

    var generatedPayload by remember { mutableStateOf<String?>(null) }
    var manualQrInput by remember { mutableStateOf("") }

    val hasRegisteredNfc = config.nfcAnchorHash.isNotBlank()
    val hasRegisteredQr = config.qrAnchorHash.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = earth.surfaceSoft,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .border(1.dp, earth.border, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Physical focus key",
                    color = earth.forestDark,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Link a key to unlock a focus session early.",
                    color = earth.textMuted,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                if (isNfcSupported) {
                    // Mode Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(earth.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedTab == 0) Color.White else Color.Transparent)
                                .clickable { selectedTab = 0 }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Nfc,
                                    contentDescription = "NFC",
                                    tint = if (selectedTab == 0) earth.forestDark else earth.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "NFC key",
                                    color = if (selectedTab == 0) earth.forestDark else earth.textMuted,
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedTab == 1) Color.White else Color.Transparent)
                                .clickable { selectedTab = 1 }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCode,
                                    contentDescription = "QR",
                                    tint = if (selectedTab == 1) earth.forestDark else earth.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "QR key",
                                    color = if (selectedTab == 1) earth.forestDark else earth.textMuted,
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                }

                if (selectedTab == 0 && isNfcSupported) {
                    // NFC SECTION
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(if (hasRegisteredNfc) Color(0xFFE8F5E9) else earth.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasRegisteredNfc) Icons.Outlined.CheckCircle else Icons.Outlined.Nfc,
                            contentDescription = "NFC",
                            tint = if (hasRegisteredNfc) earth.forestGreen else earth.camelOchre,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (hasRegisteredNfc) "NFC key linked" else "Ready to link a key",
                        color = earth.forestDark,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Hold an NFC tag or transit pass against the back of your phone.",
                        color = earth.textMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp
                    )

                    if (hasRegisteredNfc) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onSaveNfcHash("") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(text = "Unlink NFC key", fontSize = 11.sp, color = earth.camelOchre)
                        }
                    }
                } else {
                    val payload = generatedPayload
                    if (payload == null) {
                        OutlinedButton(
                            onClick = { generatedPayload = PhysicalAnchorManager.generateZenithAnchorPayload() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create QR key")
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    } else {
                        val qrBitmap = remember(payload) { QrCodeGenerator.generateQrBitmap(payload, 320) }
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(160.dp)
                                    .background(Color.White, RoundedCornerShape(12.dp))
                                    .border(1.dp, earth.border, RoundedCornerShape(12.dp))
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Focus key QR code",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Button(
                                onClick = {
                                    val hash = PhysicalAnchorManager.hashString(payload)
                                    onSaveQrHash(hash)
                                    clipboardManager.setText(AnnotatedString(payload))
                                    Toast.makeText(context, "QR key linked and copied", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = earth.forestGreen),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text(text = "Link and copy", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedButton(
                                onClick = {
                                    generatedPayload = PhysicalAnchorManager.generateZenithAnchorPayload()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Icon(imageVector = Icons.Outlined.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Text(
                        text = "Or enter the text of an existing QR key",
                        color = earth.textMuted,
                        fontSize = 11.5.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = manualQrInput,
                        onValueChange = { manualQrInput = it },
                        placeholder = { Text("QR key text", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    if (manualQrInput.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val hash = PhysicalAnchorManager.hashString(manualQrInput)
                                onSaveQrHash(hash)
                                Toast.makeText(context, "QR key linked", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = earth.camelOchre),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(38.dp)
                        ) {
                            Text(text = "Link existing key", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (hasRegisteredQr) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "QR key linked",
                            color = earth.forestGreen,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Done button
                Button(
                    onClick = {
                        if (hasRegisteredNfc || hasRegisteredQr) {
                            onToggleEnabled(true)
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = earth.forestDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(text = "SAVE & CLOSE", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

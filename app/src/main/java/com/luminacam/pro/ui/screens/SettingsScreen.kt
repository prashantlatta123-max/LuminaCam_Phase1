package com.luminacam.pro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminacam.pro.model.AppSettings
import com.luminacam.pro.model.CameraHardwareDiagnostics
import com.luminacam.pro.ui.theme.*

@Composable
fun SettingsScreen(
    settings: AppSettings,
    diagnostics: CameraHardwareDiagnostics,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit
) {
    var expandedSection by remember { mutableStateOf<String?>("AI SETTINGS") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MotoCharcoalBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar matching Moto Settings screenshot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Normal
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsAccordion(
                icon = Icons.Rounded.AutoAwesome,
                title = "AI SETTINGS",
                subtitle = "Smart capture, single-shot lock & AI depth",
                expanded = expandedSection == "AI SETTINGS",
                onToggle = { expandedSection = if (expandedSection == "AI SETTINGS") null else "AI SETTINGS" }
            ) {
                SettingToggleRow(
                    title = "Wait-for-Portrait Shutter Lock",
                    desc = "Lock shutter until current photo finishes (Best for 6GB RAM)",
                    checked = settings.waitForPortraitLock,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(waitForPortraitLock = v) } }
                )
                SettingToggleRow(
                    title = "Live Notification Processing Bar",
                    desc = "Show 25% → 50% → 75% → 100% progress in status bar",
                    checked = settings.liveNotificationBar,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(liveNotificationBar = v) } }
                )
                SettingToggleRow(
                    title = "MODNet Hair Matting (Inbuilt)",
                    desc = "Fine edge & hair cutout for DSLR human portraits",
                    checked = settings.modNetHairMatting,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(modNetHairMatting = v) } }
                )
                SettingToggleRow(
                    title = "Depth Anything V2 3D Map",
                    desc = "Progressive distance-based DSLR blur gradient",
                    checked = settings.depthAnythingV2,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(depthAnythingV2 = v) } }
                )
            }

            SettingsAccordion(
                icon = Icons.Rounded.PhotoCamera,
                title = "PHOTOS",
                subtitle = "Still photography, GCam HDR+ & ZEISS watermark",
                expanded = expandedSection == "PHOTOS",
                onToggle = { expandedSection = if (expandedSection == "PHOTOS") null else "PHOTOS" }
            ) {
                SettingToggleRow(
                    title = "Camera2 Auto RAW/YUV Fallback",
                    desc = "Use RAW_SENSOR if available, safely fall back to YUV",
                    checked = settings.autoRawFallback,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoRawFallback = v) } }
                )
                SettingToggleRow(
                    title = "ZEISS Signature Watermark",
                    desc = "Add Lumina Cam | ZEISS lens & focal frame at bottom",
                    checked = settings.zeissWatermark,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(zeissWatermark = v) } }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("HDR+ Burst Frames", color = Color.White, fontSize = 14.sp)
                        Text("More frames = cleaner shadows", color = MotoSubtitleGray, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 5, 7).forEach { count ->
                            val selected = settings.hdrBurstFrames == count
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MotoOlivePill else MotoSurfaceElevated)
                                    .clickable { onUpdateSettings { it.copy(hdrBurstFrames = count) } }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$count",
                                    color = if (selected) MotoOlivePillText else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            SettingsAccordion(
                icon = Icons.Rounded.Videocam,
                title = "VIDEOS",
                subtitle = "Motion capture settings",
                expanded = expandedSection == "VIDEOS",
                onToggle = { expandedSection = if (expandedSection == "VIDEOS") null else "VIDEOS" }
            ) {
                Text(
                    text = "1080p 30fps EIS Ready • Video encoder module connects in Phase 2.",
                    color = MotoSubtitleGray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }

            SettingsAccordion(
                icon = Icons.Rounded.TouchApp,
                title = "CAPTURE SETTINGS",
                subtitle = "Guides, grid lines and haptic feedback",
                expanded = expandedSection == "CAPTURE SETTINGS",
                onToggle = { expandedSection = if (expandedSection == "CAPTURE SETTINGS") null else "CAPTURE SETTINGS" }
            ) {
                SettingToggleRow(
                    title = "Rule-of-Thirds Grid",
                    desc = "Show subtle 3×3 alignment grid on viewfinder",
                    checked = settings.showGridLines,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showGridLines = v) } }
                )
                SettingToggleRow(
                    title = "Haptic Vibration on Save",
                    desc = "Gentle vibration when processing reaches 100%",
                    checked = settings.hapticOnSave,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticOnSave = v) } }
                )
                SettingToggleRow(
                    title = "Tap to Focus & Meter",
                    desc = "Touch viewfinder to lock focus & exposure",
                    checked = settings.tapToFocus,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(tapToFocus = v) } }
                )
            }

            SettingsAccordion(
                icon = Icons.Rounded.Save,
                title = "SAVE SETTINGS",
                subtitle = "Storage path DCIM/LuminaCam & JPEG quality",
                expanded = expandedSection == "SAVE SETTINGS",
                onToggle = { expandedSection = if (expandedSection == "SAVE SETTINGS") null else "SAVE SETTINGS" }
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("JPEG Output Quality", color = Color.White, fontSize = 14.sp)
                        Text("${settings.jpegQuality}%", color = MotoOlivePill, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = settings.jpegQuality.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(jpegQuality = v.toInt()) } },
                        valueRange = 85f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = MotoOlivePill,
                            activeTrackColor = MotoOlivePill
                        )
                    )
                    Text(
                        text = "Folder: Internal Storage / DCIM / LuminaCam",
                        color = MotoSubtitleGray,
                        fontSize = 12.sp
                    )
                }
            }

            SettingsAccordion(
                icon = Icons.Rounded.Info,
                title = "ABOUT",
                subtitle = "Moto G31 Camera2 Diagnostics & Build Info",
                expanded = expandedSection == "ABOUT",
                onToggle = { expandedSection = if (expandedSection == "ABOUT") null else "ABOUT" }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MotoSurfaceElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    DiagnosticLine("App Build", "Lumina Cam v1.0.0-phase1")
                    DiagnosticLine("Device", diagnostics.deviceModel)
                    DiagnosticLine("OS", diagnostics.androidVersion)
                    DiagnosticLine("RAM", diagnostics.totalRamGb)
                    DiagnosticLine("Camera2 Level", diagnostics.hardwareLevel)
                    DiagnosticLine("RAW_SENSOR", if (diagnostics.supportsRawSensor) "Supported ✓" else "Not Exposed (Fallback)")
                    DiagnosticLine("Camera IDs", "Rear=${diagnostics.rearCameraId} | Front=${diagnostics.frontCameraId} | UW=${diagnostics.ultraWideCameraId ?: "N/A"}")
                    DiagnosticLine("Pipeline", diagnostics.activePipelineNote)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsAccordion(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onToggle() }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MotoSettingsBadge),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MotoCharcoalBg,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MotoOlivePill,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MotoSubtitleGray,
                    fontSize = 13.sp
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.LightGray
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 56.dp, top = 4.dp, bottom = 10.dp, end = 6.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp)
            Text(desc, color = MotoSubtitleGray, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MotoOlivePillText,
                checkedTrackColor = MotoOlivePill
            )
        )
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MotoSubtitleGray, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

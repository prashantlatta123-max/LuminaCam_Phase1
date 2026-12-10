package com.luminacam.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminacam.pro.model.CameraMode
import com.luminacam.pro.ui.theme.MotoMoreBackdrop

private data class MoreGridItem(
    val title: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val targetMode: CameraMode? = null,
    val infoMessage: String? = null
)

@Composable
fun MoreModesOverlay(
    onSelectMode: (CameraMode) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        MoreGridItem("Cutout", Icons.Rounded.Layers, true, CameraMode.PORTRAIT, "MODNet Hair Cutout Active in Portrait"),
        MoreGridItem("Spot Colour", Icons.Rounded.ColorLens, true, CameraMode.PHOTO, "Select Black & Gold / Classic B&W in Filters"),
        MoreGridItem("Night Vision", Icons.Rounded.NightsStay, true, CameraMode.NIGHT),
        MoreGridItem("ZEISS Studio", Icons.Rounded.Camera, true, CameraMode.PORTRAIT),
        MoreGridItem("Panorama", Icons.Rounded.Panorama, true, null, "Panorama stitcher scheduled for Phase 2"),
        MoreGridItem("Group Selfie", Icons.Rounded.Groups, true, CameraMode.PHOTO, "Switch to Front Wide for Group Selfie"),
        MoreGridItem("Dual Capture", Icons.Rounded.ViewCarousel, false, null, "Moto G31 Helio G85 single-stream mode"),
        MoreGridItem("Timelapse", Icons.Rounded.Timelapse, true, CameraMode.VIDEO, "Timelapse queued for Phase 2"),
        MoreGridItem("HW Diagnostics", Icons.Rounded.Build, true, null, "Opening Moto G31 Camera2 Diagnostics")
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MotoMoreBackdrop)
    ) {
        // Top-right Help & Feedback/Diagnostics icons matching Moto More screen
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { onShowMessage("Lumina Cam Phase 1 • Moto G31 ZEISS Build") }) {
                Icon(Icons.Rounded.HelpOutline, contentDescription = "Help", tint = Color.White)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Feedback, contentDescription = "Diagnostics", tint = Color.White)
            }
        }

        // 3x3 Moto-style centered Grid
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            items.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    rowItems.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = item.enabled) {
                                    if (item.title == "HW Diagnostics") {
                                        onOpenSettings()
                                    } else {
                                        item.targetMode?.let { onSelectMode(it) }
                                        item.infoMessage?.let { onShowMessage(it) }
                                    }
                                }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = if (item.enabled) Color.White else Color(0x55FFFFFF),
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = item.title,
                                color = if (item.enabled) Color.White else Color(0x55FFFFFF),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

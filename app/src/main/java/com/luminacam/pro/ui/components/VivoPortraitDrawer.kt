package com.luminacam.pro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.luminacam.pro.model.*
import com.luminacam.pro.ui.theme.*
import java.util.Locale

@Composable
fun VivoPortraitPanel(
    config: PortraitConfig,
    activeTab: PortraitPanelTab,
    waitLockEnabled: Boolean,
    onSelectFocalLength: (FocalLengthPreset) -> Unit,
    onToggleTab: (PortraitPanelTab) -> Unit,
    onSelectBokehLens: (ZeissBokehLens) -> Unit,
    onChangeAperture: (Float) -> Unit,
    onToggleCineFlare: () -> Unit,
    onSelectColorStyle: (VivoColorStyle) -> Unit,
    onToggleRawLighting: () -> Unit,
    onChangeShadowTone: (Float) -> Unit,
    onSelectAuraFill: (AuraFillMode) -> Unit,
    onChangeRetouch: (Int) -> Unit,
    onToggleWaitLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Expandable Vivo X200/X300 sub-panel
        if (activeTab != PortraitPanelTab.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xD9161712))
                    .border(1.dp, Color(0x40C5CD72), RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                when (activeTab) {
                    PortraitPanelTab.APERTURE -> ApertureAndZeissSection(
                        config = config,
                        onSelectBokehLens = onSelectBokehLens,
                        onChangeAperture = onChangeAperture,
                        onToggleCineFlare = onToggleCineFlare
                    )
                    PortraitPanelTab.STYLE -> VivoStyleSection(
                        selected = config.colorStyle,
                        onSelect = onSelectColorStyle
                    )
                    PortraitPanelTab.LIGHT -> LightingSection(
                        config = config,
                        onToggleRawLighting = onToggleRawLighting,
                        onChangeShadowTone = onChangeShadowTone,
                        onSelectAuraFill = onSelectAuraFill
                    )
                    PortraitPanelTab.RETOUCH -> RetouchSection(
                        strength = config.retouchStrength,
                        onChange = onChangeRetouch
                    )
                    PortraitPanelTab.NONE -> Unit
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Top Quick Pills: 23mm | 35mm | 50mm | 85mm | 100mm
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x99161712))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FocalLengthPreset.entries.forEach { preset ->
                val selected = config.focalLength == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selected) MotoOlivePill else Color.Transparent)
                        .clickable { onSelectFocalLength(preset) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = preset.mmLabel,
                        color = if (selected) MotoOlivePillText else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 5 Circular Vivo-style Action Icons with Olive-Gold Active Ring
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PortraitCircleButton(
                label = "f/${String.format(Locale.US, "%.1f", config.apertureFStop)}",
                icon = Icons.Rounded.Camera,
                active = activeTab == PortraitPanelTab.APERTURE,
                onClick = { onToggleTab(PortraitPanelTab.APERTURE) }
            )
            PortraitCircleButton(
                label = "Style",
                icon = Icons.Rounded.ColorLens,
                active = activeTab == PortraitPanelTab.STYLE || config.colorStyle != VivoColorStyle.ZEISS_NATURAL,
                onClick = { onToggleTab(PortraitPanelTab.STYLE) }
            )
            PortraitCircleButton(
                label = "Light",
                icon = Icons.Rounded.WbSunny,
                active = activeTab == PortraitPanelTab.LIGHT || config.rawLighting,
                onClick = { onToggleTab(PortraitPanelTab.LIGHT) }
            )
            PortraitCircleButton(
                label = "Retouch",
                icon = Icons.Rounded.FaceRetouchingNatural,
                active = activeTab == PortraitPanelTab.RETOUCH || config.retouchStrength > 0,
                onClick = { onToggleTab(PortraitPanelTab.RETOUCH) }
            )
            PortraitCircleButton(
                label = if (waitLockEnabled) "1-Shot" else "Fast",
                icon = if (waitLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                active = waitLockEnabled,
                onClick = onToggleWaitLock
            )
        }
    }
}

@Composable
private fun PortraitCircleButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xCC2B2D24) else Color(0x88161712))
                .border(
                    width = if (active) 1.5.dp else 1.dp,
                    color = if (active) MotoOlivePill else Color(0x55FFFFFF),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MotoOlivePill else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) MotoOlivePill else Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ApertureAndZeissSection(
    config: PortraitConfig,
    onSelectBokehLens: (ZeissBokehLens) -> Unit,
    onChangeAperture: (Float) -> Unit,
    onToggleCineFlare: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Aperture  f/${String.format(Locale.US, "%.2f", config.apertureFStop)}",
                color = MotoOlivePill,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            // Cine-Flare On-Screen Toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (config.cineFlareEnabled) ZeissBlueAccent.copy(alpha = 0.25f) else MotoSurfaceElevated)
                    .border(
                        1.dp,
                        if (config.cineFlareEnabled) ZeissBlueAccent else Color.Transparent,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onToggleCineFlare() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flare,
                    contentDescription = "Cine-Flare",
                    tint = if (config.cineFlareEnabled) ZeissBlueAccent else Color.LightGray,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (config.cineFlareEnabled) "Cine-Flare ON" else "Cine-Flare",
                    color = if (config.cineFlareEnabled) ZeissBlueAccent else Color.LightGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Slider(
            value = config.apertureFStop,
            onValueChange = onChangeAperture,
            valueRange = 0.95f..16.0f,
            colors = SliderDefaults.colors(
                thumbColor = MotoOlivePill,
                activeTrackColor = MotoOlivePill,
                inactiveTrackColor = Color(0x44FFFFFF)
            ),
            modifier = Modifier.height(26.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ZeissBokehLens.entries.forEach { lens ->
                val isSelected = config.bokehLens == lens
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) MotoOlivePill else MotoSurfaceElevated)
                        .clickable { onSelectBokehLens(lens) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = lens.title,
                        color = if (isSelected) MotoOlivePillText else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = lens.subtitle,
                        color = if (isSelected) MotoOlivePillText.copy(alpha = 0.8f) else MotoSubtitleGray,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun VivoStyleSection(
    selected: VivoColorStyle,
    onSelect: (VivoColorStyle) -> Unit
) {
    val groups = listOf("ZEISS", "X300", "X200", "Festive", "Seasons")
    var selectedGroup by remember { mutableStateOf(selected.group) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            groups.forEach { grp ->
                val active = selectedGroup == grp
                Text(
                    text = grp,
                    color = if (active) MotoOlivePill else MotoSubtitleGray,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color(0x33C5CD72) else Color.Transparent)
                        .clickable { selectedGroup = grp }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VivoColorStyle.entries.filter { it.group == selectedGroup }.forEach { style ->
                val isSelected = style == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) MotoOlivePill else MotoSurfaceElevated)
                        .clickable { onSelect(style) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = style.title,
                        color = if (isSelected) MotoOlivePillText else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun LightingSection(
    config: PortraitConfig,
    onToggleRawLighting: () -> Unit,
    onChangeShadowTone: (Float) -> Unit,
    onSelectAuraFill: (AuraFillMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("RAW Lighting (X300 Pro)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Natural DSLR softness, zero oversharpening", color = MotoSubtitleGray, fontSize = 10.sp)
            }
            Switch(
                checked = config.rawLighting,
                onCheckedChange = { onToggleRawLighting() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MotoOlivePillText,
                    checkedTrackColor = MotoOlivePill
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Shadow Tone", color = MotoOlivePill, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Slider(
                value = config.shadowTone,
                onValueChange = onChangeShadowTone,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = MotoOlivePill,
                    activeTrackColor = MotoOlivePill
                ),
                modifier = Modifier.weight(1f).height(24.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AuraFillMode.entries.forEach { aura ->
                val active = config.auraFill == aura
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) MotoOlivePill else MotoSurfaceElevated)
                        .clickable { onSelectAuraFill(aura) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = aura.label,
                        color = if (active) MotoOlivePillText else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun RetouchSection(
    strength: Int,
    onChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Natural Skin Retouch (Zero-Additive)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                text = if (strength == 0) "OFF" else "$strength%",
                color = MotoOlivePill,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = strength.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MotoOlivePill,
                activeTrackColor = MotoOlivePill
            ),
            modifier = Modifier.height(24.dp)
        )
    }
}

package com.example.ui.components

import android.animation.ValueAnimator
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DataSourceMode
import com.example.ui.theme.SpecialistTriad
import com.example.ui.theme.TactixAnalytics
import com.example.ui.theme.TactixMarket
import com.example.ui.theme.TactixOutline
import com.example.ui.theme.TactixPrimary
import com.example.ui.theme.TactixPrimaryContainer
import com.example.ui.theme.TactixSecondary
import com.example.ui.theme.TactixSurface
import com.example.ui.theme.TactixSurfaceVariant
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning
import com.example.ui.theme.U7Background
import com.example.ui.theme.U7Cyan
import com.example.ui.theme.U7Gold
import com.example.ui.theme.U7Purple
import com.example.ui.theme.U7Surface
import com.example.ui.theme.U7SurfaceGlass
import com.example.ui.theme.U7_NEBULA_INTENSITY

@Composable
fun rememberReducedMotion(): Boolean = remember {
    runCatching { !ValueAnimator.areAnimatorsEnabled() }.getOrDefault(false)
}

@Composable
fun NebulaAmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(U7Background)
            .background(
                Brush.radialGradient(
                    colors = listOf(U7Cyan.copy(alpha = 0.14f * U7_NEBULA_INTENSITY), Color.Transparent),
                    center = Offset(120f, 80f),
                    radius = 780f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(U7Purple.copy(alpha = 0.16f * U7_NEBULA_INTENSITY), Color.Transparent),
                    center = Offset(980f, 420f),
                    radius = 860f
                )
            )
    ) {
        content()
    }
}

/**
 * E08-R3 Cinematic Environment Layer: subtle unbranded real-world football backdrop
 * beneath a high-contrast #060B14 vertical scrim (>= 4.5:1 WCAG AA readability) and
 * restrained U7S_03 cyan / U7S_01 purple accents. Static by default (reduced-motion safe).
 */
@Composable
fun CinematicEnvironmentBackdrop(
    @DrawableRes backdropResId: Int,
    backdropAlpha: Float = 0.42f,
    topScrimAlpha: Float = 0.54f,
    bottomScrimAlpha: Float = 0.96f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(U7Background)
    ) {
        Image(
            painter = painterResource(id = backdropResId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(backdropAlpha)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to U7Background.copy(alpha = topScrimAlpha),
                            0.36f to U7Background.copy(alpha = 0.80f),
                            0.72f to U7Background.copy(alpha = 0.92f),
                            1.0f to U7Background.copy(alpha = bottomScrimAlpha)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(U7Cyan.copy(alpha = 0.14f * U7_NEBULA_INTENSITY), Color.Transparent),
                        center = Offset(120f, 80f),
                        radius = 780f
                    )
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(U7Purple.copy(alpha = 0.14f * U7_NEBULA_INTENSITY), Color.Transparent),
                        center = Offset(980f, 420f),
                        radius = 840f
                    )
                )
        )
        content()
    }
}

/**
 * Original, license-free geometric player card badge (no real club crests, sponsors, or portraits).
 * Visual tier border is purely derived from effectiveOvr.
 */
@Composable
fun LicenseFreePlayerCrest(
    position: String,
    effectiveOvr: Int,
    rankLevel: Int,
    modifier: Modifier = Modifier
) {
    val tierColor = when {
        effectiveOvr >= 105 -> U7Gold
        effectiveOvr >= 100 -> U7Purple
        effectiveOvr >= 95 -> U7Cyan
        else -> TactixSecondary
    }
    Box(
        modifier = modifier
            .size(width = 58.dp, height = 68.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shield = Path().apply {
                moveTo(w * 0.50f, 2f)
                lineTo(w - 3f, h * 0.16f)
                lineTo(w - 3f, h * 0.64f)
                lineTo(w * 0.50f, h - 2f)
                lineTo(3f, h * 0.64f)
                lineTo(3f, h * 0.16f)
                close()
            }
            drawPath(
                path = shield,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        tierColor.copy(alpha = 0.28f),
                        U7Surface.copy(alpha = 0.96f),
                        U7Background
                    )
                )
            )
            drawPath(
                path = shield,
                color = tierColor.copy(alpha = 0.85f),
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Subtle inner geometric chevron
            val chevron = Path().apply {
                moveTo(w * 0.24f, h * 0.72f)
                lineTo(w * 0.50f, h * 0.83f)
                lineTo(w * 0.76f, h * 0.72f)
            }
            drawPath(
                path = chevron,
                color = tierColor.copy(alpha = 0.45f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            Text(
                text = "$effectiveOvr",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFF8FAFC),
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = position,
                style = MaterialTheme.typography.labelSmall,
                color = tierColor,
                fontWeight = FontWeight.Bold
            )
            if (rankLevel > 0) {
                Text(
                    text = "R$rankLevel",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}

@Composable
fun SpecialistTriadBadge(
    triad: SpecialistTriad,
    modifier: Modifier = Modifier
) {
    val icon = when (triad) {
        SpecialistTriad.KICK -> Icons.Filled.AutoAwesome
        SpecialistTriad.VISION -> Icons.Filled.Videocam
        SpecialistTriad.SCOUT -> Icons.Filled.Radar
        SpecialistTriad.DATA_SCIENCE -> Icons.Filled.Analytics
        SpecialistTriad.QUANTUM -> Icons.Filled.Hub
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = U7SurfaceGlass,
        border = BorderStroke(1.dp, triad.primary.copy(alpha = 0.50f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Unique geometric shape marker (non-color accessibility cue)
            Canvas(modifier = Modifier.size(10.dp)) {
                val w = size.width
                val h = size.height
                when (triad.shapeKind) {
                    "circle_ring" -> drawCircle(triad.secondary, radius = w * 0.42f, style = Stroke(width = 2.dp.toPx()))
                    "diamond" -> {
                        val p = Path().apply {
                            moveTo(w / 2f, 0f); lineTo(w, h / 2f); lineTo(w / 2f, h); lineTo(0f, h / 2f); close()
                        }
                        drawPath(p, triad.secondary)
                    }
                    "triangle" -> {
                        val p = Path().apply {
                            moveTo(w / 2f, 0f); lineTo(w, h); lineTo(0f, h); close()
                        }
                        drawPath(p, triad.secondary)
                    }
                    "hexagon" -> {
                        val p = Path().apply {
                            moveTo(w * 0.25f, 0f); lineTo(w * 0.75f, 0f); lineTo(w, h * 0.5f)
                            lineTo(w * 0.75f, h); lineTo(w * 0.25f, h); lineTo(0f, h * 0.5f); close()
                        }
                        drawPath(p, triad.secondary)
                    }
                    else -> drawRoundRect(triad.secondary, topLeft = Offset.Zero, size = Size(w, h), cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()))
                }
            }
            Icon(
                imageVector = icon,
                contentDescription = triad.labelDe,
                tint = triad.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = triad.labelDe,
                style = MaterialTheme.typography.labelSmall,
                color = triad.textSafeTint,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun TactixCard(
    modifier: Modifier = Modifier,
    borderColor: Color = TactixOutline,
    backgroundColor: Color = U7SurfaceGlass,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val baseModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Surface(
        modifier = baseModifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    accent: Color = TactixPrimary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun VerificationBadge(status: String, modifier: Modifier = Modifier) {
    val color = when (status.uppercase()) {
        "VERIFIED", "VERIFIZIERT" -> TactixPrimary
        "MANUAL", "MANUELL" -> TactixSecondary
        "IMPORTED", "IMPORTIERT" -> TactixAnalytics
        "DEMO" -> TactixMarket
        "NOT_PROVEN", "INFERRED", "ABGELEITET" -> TactixWarning
        else -> TactixTextSecondary
    }
    StatusBadge(label = status.uppercase(), accent = color, modifier = modifier)
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    subLabel: String,
    accent: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    TactixCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.30f),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TactixTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.bodySmall,
                color = TactixTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    badge: String? = null,
    badgeColor: Color = TactixMarket,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                StatusBadge(label = badge, accent = badgeColor)
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = TactixPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Zurück",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    StatusBadge(label = badge, accent = TactixMarket)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TactixTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun ConfidenceMeter(
    label: String,
    confidence: Float,
    accent: Color = TactixPrimary,
    modifier: Modifier = Modifier
) {
    val pct = (confidence * 100).toInt().coerceIn(0, 100)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
            Text(text = "$pct%", style = MaterialTheme.typography.labelSmall, color = accent)
        }
        LinearProgressIndicator(
            progress = { confidence.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = accent,
            trackColor = TactixSurfaceVariant
        )
    }
}

@Composable
fun QuickRouteChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = TactixSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CloudStatusChip(
    signedIn: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag("cloud_sync_chip"),
        shape = RoundedCornerShape(24.dp),
        color = if (signedIn) TactixPrimaryContainer else TactixSurfaceVariant,
        border = BorderStroke(1.dp, if (signedIn) TactixPrimary.copy(alpha = 0.6f) else TactixOutline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (signedIn) TactixPrimary else TactixMarket)
            )
            Icon(
                imageVector = if (signedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                contentDescription = if (signedIn) "Cloud Sync aktiv" else "Offline lokal",
                tint = if (signedIn) TactixPrimary else TactixTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (signedIn) "Sync" else "Lokal",
                style = MaterialTheme.typography.labelSmall,
                color = if (signedIn) TactixPrimary else TactixTextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DataModeSwitcher(
    activeMode: DataSourceMode,
    onSelectMode: (DataSourceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DataSourceMode.entries.forEach { mode ->
            val selected = mode == activeMode
            val accent = when (mode) {
                DataSourceMode.DEMO -> TactixMarket
                DataSourceMode.OFFLINE -> TactixSecondary
                DataSourceMode.LIVE -> TactixPrimary
            }
            FilterChip(
                selected = selected,
                onClick = { onSelectMode(mode) },
                label = {
                    Text(
                        text = mode.labelDe,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.20f),
                    selectedLabelColor = accent
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = TactixOutline,
                    selectedBorderColor = accent.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("data_mode_${mode.code.lowercase()}")
            )
        }
    }
}


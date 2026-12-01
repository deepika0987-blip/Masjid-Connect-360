package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.model.ActivityLogEntry
import com.example.model.MasjidBranch
import com.example.ui.theme.*

@Composable
fun DemoPrototypeBanner(modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Gold100,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Gold500.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Prototype notice",
                tint = Gold600,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.demoModeBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Emerald900
                )
                Text(
                    text = strings.phase1Note,
                    style = MaterialTheme.typography.bodySmall,
                    color = Emerald800
                )
            }
        }
    }
}

@Composable
fun LanguagePillRow(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppLanguage.entries.forEach { lang ->
            val selected = lang == selectedLanguage
            FilterChip(
                selected = selected,
                onClick = { onSelectLanguage(lang) },
                label = {
                    Text(
                        text = lang.nativeName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Emerald800,
                    selectedLabelColor = PureWhite,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("lang_chip_${lang.code}")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnglishArabicToggleBar(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "en_ar_toggle"
) {
    val strings = LocalAppStrings.current
    val isArabic = selectedLanguage == AppLanguage.ARABIC
    val isEnglish = selectedLanguage == AppLanguage.ENGLISH

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.languageToggleLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = if (selectedLanguage.isRtl) Gold100 else Emerald50,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (selectedLanguage.isRtl) Gold500 else Emerald700.copy(alpha = 0.4f)
                )
            ) {
                Text(
                    text = if (selectedLanguage.isRtl) "RTL" else "LTR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedLanguage.isRtl) Gold600 else Emerald800,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_row")
        ) {
            SegmentedButton(
                selected = isEnglish,
                onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = Emerald800,
                    activeContentColor = PureWhite
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("${testTagPrefix}_en")
            ) {
                Text(
                    text = "English (LTR)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (isEnglish) FontWeight.Bold else FontWeight.Medium
                )
            }
            SegmentedButton(
                selected = isArabic,
                onClick = { onSelectLanguage(AppLanguage.ARABIC) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = Emerald800,
                    activeContentColor = PureWhite
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("${testTagPrefix}_ar")
            ) {
                Text(
                    text = "العربية (RTL)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (isArabic) FontWeight.Bold else FontWeight.Medium
                )
            }
        }

        Text(
            text = if (selectedLanguage.isRtl) strings.rtlModeActiveLabel else strings.ltrModeActiveLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TopBarLanguageToggleButton(
    selectedLanguage: AppLanguage,
    onToggleEnglishArabic: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "topbar_en_ar_toggle"
) {
    val strings = LocalAppStrings.current
    val nextLabel = if (selectedLanguage == AppLanguage.ARABIC) {
        strings.switchToEnglishShort
    } else {
        strings.switchToArabicShort
    }
    TextButton(
        onClick = onToggleEnglishArabic,
        colors = ButtonDefaults.textButtonColors(contentColor = PureWhite),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Surface(
            color = Gold500.copy(alpha = 0.24f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, Gold300.copy(alpha = 0.85f))
        ) {
            Text(
                text = nextLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Gold300,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun EmeraldGradientHeaderCard(
    title: String,
    subtitle: String,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Emerald900, Emerald800, Emerald700)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Emerald100
                        )
                    }
                    if (badgeText != null) {
                        Surface(
                            color = Gold500.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Gold300.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold300,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = Gold500.copy(alpha = 0.35f), thickness = 1.dp)
                content()
            }
        }
    }
}

@Composable
fun KpiMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

enum class BadgeTone { APPROVED, PENDING, REJECTED, INFO }

@Composable
fun StatusBadge(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (tone) {
        BadgeTone.APPROVED -> Triple(StatusApprovedBg, StatusApproved, Icons.Default.CheckCircle)
        BadgeTone.PENDING -> Triple(StatusPendingBg, StatusPending, Icons.Default.Pending)
        BadgeTone.REJECTED -> Triple(StatusRejectedBg, StatusRejected, Icons.Default.ErrorOutline)
        BadgeTone.INFO -> Triple(StatusInfoBg, StatusInfo, Icons.Default.Info)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BranchSelectorStrip(
    masjids: List<MasjidBranch>,
    selectedBranchId: String,
    canSwitchBranches: Boolean,
    onSelectBranch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = masjids.firstOrNull { it.masjidId == selectedBranchId } ?: masjids.firstOrNull()
    if (!canSwitchBranches && active != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "Assigned Branch",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "${active.name} (${active.masjidId})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${active.city}, ${active.district}, ${active.state}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            masjids.forEach { branch ->
                val selected = branch.masjidId == selectedBranchId
                FilterChip(
                    selected = selected,
                    onClick = { onSelectBranch(branch.masjidId) },
                    label = {
                        Column {
                            Text(branch.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            Text(branch.masjidId, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("branch_chip_${branch.masjidId}")
                )
            }
        }
    }
}

@Composable
fun DigitalSignaturePad(
    hasDrawnSignature: Boolean,
    onSignatureChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var paths by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    LaunchedEffect(hasDrawnSignature) {
        if (!hasDrawnSignature) {
            paths = emptyList()
            currentStroke = emptyList()
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.digitalSignatureTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = {
                    paths = emptyList()
                    currentStroke = emptyList()
                    onSignatureChanged(false)
                },
                modifier = Modifier.testTag("clear_signature_button")
            ) {
                Text(strings.clearSignature)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PureWhite)
                .border(1.5.dp, Emerald800.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            currentStroke = listOf(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentStroke = currentStroke + change.position
                            onSignatureChanged(true)
                        },
                        onDragEnd = {
                            if (currentStroke.isNotEmpty()) {
                                paths = paths + listOf(currentStroke)
                                currentStroke = emptyList()
                            }
                        }
                    )
                }
                .testTag("signature_canvas")
        ) {
            if (paths.isEmpty() && currentStroke.isEmpty()) {
                Text(
                    text = "Draw authorized signature here",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryLight.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val allStrokes = paths + if (currentStroke.isNotEmpty()) listOf(currentStroke) else emptyList()
                allStrokes.forEach { stroke ->
                    if (stroke.size >= 2) {
                        val path = Path().apply {
                            moveTo(stroke.first().x, stroke.first().y)
                            stroke.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
                        }
                        drawPath(
                            path = path,
                            color = Emerald900,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }

        Text(
            text = strings.signatureDisclaimer,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AuditLogCard(entry: ActivityLogEntry, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = "Activity log",
                tint = Gold600,
                modifier = Modifier.padding(top = 2.dp).size(18.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.action.replace("_", " "),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = entry.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = entry.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${entry.actorName} (${entry.actorRole}) • Ref: ${entry.targetId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SectionTitleRow(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

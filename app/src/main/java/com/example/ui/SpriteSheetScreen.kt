package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.sprites.SpriteAtlas
import com.example.game.sprites.SpriteCategory
import com.example.game.sprites.SpriteFaction
import com.example.game.sprites.UnitSpriteId
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate
import kotlin.math.roundToInt

/**
 * Unit Sprite Sheet Preview Page displaying all 54 original locked silhouettes + 9 base buildings:
 * UNSC (19: Space 6, Air 4, Ground 4, Infantry 5) + Base (9) + Passive (27) + Flood (8).
 * Includes Labels ON/OFF toggle for pure silhouette recognition testing,
 * 1x/2x/3x pixel zoom, and Infestation Overlay preview on passive buildings/vehicles.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpriteSheetScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterKey by remember { mutableStateOf("ALL") }
    var showLabels by remember { mutableStateOf(true) }
    var showInfestedPreview by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableIntStateOf(1) }

    val allSprites = remember { UnitSpriteId.entries.toList() }
    val categoriesToShow = remember(filterKey) {
        SpriteCategory.entries.filter { cat ->
            val items = allSprites.filter { it.category == cat }
            items.isNotEmpty() && when (filterKey) {
                "UNSC" -> items.first().faction == SpriteFaction.UNSC && cat != SpriteCategory.UNSC_BASE
                "BASE" -> cat == SpriteCategory.UNSC_BASE
                "PASSIVE" -> items.first().faction == SpriteFaction.PASSIVE
                "FLOOD" -> items.first().faction == SpriteFaction.FLOOD
                else -> true
            }
        }
    }

    val unscCount = remember { allSprites.count { it.faction == SpriteFaction.UNSC && it.category != SpriteCategory.UNSC_BASE } }
    val baseCount = remember { allSprites.count { it.category == SpriteCategory.UNSC_BASE } }
    val passiveCount = remember { allSprites.count { it.faction == SpriteFaction.PASSIVE } }
    val floodCount = remember { allSprites.count { it.faction == SpriteFaction.FLOOD } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidSlate)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header bar
        Surface(
            color = PanelDark,
            modifier = Modifier.fillMaxWidth().border(0.5.dp, PanelBorder),
        ) {
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("sprite_back_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column {
                            Text(
                                text = "SPRITE SHEET PREVIEW",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Roster 54 (CDF $unscCount · Passive $passiveCount · Paratelevore $floodCount) + Base [2A] $baseCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = UnscOliveBright,
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { showLabels = !showLabels },
                            modifier = Modifier.testTag("toggle_labels_button"),
                        ) {
                            Icon(
                                if (showLabels) Icons.Filled.Label else Icons.Filled.LabelOff,
                                contentDescription = stringResource(R.string.cd_toggle_labels),
                                tint = if (showLabels) UnscOliveBright else AlertAmber,
                            )
                        }
                        IconButton(
                            onClick = { showInfestedPreview = !showInfestedPreview },
                            modifier = Modifier.testTag("toggle_infest_preview_button"),
                        ) {
                            Icon(
                                Icons.Filled.BugReport,
                                contentDescription = stringResource(R.string.cd_toggle_infest),
                                tint = if (showInfestedPreview) FloodToxic else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Filter + zoom strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = filterKey == "ALL",
                        onClick = { filterKey = "ALL" },
                        label = { Text("All (${allSprites.size})", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = filterKey == "UNSC",
                        onClick = { filterKey = "UNSC" },
                        label = { Text("CDF ($unscCount)", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = filterKey == "BASE",
                        onClick = { filterKey = "BASE" },
                        label = { Text("Base [2A] ($baseCount)", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = filterKey == "PASSIVE",
                        onClick = { filterKey = "PASSIVE" },
                        label = { Text("Passive ($passiveCount)", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = filterKey == "FLOOD",
                        onClick = { filterKey = "FLOOD" },
                        label = { Text("Paratelevore ($floodCount)", style = MaterialTheme.typography.labelSmall) },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    listOf(1, 2, 3).forEach { scale ->
                        FilterChip(
                            selected = zoomScale == scale,
                            onClick = { zoomScale = scale },
                            label = { Text("${scale}x", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("sprite_zoom_${scale}x"),
                        )
                    }
                }
            }
        }

        // Scrollable categorized sprite gallery
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Spacer(modifier = Modifier.height(6.dp)) }

            for (cat in categoriesToShow) {
                val items = allSprites.filter { it.category == cat }
                val catAccent = when (items.first().faction) {
                    SpriteFaction.UNSC -> UnscOliveBright
                    SpriteFaction.PASSIVE -> PassiveBlue
                    SpriteFaction.FLOOD -> FloodToxic
                }
                item(key = cat.name) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.width(4.dp).height(16.dp).background(catAccent))
                            Text(
                                text = "${cat.label.uppercase()} (${items.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = catAccent,
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items.forEach { sprite ->
                                SpritePreviewCard(
                                    sprite = sprite,
                                    zoomScale = zoomScale,
                                    showLabel = showLabels,
                                    showInfested = showInfestedPreview && sprite.canBeInfestedOverlay,
                                    accent = catAccent,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (showLabels) {
                        "Tip: Toggle labels OFF (tag icon) to test silhouette identification without names."
                    } else {
                        "Pure Silhouette Test Mode active — labels hidden."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun SpritePreviewCard(
    sprite: UnitSpriteId,
    zoomScale: Int,
    showLabel: Boolean,
    showInfested: Boolean,
    accent: Color,
) {
    val bmp = remember(sprite, showInfested) {
        if (showInfested) SpriteAtlas.getInfested(sprite, stage = 2) else SpriteAtlas.get(sprite)
    }

    // True pixel-scaled display size (approx 1dp per logical game pixel * zoom)
    val canvasW = (sprite.widthPx * zoomScale).coerceAtLeast(36).dp
    val canvasH = (sprite.heightPx * zoomScale).coerceAtLeast(36).dp

    Surface(
        color = Color(0xFF232B21),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .border(
                width = if (sprite.slice1Playable) 1.dp else 0.7.dp,
                color = if (sprite.slice1Playable) accent.copy(alpha = 0.75f) else PanelBorder,
                shape = MaterialTheme.shapes.small,
            ),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(width = canvasW, height = canvasH)
                    .background(Color(0xFF1A2018)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val drawW = (sprite.widthPx * zoomScale * density).roundToInt()
                        .coerceAtMost(size.width.roundToInt())
                    val drawH = (sprite.heightPx * zoomScale * density).roundToInt()
                        .coerceAtMost(size.height.roundToInt())
                    val ox = ((size.width - drawW) * 0.5f).roundToInt()
                    val oy = ((size.height - drawH) * 0.5f).roundToInt()
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(ox, oy),
                        dstSize = IntSize(drawW, drawH),
                        filterQuality = FilterQuality.None,
                    )
                }
            }

            if (showLabel) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = sprite.displayName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${sprite.widthPx}×${sprite.heightPx}" + if (sprite.slice1Playable) " • LIVE" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sprite.slice1Playable) UnscOliveBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

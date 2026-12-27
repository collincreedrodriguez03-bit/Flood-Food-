package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.sim.BuildingType
import com.example.game.sim.BuildInfo
import com.example.game.sim.PlaceholderTuning
import com.example.game.sim.UnitCatalog
import com.example.game.sprites.SpriteAtlas
import com.example.game.sprites.SpriteCategory
import com.example.game.sprites.SpriteFaction
import com.example.game.sprites.UnitSpriteId
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate
import kotlin.math.roundToInt

/**
 * Pure helper for Build 1.0.8 Bug 36 tests: computes an aspect-preserving,
 * centered, uncropped draw rect inside a thumbnail box.
 */
data class ThumbnailFit(
    val offsetX: Int,
    val offsetY: Int,
    val width: Int,
    val height: Int,
)

fun computeThumbnailFit(
    spriteWidth: Int,
    spriteHeight: Int,
    boxWidth: Float,
    boxHeight: Float,
    innerPadding: Float = 0f,
): ThumbnailFit {
    val safeSw = spriteWidth.coerceAtLeast(1).toFloat()
    val safeSh = spriteHeight.coerceAtLeast(1).toFloat()
    val availW = (boxWidth - innerPadding * 2f).coerceAtLeast(1f)
    val availH = (boxHeight - innerPadding * 2f).coerceAtLeast(1f)
    val scale = minOf(availW / safeSw, availH / safeSh)
    val dw = (safeSw * scale).roundToInt().coerceAtLeast(1).coerceAtMost(availW.roundToInt().coerceAtLeast(1))
    val dh = (safeSh * scale).roundToInt().coerceAtLeast(1).coerceAtMost(availH.roundToInt().coerceAtLeast(1))
    val ox = ((boxWidth - dw) * 0.5f).roundToInt()
    val oy = ((boxHeight - dh) * 0.5f).roundToInt()
    return ThumbnailFit(offsetX = ox, offsetY = oy, width = dw, height = dh)
}

/**
 * How to Play reference screen covering all LOCKED, PROPOSED, PLACEHOLDER, and OPEN rules.
 */
@Composable
fun HowToPlayScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidSlate),
    ) {
        RefHeader(
            title = "HOW TO PLAY · ${BuildInfo.uppercaseVersion}",
            subtitle = "PARATELEVORE · Controls, Rules & Status Tags",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GuideCard("CONTROLS & CAMERA [LOCKED]", UnscOliveBright, listOf(
                    "Tap friendly unit or building to select. Use Army / Civs buttons or Box mode to drag-select groups.",
                    "Tap open ground to Move, Paratelevore to Attack, Passive Colony to Claim, or Player Building (with Civs selected) to Staff.",
                    "Pinch-zoom or use right-side + / - / Reset buttons. Tap the Minimap or HQ / Colony / Nest icons to jump.",
                    "BUILD opens ghost placement for HQ, Habitat, Mine, Reactor, Barracks, Vehicle Factory, Airpad, Turret, and Wall.",
                ))
            }
            item {
                GuideCard("BASE, ECONOMY & PACING [PLACEHOLDER]", AlertAmber, listOf(
                    "Resource roles: Supply builds structures & basic units (Rifle Squad, Gun Buggy, Attack VTOL = 0 Cr). Credit [PH] is for elites, special units & HQ only (HQ = 80 Cr). Civilians provide galaxy cap & auto-staff.",
                    "Local Power is Used/Cap only (never negative). Placement stops if over cap (NEED REACTOR +X). Over-cap pauses lowest priority only: Airpad > Vehicle Factory > Barracks > Mine.",
                    "Habitat cap (paired diminishing, galaxy-wide, base 6): +7, +7, +6, +6, +5, +5, then +4 onward (totals: 13, 20, 26, 32, 37, 42, 46, 50).",
                    "Civilian spawn [PH]: 45s base, −3s per Habitat, minimum 20s. Civilians auto-staff local buildings (tap − unassigns with 30s HOLD & keeps AUTO ON; hold − sets AUTO OFF; manual move gives 30s HOLD).",
                    "Demolish: Select any player building → DEMOLISH → CONFIRM. Refunds 50% Supply [PH] (and 50% Credit [PH] only if it cost Credit). Staff become idle local civilians; only HQ cannot be demolished.",
                    "Elite unlocks [PH]: Armored Trooper (cap 2), Combat Exosuit (cap 4), Heavy Gunship (cap 2) unlock at Hive discovered OR 8:00 elapsed.",
                ))
            }
            item {
                GuideCard("PARATELEVORE HORROR RULES [LOCKED]", FloodToxic, listOf(
                    "Starting Paratelevore Mass is ALWAYS 0. Waves launch ONLY from Mass gained via consumption or successful Paratelevore attacks.",
                    "NO wave timer, NO wave-number term, NO idle-tick spread.",
                    "Evolved Forms shape-shift dynamically, and appear ONLY after Hive / Coordinated Mass — never as starting Nest guards.",
                    "The Paratelevore eats civilians, passive vehicles, and buildings while preserving infested silhouettes under biomass tendrils.",
                ))
            }
            item {
                GuideCard("PLANET BOX ARENA & WRAPPED SPACE [LOCKED]", PassiveBlue, listOf(
                    "Planet / Feeding Ring surface maps are bounded BOX ARENAS with visible walls — units, camera, and orders stop at boundaries (NO planet wrap).",
                    "Wrapped map applies ONLY to the 4-world Space layer: Frozen Planet, Desert Planet, Jungle Planet (start), and The Feeding Ring (starts NOT consumed).",
                    "Space View is ALWAYS viewable regardless of having space vehicles. Controlling ships requires building fleet at Airpad.",
                    "Ship travel / landing uses a 2-second fade transition. Tap the GLB/LOC HUD pills or infestation meter anytime for a live breakdown.",
                ))
            }
            item {
                GuideCard("INFESTATION METRICS EXPLAINED", FloodToxic, listOf(
                    "GLOBAL % (GLB): Average infestation across all 4 worlds (starts 0% before The Paratelevore consumes passives; rises strictly from real consumption/infestation).",
                    "LOCAL % (LOC): Converted/infested/consumed passive assets inside the currently viewed sector only (Jungle starts 0%).",
                    "WORLD % (Space card): Infestation of the selected destination in Space (hidden/unscanned worlds stay masked until scouted or detected).",
                    "PARATELEVORE MASS: Earned strictly from consumption & successful Paratelevore attacks. Launches a wave at 30/30 — never advances from time.",
                    "STAGE THIRD: Global escalation tier driven by Global %: 0–33% Feral · 34–66% Hive / Pods · 67–100% Paratelevore World.",
                ))
            }
            item {
                GuideCard("WIN / LOSE CONDITIONS", UnscOliveBright, listOf(
                    "WIN [LOCKED]: Destroy ALL Paratelevore bodies AND ALL Paratelevore nests/destinations across planet and Space.",
                    "LOSE [PROPOSED]: Defeat only when no HQ/location or valid rebuild path remains (never on 0 Rifle Squads/Civs alone).",
                    "STATUS LEGEND: LOCKED = mandatory rule · PROPOSED = candidate pending sign-off · PLACEHOLDER = tunable value · OPEN = awaiting final PDF/playtest.",
                ))
            }
        }
    }
}

/**
 * Unit Index covering all 54 locked roster sprites + 9 base buildings:
 * - Fixed-size 68dp clipped thumbnail box with aspect-preserved centered full sprites (no crop, crisp pixels).
 * - Fixed 84dp opaque row height preventing overlap/ghosting during fast scrolling.
 * - Non-overlapping name, role/size badge, and stats rows.
 * - All 5 filter chips (All, UNSC, Base, Passive, Flood) are >= 48dp with check icon + border when selected.
 */
@Composable
fun UnitIndexScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf("ALL") }
    val allEntries = remember { UnitSpriteId.entries.toList() }
    val filtered = remember(filter) {
        when (filter) {
            "UNSC" -> allEntries.filter { it.faction == SpriteFaction.UNSC && it.category != SpriteCategory.UNSC_BASE }
            "BASE" -> allEntries.filter { it.category == SpriteCategory.UNSC_BASE }
            "PASSIVE" -> allEntries.filter { it.faction == SpriteFaction.PASSIVE }
            "FLOOD" -> allEntries.filter { it.faction == SpriteFaction.FLOOD }
            else -> allEntries
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidSlate)
            .testTag("unit_index_screen"),
    ) {
        RefHeader(
            title = "UNIT INDEX (${filtered.size}/${allEntries.size})",
            subtitle = "PARATELEVORE · 54 Locked Roster + 9 Base Structures · Stats [PLACEHOLDER]",
            onBack = onBack,
        )

        Surface(
            color = PanelDark.copy(alpha = 0.92f),
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, MetalBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("unit_index_filters"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    "ALL" to "All (63)",
                    "UNSC" to "CDF (19)",
                    "BASE" to "Base (9)",
                    "PASSIVE" to "Passive (27)",
                    "FLOOD" to "Paratelevore (8)",
                ).forEach { (key, label) ->
                    val isSelected = filter == key
                    FilterChip(
                        selected = isSelected,
                        onClick = { filter = key },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            selectedBorderColor = UnscOliveBright,
                            selectedBorderWidth = 2.dp,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { selected = isSelected }
                            .testTag("unit_filter_${key.lowercase()}"),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp)
                .clipToBounds()
                .testTag("unit_index_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Spacer(modifier = Modifier.height(6.dp)) }
            items(
                items = filtered,
                key = { it.name },
                contentType = { "unit_row" },
            ) { sprite ->
                UnitIndexRow(sprite)
            }
            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun UnitIndexRow(sprite: UnitSpriteId) {
    val bmp = remember(sprite) { SpriteAtlas.get(sprite) }
    val prodSpec = remember(sprite) { UnitCatalog.specFor(sprite) }
    val bldgType = remember(sprite) { BuildingType.entries.firstOrNull { it.spriteId == sprite } }
    val accent = when (sprite.faction) {
        SpriteFaction.UNSC -> UnscOliveBright
        SpriteFaction.PASSIVE -> PassiveBlue
        SpriteFaction.FLOOD -> FloodToxic
    }

    val roleLabel = when {
        prodSpec != null -> prodSpec.producer.displayName
        bldgType != null -> "Structure"
        sprite.faction == SpriteFaction.FLOOD -> "The Paratelevore"
        else -> "Passive"
    }

    Surface(
        color = PanelDark,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clipToBounds()
            .border(0.75.dp, MetalBorder, MaterialTheme.shapes.small)
            .testTag("unit_row_${sprite.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Fixed square thumbnail box: full sprite ALWAYS fits centered, uncropped, crisp pixels
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .background(Color(0xFF151B14), MaterialTheme.shapes.extraSmall)
                    .border(1.dp, accent.copy(alpha = 0.55f), MaterialTheme.shapes.extraSmall)
                    .clipToBounds()
                    .semantics { contentDescription = "${sprite.displayName} sprite preview" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                ) {
                    val fit = computeThumbnailFit(
                        spriteWidth = bmp.width,
                        spriteHeight = bmp.height,
                        boxWidth = size.width,
                        boxHeight = size.height,
                        innerPadding = 6.dp.toPx(),
                    )
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(fit.offsetX, fit.offsetY),
                        dstSize = IntSize(fit.width, fit.height),
                        filterQuality = FilterQuality.None,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = sprite.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${sprite.widthPx}×${sprite.heightPx} · ${sprite.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Role: $roleLabel · Faction: ${sprite.faction.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val detail = when {
                    prodSpec != null ->
                        "${prodSpec.supplyCost} Sup / ${prodSpec.creditCost} Cr · ${prodSpec.buildTimeSec}s · HP ${prodSpec.maxHp.toInt()} · DMG ${prodSpec.damage.toInt()}" +
                            (prodSpec.labelTag?.let { " · [$it]" } ?: " · [PH]")
                    bldgType != null ->
                        "${bldgType.supplyCost} Sup / ${bldgType.creditCost} Cr · Pwr ${bldgType.powerDelta} · Staff ${bldgType.maxStaff} · ${bldgType.description}"
                    sprite.faction == SpriteFaction.FLOOD ->
                        if (sprite == UnitSpriteId.FLOOD_PURE_STALKER || sprite == UnitSpriteId.FLOOD_PURE_TANK || sprite == UnitSpriteId.FLOOD_PURE_RANGED) {
                            "Post-Hive ONLY (not starting guard) · Shape-shifts [LOCKED]"
                        } else {
                            "Event-driven biomass horror · Eats units for Mass (0 start) [LOCKED]"
                        }
                    else -> "Claimable by CDF or infested preserving silhouette [LOCKED]"
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RefHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Surface(color = PanelDark, modifier = Modifier.fillMaxWidth().border(0.5.dp, MetalBorder)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .displayCutoutPadding()
                .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ref_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = MaterialTheme.colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = UnscOliveBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GuideCard(title: String, accent: Color, bullets: List<String>) {
    Surface(
        color = PanelDark,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = 0.65f), MaterialTheme.shapes.small),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = accent)
            bullets.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

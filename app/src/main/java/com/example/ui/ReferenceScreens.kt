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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.sim.BuildingType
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
 * BUILD 1.0.5 Segment 6 — How to Play reference screen covering all
 * LOCKED, PROPOSED, PLACEHOLDER, and OPEN rules honestly.
 */
@Composable
fun HowToPlayScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidSlate)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        RefHeader(title = "HOW TO PLAY · ${PlaceholderTuning.BUILD_VERSION.uppercase()}", subtitle = "Controls, Rules & Status Tags", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GuideCard("CONTROLS & CAMERA [LOCKED]", UnscOliveBright, listOf(
                    "Tap friendly unit or building to select. Use Army / Civs buttons or Box mode to drag-select groups.",
                    "Tap open ground to Move, Flood to Attack, Passive Colony to Claim, or Player Building (with Civs selected) to Staff.",
                    "Pinch-zoom or use right-side + / - / Reset buttons. Tap the Minimap or HQ / Colony / Nest icons to jump.",
                    "BUILD opens ghost placement for HQ, Habitat, Mine, Reactor, Barracks, Vehicle Factory, Airpad, Turret, and Wall.",
                ))
            }
            item {
                GuideCard("BASE, ECONOMY & PACING [PLACEHOLDER]", AlertAmber, listOf(
                    "Start with 120 Supply / 45 Credits — pick your opening structure intentionally (Barracks, Mine, or defense).",
                    "Civilians staff Mines (Supply + Credits [PH/PROPOSED]), Reactors (Power), and Factories (faster queues).",
                    "HQ recruits Civilians [PH/PROPOSED] up to Civilian cap. Build Habitats for +4 Civilian cap each.",
                    "Elite caps [PLACEHOLDER]: Spartan-II (2), Cyclops (4), Vulture (2), Capital ships capped to avoid mass spam.",
                ))
            }
            item {
                GuideCard("FLOOD HORROR RULES [LOCKED]", FloodToxic, listOf(
                    "Starting Flood Mass is ALWAYS 0. Waves launch ONLY from Mass gained via consumption or successful Flood attacks.",
                    "NO wave timer, NO wave-number term, NO idle-tick spread.",
                    "Pure Forms shape-shift dynamically, and appear ONLY after Hive / Coordinated Mass — never as starting Nest guards.",
                    "Flood eats civilians, passive vehicles, and buildings while preserving infested silhouettes under biomass tendrils.",
                ))
            }
            item {
                GuideCard("4-WORLD WRAPPED SPACE [LOCKED]", PassiveBlue, listOf(
                    "Exactly 4 destinations: Frozen Planet, Desert Planet, Jungle Planet (start), and Ring (starts NOT consumed).",
                    "Space View is ALWAYS viewable regardless of having space vehicles. Controlling ships requires building fleet at Airpad.",
                    "Space battles include Escorts, Transports (random cargo [PH]), Orbital Defenses, Infected Ships, Carriers & Pods.",
                    "Ship travel / landing uses a 2-second fade transition. Global Infestation % shows thirds: 0–33 Feral, 34–66 Hive/Pods, 67–100 Flood Planet.",
                ))
            }
            item {
                GuideCard("WIN / LOSE CONDITIONS", UnscOliveBright, listOf(
                    "WIN [LOCKED]: Destroy ALL Flood bodies AND ALL Flood nests/destinations across planet and Space.",
                    "LOSE [PROPOSED]: Defeat only when no HQ/location or valid rebuild path remains (never on 0 Marines/Civs alone).",
                    "STATUS LEGEND: LOCKED = mandatory rule · PROPOSED = candidate pending sign-off · PLACEHOLDER = tunable value · OPEN = awaiting final PDF/playtest.",
                ))
            }
        }
    }
}

/**
 * BUILD 1.0.5 Segment 6 — Filterable Unit Index covering all 54 locked roster sprites + 9 base buildings.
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
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        RefHeader(
            title = "UNIT INDEX (${filtered.size}/${allEntries.size})",
            subtitle = "54 Locked Roster + 9 Base Structures · Stats [PLACEHOLDER]",
            onBack = onBack,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("ALL" to "All (63)", "UNSC" to "UNSC (19)", "BASE" to "Base (9)", "PASSIVE" to "Passive (27)", "FLOOD" to "Flood (8)").forEach { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(filtered, key = { it.name }) { sprite ->
                UnitIndexRow(sprite)
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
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

    Surface(
        color = PanelDark,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().border(0.75.dp, MetalBorder, MaterialTheme.shapes.small),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFF1A2018))
                    .border(1.dp, accent.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(40.dp)) {
                    val scale = minOf(size.width / bmp.width, size.height / bmp.height)
                    val dw = (bmp.width * scale).roundToInt().coerceAtLeast(8)
                    val dh = (bmp.height * scale).roundToInt().coerceAtLeast(8)
                    val ox = ((size.width - dw) * 0.5f).roundToInt()
                    val oy = ((size.height - dh) * 0.5f).roundToInt()
                    drawImage(bmp, IntOffset(ox, oy), IntSize(dw, dh), filterQuality = FilterQuality.None)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sprite.displayName, style = MaterialTheme.typography.titleSmall, color = accent)
                    Text(
                        text = "${sprite.widthPx}×${sprite.heightPx} · ${sprite.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val detail = when {
                    prodSpec != null ->
                        "Cost: ${prodSpec.supplyCost} Sup / ${prodSpec.creditCost} Cr · ${prodSpec.buildTimeSec}s · HP ${prodSpec.maxHp.toInt()} · DMG ${prodSpec.damage.toInt()}" +
                            (prodSpec.labelTag?.let { " · [$it]" } ?: " · [PH]")
                    bldgType != null ->
                        "Cost: ${bldgType.supplyCost} Sup / ${bldgType.creditCost} Cr · Pwr ${bldgType.powerDelta} · Staff ${bldgType.maxStaff} · ${bldgType.description}"
                    sprite.faction == SpriteFaction.FLOOD ->
                        if (sprite == UnitSpriteId.FLOOD_PURE_STALKER || sprite == UnitSpriteId.FLOOD_PURE_TANK || sprite == UnitSpriteId.FLOOD_PURE_RANGED) {
                            "Post-Hive/Coordinated ONLY (NOT starting guard) · Shape-shifts dynamically [LOCKED]"
                        } else {
                            "Event-driven biomass horror · Eats passives/units for Mass (0 start) [LOCKED]"
                        }
                    else -> "Passive colony entity · Claimable by UNSC or infested preserving silhouette [LOCKED]"
                }
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun RefHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Surface(color = PanelDark, modifier = Modifier.fillMaxWidth().border(0.5.dp, MetalBorder)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ref_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = MaterialTheme.colorScheme.onSurface)
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = UnscOliveBright)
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

package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.render.SpaceMapCanvas
import com.example.game.sim.InfestationThird
import com.example.game.sim.LocationOwner
import com.example.game.sim.SpaceSimSnapshot
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.HudScrimStrong
import com.example.ui.theme.MetalBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate

@Composable
fun SpaceOverlayHud(
    space: SpaceSimSnapshot,
    simTimeSec: Float,
    onSelectLocation: (String) -> Unit,
    onTravelOrLand: (String) -> Unit,
    onFleetStrike: (String) -> Unit,
    onSendConvoy: (String) -> Unit,
    onReinforceDefense: (String) -> Unit = {},
    onRollCargo: () -> Unit,
    onReturnToPlanet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = space.locations.firstOrNull { it.id == space.selectedLocationId }
        ?: space.locations.firstOrNull { it.id == space.activeLocationId }

    Box(modifier = modifier.fillMaxSize()) {
        SpaceMapCanvas(
            space = space,
            simTimeSec = simTimeSec,
            onSelectLocation = onSelectLocation,
            modifier = Modifier.fillMaxSize().testTag("space_map_canvas"),
        )

        // Top-left fleet gate + Global Infestation Thirds meter + Orbital Alerts
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .widthIn(min = 235.dp, max = 295.dp)
                    .border(1.dp, if (space.canControlSpace) UnscOliveBright else AlertAmber, MaterialTheme.shapes.small),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (space.canControlSpace) Icons.Filled.RocketLaunch else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (space.canControlSpace) UnscOliveBright else AlertAmber,
                        modifier = Modifier.width(18.dp).height(18.dp),
                    )
                    Column {
                        Text(
                            text = if (space.canControlSpace) "FLEET ACTIVE (${space.playerSpaceVehicles})" else "NO SPACE FLEET · VIEW ONLY",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (space.canControlSpace) UnscOliveBright else AlertAmber,
                        )
                        Text(
                            text = "4 Worlds · ${space.floodHeldCount} Flood-Held · ${space.actors.size} Transit" +
                                if (space.spaceBattleActive) " · BATTLE!" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (space.spaceBattleActive) AlertRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Global Infestation Thirds HUD (0-33 Feral, 34-66 Hive/Pods, 67-100 Flood Planet/Carriers)
            InfestationThirdsMeter(
                percent = space.globalInfestationPercent,
                third = space.infestationThird,
                modifier = Modifier.widthIn(min = 235.dp, max = 295.dp),
            )

            if (space.alerts.isNotEmpty()) {
                Surface(
                    color = HudScrimStrong,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .widthIn(min = 235.dp, max = 295.dp)
                        .height(100.dp)
                        .border(1.dp, MetalBorder, MaterialTheme.shapes.small),
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            "ORBITAL ALERTS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = AlertAmber,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            items(space.alerts, key = { it.id }) { alert ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (alert.isFlood) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = FloodToxic, modifier = Modifier.width(12.dp).height(12.dp))
                                    }
                                    Text(
                                        text = alert.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (alert.isFlood) FloodToxic else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right-side selected world inspector + tradeoffs + Space Battle actions + 2s travel fade
        if (selected != null) {
            Surface(
                color = HudScrimStrong,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 8.dp)
                    .widthIn(min = 220.dp, max = 275.dp)
                    .border(1.dp, MetalBorder, MaterialTheme.shapes.small)
                    .testTag("space_selected_card"),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = selected.name.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = when (selected.owner) {
                            LocationOwner.FLOOD_HELD -> FloodToxic
                            LocationOwner.CONTESTED -> AlertAmber
                            LocationOwner.UNSC -> UnscOliveBright
                            LocationOwner.PASSIVE -> PassiveBlue
                        },
                    )
                    Text(
                        text = "${selected.biome.label} · ${selected.owner.label} · Def ${selected.orbitalDefenseHp.toInt()}/${selected.orbitalDefenseMaxHp.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${selected.maxBaseLabel}\n${selected.tradeoffNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = UnscOliveBright,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Infestation: ${selected.infestationPercent}% · Bodies: ${selected.floodBodies} · Nests: ${selected.floodNests}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected.infestationPercent > 0) FloodToxic else MaterialTheme.colorScheme.onSurface,
                        )
                        LinearProgressIndicator(
                            progress = { (selected.infestationPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = FloodToxic,
                            trackColor = PanelDark,
                        )
                    }
                    Text(
                        text = "Civilians: ${selected.passiveCivilians}" + if (selected.alertText != null) "\n! ${selected.alertText}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected.alertText != null) AlertAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (space.canControlSpace && (selected.floodBodies > 0 || selected.floodNests > 0)) {
                        Button(
                            onClick = { onFleetStrike(selected.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_strike_button"),
                        ) {
                            Icon(Icons.Filled.RocketLaunch, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ORBITAL STRIKE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                    val isCurrent = selected.id == space.activeLocationId
                    if (space.canControlSpace && !isCurrent) {
                        OutlinedButton(
                            onClick = { onSendConvoy(selected.id) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_convoy_button"),
                        ) {
                            Icon(Icons.Filled.LocalShipping, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SEND CONVOY [PH]", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (space.canControlSpace && selected.owner != LocationOwner.FLOOD_HELD && selected.orbitalDefenseHp < selected.orbitalDefenseMaxHp) {
                        OutlinedButton(
                            onClick = { onReinforceDefense(selected.id) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_reinforce_def_button"),
                        ) {
                            Text("REINFORCE DEF (55/25 [PH])", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (space.canControlSpace) {
                        OutlinedButton(
                            onClick = onRollCargo,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_cargo_button"),
                        ) {
                            Text(
                                text = space.fleetCargoPreview?.let { "CARGO: $it" } ?: "ROLL CARGO [PH]",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                    Button(
                        onClick = { onTravelOrLand(selected.id) },
                        enabled = isCurrent || space.canControlSpace,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCurrent) UnscOliveBright else PassiveBlue,
                            contentColor = VoidSlate,
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("space_land_button"),
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isCurrent -> "ENTER PLANET (2s)"
                                space.canControlSpace -> "TRAVEL & LAND (2s)"
                                else -> "NEED SPACE FLEET"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    if (!isCurrent && !space.canControlSpace) {
                        Text(
                            text = "Build any UNSC ship at Airpad (ORBIT [PH]) to unlock fleet control, convoys & space battles.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AlertRed,
                        )
                    }
                }
            }
        }

        // Bottom bar: 4-World Legend + Return to Planet View button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .background(HudScrimStrong)
                .border(0.5.dp, MetalBorder)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot("Frozen", Color(0xFF7CB8D4))
                LegendDot("Desert", Color(0xFFC68F57))
                LegendDot("Jungle", Color(0xFF567D46))
                LegendDot("Ring", Color(0xFF80959E))
                LegendDot("Flood-Held", FloodToxic)
            }
            OutlinedButton(
                onClick = onReturnToPlanet,
                modifier = Modifier.height(48.dp).testTag("space_return_planet_button"),
            ) {
                Icon(Icons.Filled.Public, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("PLANET VIEW", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

/**
 * Shared animated Global Infestation % Thirds bar (0-33 Feral | 34-66 Hive/Pods | 67-100 Flood Planet).
 * Pulse speed & accent extension shift dynamically by active third.
 */
@Composable
fun InfestationThirdsMeter(
    percent: Int,
    third: InfestationThird,
    modifier: Modifier = Modifier,
) {
    val infTransition = rememberInfiniteTransition(label = "inf_third_pulse")
    val pulseAlpha by infTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (third) {
                    InfestationThird.FERAL -> 1400
                    InfestationThird.HIVE_PODS -> 850
                    InfestationThird.FLOOD_WORLD -> 500
                },
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "inf_third_alpha",
    )
    val accent = when (third) {
        InfestationThird.FERAL -> UnscOliveBright
        InfestationThird.HIVE_PODS -> AlertAmber
        InfestationThird.FLOOD_WORLD -> AlertRed
    }

    Surface(
        color = HudScrimStrong,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
            .border(1.dp, accent.copy(alpha = pulseAlpha), MaterialTheme.shapes.extraSmall)
            .testTag("global_infestation_thirds_meter"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "GLOBAL INF $percent% · ${third.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
                Text(
                    text = third.rangeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(modifier = Modifier.fillMaxWidth().height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val p = percent.coerceIn(0, 100)
                val seg1 = (p / 33f).coerceIn(0f, 1f)
                val seg2 = ((p - 33) / 33f).coerceIn(0f, 1f)
                val seg3 = ((p - 66) / 34f).coerceIn(0f, 1f)
                ThirdSegment(seg1, UnscOliveBright.copy(alpha = if (third == InfestationThird.FERAL) pulseAlpha else 0.85f), Modifier.weight(1f))
                ThirdSegment(seg2, AlertAmber.copy(alpha = if (third == InfestationThird.HIVE_PODS) pulseAlpha else 0.85f), Modifier.weight(1f))
                ThirdSegment(seg3, FloodToxic.copy(alpha = if (third == InfestationThird.FLOOD_WORLD) pulseAlpha else 0.85f), Modifier.weight(1f))
            }
            Text(
                text = third.behaviorNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ThirdSegment(fill: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(6.dp).background(Color(0xFF1F2721))) {
        if (fill > 0f) {
            Box(modifier = Modifier.fillMaxWidth(fill).height(6.dp).background(color))
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.width(8.dp).height(8.dp).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.sprites.SpriteAtlas
import com.example.game.sprites.UnitSpriteId
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.FloodToxic
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PassiveBlue
import com.example.ui.theme.UnscOliveBright
import com.example.ui.theme.VoidSlate
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainMenuScreen(
    onPlayClick: () -> Unit,
    onSpriteSheetClick: () -> Unit,
    hasSaveGame: Boolean = false,
    onContinueClick: () -> Unit = {},
    onUnitIndexClick: () -> Unit = {},
    onHowToPlayClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val paris = remember { SpriteAtlas.get(UnitSpriteId.PARIS) }
    val scorpion = remember { SpriteAtlas.get(UnitSpriteId.SCORPION) }
    val nest = remember { SpriteAtlas.get(UnitSpriteId.FLOOD_NEST) }
    val marine = remember { SpriteAtlas.get(UnitSpriteId.MARINE_SQUAD) }
    val pelican = remember { SpriteAtlas.get(UnitSpriteId.PELICAN) }
    val juggernaut = remember { SpriteAtlas.get(UnitSpriteId.FLOOD_JUGGERNAUT) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidSlate),
    ) {
        // Tactical pixel grid & crisp silhouette diorama backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1F2B1D), VoidSlate),
                    center = Offset(size.width * 0.5f, size.height * 0.34f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
            // Subtle crisp grid lines
            val step = 48.dp.toPx()
            var gx = 0f
            while (gx < size.width) {
                drawLine(Color(0x168AA066), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += step
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(Color(0x168AA066), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += step
            }

            // Crisp background unit silhouettes (pixel scaling off!)
            val drawPixel = { bmp: androidx.compose.ui.graphics.ImageBitmap, cx: Float, cy: Float, scale: Float, alpha: Float ->
                val dw = (bmp.width * scale).roundToInt()
                val dh = (bmp.height * scale).roundToInt()
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset((cx - dw / 2f).roundToInt(), (cy - dh / 2f).roundToInt()),
                    dstSize = IntSize(dw, dh),
                    alpha = alpha,
                    filterQuality = FilterQuality.None,
                )
            }
            drawPixel(paris, size.width * 0.16f, size.height * 0.24f, 1.8f, 0.24f)
            drawPixel(pelican, size.width * 0.26f, size.height * 0.62f, 2.0f, 0.22f)
            drawPixel(scorpion, size.width * 0.14f, size.height * 0.80f, 2.1f, 0.25f)
            drawPixel(marine, size.width * 0.32f, size.height * 0.84f, 2.4f, 0.26f)
            drawPixel(nest, size.width * 0.84f, size.height * 0.22f, 2.1f, 0.26f)
            drawPixel(juggernaut, size.width * 0.85f, size.height * 0.76f, 2.2f, 0.24f)
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .displayCutoutPadding()
                .padding(8.dp)
                .testTag("menu_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.cd_open_settings),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TagChip(label = stringResource(R.string.badge_slice_one), accent = UnscOliveBright)
                    TagChip(label = stringResource(R.string.badge_placeholder_tuning), accent = AlertAmber)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Icon(
                    imageVector = Icons.Outlined.Radar,
                    contentDescription = "Flood Food tactical radar icon",
                    tint = FloodToxic,
                    modifier = Modifier.height(34.dp).width(34.dp),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "FLOOD FOOD",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "FLAT TOP-DOWN PIXEL RTS SURVIVAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = UnscOliveBright,
                )

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    color = PanelDark.copy(alpha = 0.90f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PanelBorder, MaterialTheme.shapes.medium),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onPlayClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("play_slice1_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UnscOliveBright,
                                contentColor = VoidSlate,
                            ),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_play_slice),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        if (hasSaveGame) {
                            OutlinedButton(
                                onClick = onContinueClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("continue_save_button"),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_continue_save),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = UnscOliveBright,
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSpriteSheetClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("open_sprite_sheet_button"),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(Icons.Filled.GridView, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_sprite_sheet),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onUnitIndexClick,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_unit_index_button"),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_unit_index),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            OutlinedButton(
                                onClick = onHowToPlayClick,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_how_to_play_button"),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_how_to_play),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RuleBadge("Planet Box Arena 3200²", PassiveBlue)
                    RuleBadge("Wrapped 4-World Space", PassiveBlue)
                    RuleBadge("Flood Mass 0 Start", FloodToxic)
                    RuleBadge("No Pure Forms at Start", FloodToxic)
                    RuleBadge("Win: All Bodies + Nests", UnscOliveBright)
                    RuleBadge("Lose: Rebuild Guard [PROPOSED]", AlertAmber)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Build 1.0.23 · Original pixel art · Unified Planet & Space RTS Controls",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TagChip(label: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.65f), MaterialTheme.shapes.extraSmall),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RuleBadge(text: String, dotColor: Color) {
    Surface(
        color = PanelDark.copy(alpha = 0.85f),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier.border(1.dp, PanelBorder, MaterialTheme.shapes.extraSmall),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(6.dp)
                    .background(dotColor),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.sim.BuildInfo
import com.example.ui.theme.MenuSpaceDeep
import com.example.ui.theme.MenuTealBright
import com.example.ui.theme.MenuTextWhite
import com.example.ui.theme.SilkscreenFamily

/**
 * Static Main Menu — Build 1.0.29 (Paratelevore title rename)
 * Reuses the existing 16:9 pixel-art background (`bg_void_hunger_menu.png`) with crisp
 * aspect-ratio lock, live `PARATELEVORE` title and tagline overlays replacing the baked
 * legacy logo/tagline text, dynamic live version badge (`BuildInfo.displayVersion`),
 * and unchanged pixel-aligned hitboxes for all 5 buttons:
 * CONTINUE / NEW GAME / HOW TO PLAY / UNIT INDEX / SETTINGS.
 * Zero animation, zero moving ships, zero battle scene.
 */
@Composable
fun MainMenuScreen(
    onPlayClick: () -> Unit,
    onSpriteSheetClick: () -> Unit = {},
    hasSaveGame: Boolean = false,
    onContinueClick: () -> Unit = {},
    onUnitIndexClick: () -> Unit = {},
    onHowToPlayClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Keep callback referenced cleanly so MainActivity caller signature remains unchanged
    @Suppress("UNUSED_EXPRESSION")
    onSpriteSheetClick

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MenuSpaceDeep),
        contentAlignment = Alignment.Center,
    ) {
        // Exact 16:9 frame matching the existing 1600x900 background asset
        val targetAspect = 16f / 9f
        val containerAspect = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
        val frameW: Dp
        val frameH: Dp
        if (containerAspect >= targetAspect) {
            frameH = maxHeight
            frameW = maxHeight * targetAspect
        } else {
            frameW = maxWidth
            frameH = maxWidth / targetAspect
        }

        Box(
            modifier = Modifier
                .width(frameW)
                .height(frameH),
        ) {
            Image(
                bitmap = ImageBitmap.imageResource(id = R.drawable.bg_void_hunger_menu),
                contentDescription = "Paratelevore — Protect the food. Starve the Paratelevore. Static orbital ring, desert planet, and starfield main menu.",
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize(),
            )

            // Live title overlay replacing baked legacy logo text (zero art regeneration / zero hitbox shift)
            Box(
                modifier = Modifier
                    .offset(x = frameW * 0.24f, y = frameH * 0.032f)
                    .width(frameW * 0.52f)
                    .height(frameH * 0.215f)
                    .background(MenuSpaceDeep)
                    .testTag("menu_title_logo"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = "PARATELEVORE",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = SilkscreenFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (frameW.value * 0.036f).coerceIn(18f, 36f).sp,
                            letterSpacing = 2.sp,
                        ),
                        color = MenuTealBright,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .width(frameW * 0.34f)
                            .height(2.dp)
                            .background(MenuTealBright.copy(alpha = 0.75f)),
                    )
                }
            }
            // Small cover patch for trailing tendrils right of CONTINUE button (well clear of hitboxes)
            Box(
                modifier = Modifier
                    .offset(x = frameW * 0.629f, y = frameH * 0.238f)
                    .width(frameW * 0.075f)
                    .height(frameH * 0.062f)
                    .background(MenuSpaceDeep),
            )

            // Pixel-measured normalized button hitboxes on the 2048x1152 target:
            // X span: 0.374..0.625 (width 0.251)
            // Y spans: CONTINUE 0.283..0.365, NEW GAME 0.388..0.468,
            //          HOW TO PLAY 0.494..0.575, UNIT INDEX 0.601..0.680, SETTINGS 0.705..0.787
            MenuImageHitbox(
                frameW = frameW,
                frameH = frameH,
                xStart = 0.374f,
                yStart = 0.283f,
                xSpan = 0.251f,
                ySpan = 0.082f,
                enabled = hasSaveGame,
                dimWhenDisabled = true,
                description = if (hasSaveGame) "CONTINUE — load saved game" else "CONTINUE unavailable — no saved game",
                testTag = "continue_save_button",
                onClick = onContinueClick,
            )
            MenuImageHitbox(
                frameW = frameW,
                frameH = frameH,
                xStart = 0.374f,
                yStart = 0.388f,
                xSpan = 0.251f,
                ySpan = 0.080f,
                enabled = true,
                dimWhenDisabled = false,
                description = "NEW GAME — start a new Paratelevore match",
                testTag = "play_slice1_button",
                onClick = onPlayClick,
            )
            MenuImageHitbox(
                frameW = frameW,
                frameH = frameH,
                xStart = 0.374f,
                yStart = 0.494f,
                xSpan = 0.251f,
                ySpan = 0.081f,
                enabled = true,
                dimWhenDisabled = false,
                description = "HOW TO PLAY — open controls and rules",
                testTag = "open_how_to_play_button",
                onClick = onHowToPlayClick,
            )
            MenuImageHitbox(
                frameW = frameW,
                frameH = frameH,
                xStart = 0.374f,
                yStart = 0.601f,
                xSpan = 0.251f,
                ySpan = 0.079f,
                enabled = true,
                dimWhenDisabled = false,
                description = "UNIT INDEX — inspect units and structures",
                testTag = "open_unit_index_button",
                onClick = onUnitIndexClick,
            )
            MenuImageHitbox(
                frameW = frameW,
                frameH = frameH,
                xStart = 0.374f,
                yStart = 0.705f,
                xSpan = 0.251f,
                ySpan = 0.082f,
                enabled = true,
                dimWhenDisabled = false,
                description = "SETTINGS — open game settings",
                testTag = "menu_settings_button",
                onClick = onSettingsClick,
            )

            // Dynamic version label aligned inside the cleaned bottom-left corner bracket (never baked into PNG)
            Box(
                modifier = Modifier
                    .offset(x = frameW * 0.022f, y = frameH * 0.935f)
                    .background(MenuSpaceDeep)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("menu_version_label"),
            ) {
                Text(
                    text = BuildInfo.displayVersion,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp,
                    ),
                    color = MenuTealBright,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            // Dynamic tagline overlay replacing baked legacy bottom-right tagline
            Box(
                modifier = Modifier
                    .offset(x = frameW * 0.70f, y = frameH * 0.922f)
                    .width(frameW * 0.29f)
                    .height(frameH * 0.062f)
                    .background(MenuSpaceDeep.copy(alpha = 0.96f))
                    .border(1.dp, MenuTealBright.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("menu_tagline_label"),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MenuTealBright,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.menu_tagline_prefix),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MenuTextWhite,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = stringResource(R.string.menu_tagline_accent),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MenuTealBright,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuImageHitbox(
    frameW: Dp,
    frameH: Dp,
    xStart: Float,
    yStart: Float,
    xSpan: Float,
    ySpan: Float,
    enabled: Boolean,
    dimWhenDisabled: Boolean,
    description: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val bgTint = if (!enabled && dimWhenDisabled) Color(0x8802050C) else Color.Transparent

    Box(
        modifier = Modifier
            .offset(x = frameW * xStart, y = frameH * yStart)
            .width(frameW * xSpan)
            .height(frameH * ySpan)
            .clip(shape)
            .background(bgTint)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = MenuTealBright),
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .testTag(testTag),
    )
}

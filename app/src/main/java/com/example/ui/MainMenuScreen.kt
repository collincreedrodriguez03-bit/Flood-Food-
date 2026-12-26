package com.example.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.MenuPanelFill
import com.example.ui.theme.MenuPanelFillDisabled
import com.example.ui.theme.MenuSpaceDeep
import com.example.ui.theme.MenuTeal
import com.example.ui.theme.MenuTealBright
import com.example.ui.theme.MenuTealDim
import com.example.ui.theme.MenuTextMuted
import com.example.ui.theme.MenuTextWhite
import com.example.ui.theme.SilkscreenFamily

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
    // Keep unused callback referenced safely so caller signature in MainActivity remains unchanged
    @Suppress("UNUSED_EXPRESSION")
    onSpriteSheetClick

    val backgroundArt = remember { MainMenuPixelArt.backgroundBitmap() }
    val titleArt = remember { MainMenuPixelArt.titleBitmap() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MenuSpaceDeep),
    ) {
        // Static pixel-art starfield, desert planet, sweeping Ring arc, and corner biomass
        Image(
            bitmap = backgroundArt,
            contentDescription = "Static orbital ring, desert planet, and starfield background",
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            filterQuality = FilterQuality.None,
            modifier = Modifier.fillMaxSize(),
        )

        // Centered title + 5 stacked touch-friendly teal-framed menu buttons
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            val availH = maxHeight
            val availW = maxWidth
            val compact = availH < 430.dp

            val titleHeight: Dp = if (compact) 70.dp else (availH * 0.22f).coerceIn(84.dp, 132.dp)
            val buttonWidth: Dp = (availW * 0.34f).coerceIn(220.dp, 310.dp)
            val buttonHeight: Dp = if (compact) 48.dp else 54.dp
            val buttonGap: Dp = if (compact) 5.dp else 10.dp
            val titleToButtonsGap: Dp = if (compact) 8.dp else 18.dp
            val buttonFontSize = if (compact) 14.sp else 17.sp

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    bitmap = titleArt,
                    contentDescription = "Flood Food",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .height(titleHeight)
                        .width((titleHeight * (234f / 68f)).coerceAtMost(availW * 0.88f)),
                )

                Spacer(modifier = Modifier.height(titleToButtonsGap))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(buttonGap),
                ) {
                    MenuTargetButton(
                        label = stringResource(R.string.menu_btn_continue),
                        enabled = hasSaveGame,
                        width = buttonWidth,
                        height = buttonHeight,
                        fontSizeSp = buttonFontSize.value,
                        testTag = "continue_save_button",
                        description = if (hasSaveGame) "Continue saved game" else "Continue unavailable, no save game found",
                        onClick = onContinueClick,
                    )
                    MenuTargetButton(
                        label = stringResource(R.string.menu_btn_new_game),
                        enabled = true,
                        width = buttonWidth,
                        height = buttonHeight,
                        fontSizeSp = buttonFontSize.value,
                        testTag = "play_slice1_button",
                        description = "Start a new game",
                        onClick = onPlayClick,
                    )
                    MenuTargetButton(
                        label = stringResource(R.string.menu_btn_how_to_play),
                        enabled = true,
                        width = buttonWidth,
                        height = buttonHeight,
                        fontSizeSp = buttonFontSize.value,
                        testTag = "open_how_to_play_button",
                        description = "Open How to Play guide",
                        onClick = onHowToPlayClick,
                    )
                    MenuTargetButton(
                        label = stringResource(R.string.menu_btn_unit_index),
                        enabled = true,
                        width = buttonWidth,
                        height = buttonHeight,
                        fontSizeSp = buttonFontSize.value,
                        testTag = "open_unit_index_button",
                        description = "Open Unit Index",
                        onClick = onUnitIndexClick,
                    )
                    MenuTargetButton(
                        label = stringResource(R.string.menu_btn_settings),
                        enabled = true,
                        width = buttonWidth,
                        height = buttonHeight,
                        fontSizeSp = buttonFontSize.value,
                        testTag = "menu_settings_button",
                        description = "Open Settings",
                        onClick = onSettingsClick,
                    )
                }
            }

            // Bottom-left: current build version label
            Text(
                text = "Build 1.0.23",
                fontFamily = SilkscreenFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                color = MenuTextMuted,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 2.dp, start = 2.dp)
                    .testTag("menu_version_text"),
            )

            // Bottom-right: subtle warning badge + tagline
            Surface(
                color = Color(0x99040C16),
                shape = CutCornerShape(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .border(1.dp, MenuTealDim.copy(alpha = 0.7f), CutCornerShape(3.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MenuTeal.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MenuTextWhite.copy(alpha = 0.90f))) {
                                append(stringResource(R.string.menu_tagline_prefix))
                                append(" ")
                            }
                            withStyle(SpanStyle(color = MenuTealBright, fontWeight = FontWeight.Bold)) {
                                append(stringResource(R.string.menu_tagline_accent))
                            }
                        },
                        fontFamily = SilkscreenFamily,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuTargetButton(
    label: String,
    enabled: Boolean,
    width: Dp,
    height: Dp,
    fontSizeSp: Float,
    testTag: String,
    description: String,
    onClick: () -> Unit,
) {
    val outerShape = CutCornerShape(5.dp)
    val innerShape = CutCornerShape(3.dp)
    val interactionSource = remember { MutableInteractionSource() }

    val borderOuter = if (enabled) MenuTeal else MenuTealDim.copy(alpha = 0.6f)
    val borderInner = if (enabled) MenuTealBright.copy(alpha = 0.45f) else MenuTealDim.copy(alpha = 0.25f)
    val bgFill = if (enabled) MenuPanelFill else MenuPanelFillDisabled
    val textColor = if (enabled) MenuTextWhite else MenuTextMuted.copy(alpha = 0.72f)

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .alpha(if (enabled) 1f else 0.78f)
            .clip(outerShape)
            .background(bgFill)
            .border(1.5.dp, borderOuter, outerShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = MenuTealBright),
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        // Inner recessed teal military frame + subtle horizontal glass scan sheen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(innerShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MenuTeal.copy(alpha = if (enabled) 0.14f else 0.04f),
                            Color.Transparent,
                            Color(0x33020810),
                        ),
                    ),
                )
                .border(1.dp, borderInner, innerShape),
        ) {
            // Tiny crisp teal corner accent ticks
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = if (enabled) MenuTealBright.copy(alpha = 0.75f) else MenuTealDim.copy(alpha = 0.35f)
                val s = 5.dp.toPx()
                val stroke = 1.5.dp.toPx()
                // Top-left tick
                drawLine(c, Offset(0f, s), Offset(0f, 0f), stroke)
                drawLine(c, Offset(0f, 0f), Offset(s, 0f), stroke)
                // Top-right tick
                drawLine(c, Offset(size.width - s, 0f), Offset(size.width, 0f), stroke)
                drawLine(c, Offset(size.width, 0f), Offset(size.width, s), stroke)
                // Bottom-left tick
                drawLine(c, Offset(0f, size.height - s), Offset(0f, size.height), stroke)
                drawLine(c, Offset(0f, size.height), Offset(s, size.height), stroke)
                // Bottom-right tick
                drawLine(c, Offset(size.width - s, size.height), Offset(size.width, size.height), stroke)
                drawLine(c, Offset(size.width, size.height - s), Offset(size.width, size.height), stroke)
            }
        }

        Text(
            text = label,
            fontFamily = SilkscreenFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSizeSp.sp,
            letterSpacing = 1.1.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

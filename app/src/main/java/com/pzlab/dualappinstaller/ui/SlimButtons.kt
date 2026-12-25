package com.pzlab.dualappinstaller.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Slim pill buttons (v1.0.7): the user said the capsule buttons looked too puffy ("너무 뚱 해 보여서").
 * [DualAppTheme] sets LocalMinimumInteractiveComponentSize to 0.dp so Material 3 no longer
 * inflates every button to 48dp; each button here fixes its own low height, tight padding and
 * a 13sp/16sp label so the text never clips.
 */
object SlimButtonDefaults {
    /** Standard row / dialog pill button height. */
    val Height: Dp = 30.dp
    /** Full-width primary action button height. */
    val WideHeight: Dp = 34.dp
    /** Compact text button (dialog actions, 복사 / 지우기). */
    val TextHeight: Dp = 26.dp
    /** Compact chip (profile chips, command history chips). */
    val ChipHeight: Dp = 27.dp

    val Padding: PaddingValues = PaddingValues(horizontal = 11.dp, vertical = 0.dp)
    val TextPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 0.dp)

    val LabelStyle: TextStyle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    )

    val SmallLabelStyle: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
fun SlimButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    wide: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(if (wide) SlimButtonDefaults.WideHeight else SlimButtonDefaults.Height),
        enabled = enabled,
        contentPadding = SlimButtonDefaults.Padding,
    ) {
        CompositionLocalProvider(LocalTextStyle provides SlimButtonDefaults.LabelStyle) {
            content()
        }
    }
}

@Composable
fun SlimTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    wide: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(if (wide) SlimButtonDefaults.WideHeight else SlimButtonDefaults.Height),
        enabled = enabled,
        contentPadding = SlimButtonDefaults.Padding,
    ) {
        CompositionLocalProvider(LocalTextStyle provides SlimButtonDefaults.LabelStyle) {
            content()
        }
    }
}

@Composable
fun SlimOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    wide: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(if (wide) SlimButtonDefaults.WideHeight else SlimButtonDefaults.Height),
        enabled = enabled,
        contentPadding = SlimButtonDefaults.Padding,
    ) {
        CompositionLocalProvider(LocalTextStyle provides SlimButtonDefaults.LabelStyle) {
            content()
        }
    }
}

@Composable
fun SlimTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.height(SlimButtonDefaults.TextHeight),
        enabled = enabled,
        contentPadding = SlimButtonDefaults.TextPadding,
    ) {
        CompositionLocalProvider(LocalTextStyle provides SlimButtonDefaults.LabelStyle) {
            content()
        }
    }
}

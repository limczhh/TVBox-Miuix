package com.github.tvbox.osc.mobile.design

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Standard Miuix [Card] that automatically enables background blur and theme-tuned translucency
 * when a wallpaper [wallpaperBackdrop] is active, and stays opaque with zero blur overhead otherwise.
 */
@Composable
fun MobileCard(
    modifier: Modifier = Modifier,
    wallpaperBackdrop: Backdrop? = null,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardShape = RoundedCornerShape(CardDefaults.CornerRadius)
    val cardModifier = if (wallpaperBackdrop != null) {
        modifier.textureBlur(
            backdrop = wallpaperBackdrop,
            shape = cardShape,
            blurRadius = 36f,
        )
    } else {
        modifier
    }
    val cardColors = if (wallpaperBackdrop != null) {
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val alpha = if (isDark) 0.62f else 0.76f
        CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = alpha),
        )
    } else {
        CardDefaults.defaultColors()
    }
    Card(
        modifier = cardModifier,
        colors = cardColors,
        insideMargin = insideMargin,
        content = content,
    )
}

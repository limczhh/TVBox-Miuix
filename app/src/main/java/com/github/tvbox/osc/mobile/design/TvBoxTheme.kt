package com.github.tvbox.osc.mobile.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
fun TvBoxTheme(content: @Composable () -> Unit) {
    val controller = remember {
        // Keep the app on Miuix's stable light/dark palettes. MonetSystem derives colors from
        // the device wallpaper, which makes the same UI vary between devices and launches.
        ThemeController(colorSchemeMode = ColorSchemeMode.System)
    }
    MiuixTheme(controller = controller, content = content)
}


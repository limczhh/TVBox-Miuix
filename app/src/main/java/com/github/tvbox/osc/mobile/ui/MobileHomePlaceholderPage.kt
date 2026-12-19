package com.github.tvbox.osc.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.R
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Tv
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MobileHomePlaceholderPage(
    wallpaperBitmap: ImageBitmap? = null,
    onOpenLive: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLegacyHome: () -> Unit,
    pagePadding: PaddingValues = PaddingValues(0.dp),
) {
    val pageTitle = stringResource(R.string.home_tab)
    val liveTitle = stringResource(R.string.mine_live)
    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = MiuixScrollBehavior()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
        topBar = {
            MobileTopAppBar(
                title = pageTitle,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                actions = {
                    GlassIconButton(
                        onClick = onOpenLive,
                        backdrop = backdrop,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Tv),
                            contentDescription = liveTitle,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            MobilePageBackground(wallpaperBitmap)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .consumeWindowInsets(innerPadding)
                    .padding(innerPadding)
                    .padding(pagePadding)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Button(
                    onClick = onOpenLegacyHome,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "打开原版 TV 首页",
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }
        }
    }
}

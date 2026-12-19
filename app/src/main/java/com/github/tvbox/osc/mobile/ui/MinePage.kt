package com.github.tvbox.osc.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.R
import com.github.tvbox.osc.mobile.design.MobileCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.BookmarkSelected
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MinePage(
    wallpaperBitmap: ImageBitmap? = null,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    pagePadding: PaddingValues = PaddingValues(0.dp),
) {
    val pageTitle = stringResource(R.string.mine_tab)
    val historyTitle = stringResource(R.string.mine_history)
    val favoritesTitle = stringResource(R.string.mine_favorites)
    val settingsTitle = stringResource(R.string.mine_settings)
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val activeCardBackdrop = if (wallpaperBitmap != null) wallpaperBackdrop else null
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
        topBar = {
            MobileTopAppBar(
                title = pageTitle,
                backdrop = backdrop,
                isContentScrolled = listState.canScrollBackward,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(wallpaperBackdrop),
            ) {
                MobilePageBackground(wallpaperBitmap)
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .consumeWindowInsets(innerPadding),
                state = listState,
                contentPadding = PaddingValues(
                    start = innerPadding.calculateLeftPadding(layoutDirection) +
                        pagePadding.calculateLeftPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding() + pagePadding.calculateTopPadding(),
                    end = innerPadding.calculateRightPadding(layoutDirection) +
                        pagePadding.calculateRightPadding(layoutDirection),
                    bottom = innerPadding.calculateBottomPadding() + pagePadding.calculateBottomPadding(),
                ),
            ) {
                item(key = "mine-entries") {
                    MobileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        wallpaperBackdrop = activeCardBackdrop,
                    ) {
                        ArrowPreference(
                            title = historyTitle,
                            startAction = {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Recent),
                                    contentDescription = historyTitle,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(24.dp),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = onOpenHistory,
                        )
                        ArrowPreference(
                            title = favoritesTitle,
                            startAction = {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.BookmarkSelected),
                                    contentDescription = favoritesTitle,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(24.dp),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = onOpenFavorites,
                        )
                        ArrowPreference(
                            title = settingsTitle,
                            startAction = {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.AppSettings),
                                    contentDescription = settingsTitle,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(24.dp),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = onOpenSettings,
                        )
                    }
                }
            }
        }
    }
}

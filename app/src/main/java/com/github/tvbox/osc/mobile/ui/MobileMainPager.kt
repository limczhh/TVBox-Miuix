package com.github.tvbox.osc.mobile.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.github.tvbox.osc.mobile.data.MobileHomeBridge
import com.github.tvbox.osc.mobile.navigation.TvBoxPageScheduler

private const val MAIN_PAGE_COUNT = 3

@Composable
fun MobileMainPager(
    scheduler: TvBoxPageScheduler,
    homeBridge: MobileHomeBridge,
    wallpaperBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    onOpenLegacyHistory: () -> Unit,
    onOpenLegacyFavorites: () -> Unit,
    onOpenLegacyLive: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (String) -> Unit = {},
    onOpenDetail: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    pagePadding: PaddingValues,
) {
    HorizontalPager(
        state = scheduler.pagerState,
        modifier = modifier.fillMaxSize(),
        userScrollEnabled = false,
        verticalAlignment = Alignment.Top,
        beyondViewportPageCount = MAIN_PAGE_COUNT - 1,
        pageContent = { page ->
            when (page) {
                0 -> HomePage(
                    bridge = homeBridge,
                    wallpaperBitmap = wallpaperBitmap,
                    onOpenLive = onOpenLegacyLive,
                    onOpenSettings = onOpenSettings,
                    onOpenSearch = onOpenSearch,
                    onOpenDetail = onOpenDetail,
                    pagePadding = pagePadding,
                )
                1 -> LiveEntryPage(
                    wallpaperBitmap = wallpaperBitmap,
                    onOpenLive = onOpenLegacyLive,
                    pagePadding = pagePadding,
                )
                else -> MinePage(
                    wallpaperBitmap = wallpaperBitmap,
                    onOpenHistory = onOpenLegacyHistory,
                    onOpenFavorites = onOpenLegacyFavorites,
                    onOpenSettings = onOpenSettings,
                    pagePadding = pagePadding,
                )
            }
        },
    )
}

package com.github.tvbox.osc.mobile.ui

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.tvbox.osc.R
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.mobile.data.MobileFavoritesBridge
import com.github.tvbox.osc.mobile.data.MobileHistoryBridge
import com.github.tvbox.osc.mobile.data.MobileHomeBridge
import com.github.tvbox.osc.mobile.data.MobileSearchBridge
import com.github.tvbox.osc.mobile.data.TvBoxSettingsBridge
import com.github.tvbox.osc.mobile.navigation.MobileRoute
import com.github.tvbox.osc.mobile.navigation.rememberMobileNavigator
import com.github.tvbox.osc.mobile.navigation.rememberTvBoxPageScheduler
import com.github.tvbox.osc.ui.activity.LivePlayActivity
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Movie
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Tv
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

@Composable
fun MobileRoot(
    pendingSearchQuery: String? = null,
    onConsumePendingSearchQuery: () -> Unit = {},
) {
    val context = LocalContext.current
    val navigator = rememberMobileNavigator()
    val settingsBridge = remember(context) { TvBoxSettingsBridge(context) }
    val favoritesBridge = remember(context) { MobileFavoritesBridge(context) }
    val historyBridge = remember(context) { MobileHistoryBridge(context) }
    val homeBridge = remember(context) { MobileHomeBridge(context) }
    val searchBridge = remember(context) { MobileSearchBridge(context) }
    DisposableEffect(homeBridge, searchBridge) {
        onDispose {
            homeBridge.dispose()
            searchBridge.dispose()
        }
    }
    var wallpaperVersion by remember { mutableIntStateOf(0) }

    val wallpaperFile = remember(context, wallpaperVersion) {
        File(context.filesDir, "wp").takeIf { it.exists() && it.isFile }
    }
    val wallpaperBitmap: ImageBitmap? = remember(wallpaperFile?.absolutePath, wallpaperFile?.lastModified()) {
        wallpaperFile?.let { decodeSampledWallpaper(it.absolutePath)?.asImageBitmap() }
    }

    val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val pageScheduler = rememberTvBoxPageScheduler(mainPagerState)

    LaunchedEffect(mainPagerState.currentPage) {
        pageScheduler.syncPage()
    }

    LaunchedEffect(pendingSearchQuery) {
        val query = pendingSearchQuery?.trim().orEmpty()
        if (query.isNotEmpty()) {
            navigator.push(MobileRoute.Search(initialQuery = query))
            onConsumePendingSearchQuery()
        }
    }

    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDarkTheme = isSystemInDarkTheme()
    val useLightStatusBars = if (navigator.currentRoute is MobileRoute.Detail) false else !isDarkTheme

    fun syncStatusBarAppearance() {
        val window = (view.context as? Activity)?.window ?: return
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = useLightStatusBars
    }

    SideEffect {
        syncStatusBarAppearance()
    }

    DisposableEffect(lifecycleOwner, view, useLightStatusBars) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncStatusBarAppearance()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    NavDisplay(
        backStack = navigator.backStack,
        modifier = Modifier.fillMaxSize(),
        onBack = {
            if (navigator.currentRoute == MobileRoute.Main && pageScheduler.selectedPage != 0) {
                pageScheduler.animateToPage(0)
            } else {
                navigator.pop()
            }
        },
    ) {
        entry<MobileRoute.Main> {
            val homeLabel = "点播"
            val liveLabel = stringResource(R.string.mine_live)
            val mineLabel = stringResource(R.string.mine_tab)
            val searchDescription = stringResource(R.string.search_action)
            val mainBackdrop = rememberLayerBackdrop()

            val homeIcon = remember {
                MiuixIcons.Symbol.Movie.toImageVector(weight = SymbolWeights.Regular)
            }
            val liveIcon = remember {
                MiuixIcons.Symbol.Tv.toImageVector(weight = SymbolWeights.Regular)
            }
            val mineIcon = remember {
                MiuixIcons.Symbol.ContactsCircle.toImageVector(weight = SymbolWeights.Regular)
            }
            val navigationItems = listOf(
                GlassNavigationItem(
                    label = homeLabel,
                    icon = homeIcon,
                ),
                GlassNavigationItem(
                    label = liveLabel,
                    icon = liveIcon,
                ),
                GlassNavigationItem(
                    label = mineLabel,
                    icon = mineIcon,
                ),
            )

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0),
                containerColor = Color.Transparent,
                bottomBar = {
                    GlassNavigationBar(
                        items = navigationItems,
                        selectedIndex = pageScheduler.selectedPage,
                        onSelect = { index -> pageScheduler.animateToPage(index) },
                        backdrop = mainBackdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        trailingAction = {
                            GlassIconButton(
                                onClick = { navigator.push(MobileRoute.Search()) },
                                backdrop = mainBackdrop,
                                size = GlassNavigationBarDefaults.Height,
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                                    contentDescription = searchDescription,
                                )
                            }
                        },
                    )
                },
            ) { mainPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(mainBackdrop),
                ) {
                    MobileMainPager(
                        scheduler = pageScheduler,
                        homeBridge = homeBridge,
                        wallpaperBitmap = wallpaperBitmap,
                        onOpenLegacyHistory = {
                            navigator.push(MobileRoute.History)
                        },
                        onOpenLegacyFavorites = {
                            navigator.push(MobileRoute.Favorites)
                        },
                        onOpenLegacyLive = {
                            context.startActivity(Intent(context, LivePlayActivity::class.java))
                        },
                        onOpenSettings = { navigator.push(MobileRoute.Settings) },
                        onOpenSearch = { query -> navigator.push(MobileRoute.Search(initialQuery = query)) },
                        onOpenDetail = { vodId, sourceKey, title, pic ->
                            navigator.push(MobileRoute.Detail(vodId = vodId, sourceKey = sourceKey, title = title, pic = pic))
                        },
                        pagePadding = mainPadding,
                    )
                }
            }
        }

        entry<MobileRoute.Settings> {
            SettingsPage(
                bridge = settingsBridge,
                wallpaperBitmap = wallpaperBitmap,
                onBack = { navigator.pop() },
                onWallpaperChanged = { wallpaperVersion += 1 },
            )
        }

        entry<MobileRoute.Favorites> {
            FavoritesPage(
                bridge = favoritesBridge,
                wallpaperBitmap = wallpaperBitmap,
                onBack = { navigator.pop() },
                onOpenSearch = { query -> navigator.push(MobileRoute.Search(initialQuery = query)) },
                onOpenDetail = { vodId, sourceKey, title, pic ->
                    navigator.push(MobileRoute.Detail(vodId = vodId, sourceKey = sourceKey, title = title, pic = pic))
                },
            )
        }

        entry<MobileRoute.History> {
            HistoryPage(
                bridge = historyBridge,
                wallpaperBitmap = wallpaperBitmap,
                onBack = { navigator.pop() },
                onOpenSearch = { query -> navigator.push(MobileRoute.Search(initialQuery = query)) },
                onOpenDetail = { vodId, sourceKey, title, pic ->
                    navigator.push(MobileRoute.Detail(vodId = vodId, sourceKey = sourceKey, title = title, pic = pic))
                },
            )
        }

        entry<MobileRoute.Search> { route ->
            SearchPage(
                bridge = searchBridge,
                wallpaperBitmap = wallpaperBitmap,
                initialQuery = route.initialQuery,
                onBack = { navigator.pop() },
                onOpenDetail = { vodId, sourceKey, title, pic ->
                    navigator.push(MobileRoute.Detail(vodId = vodId, sourceKey = sourceKey, title = title, pic = pic))
                },
            )
        }

        entry<MobileRoute.Detail> { route ->
            DetailPage(
                vodId = route.vodId,
                sourceKey = route.sourceKey,
                title = route.title,
                pic = route.pic,
                wallpaperBitmap = wallpaperBitmap,
                onBack = { navigator.pop() },
                onOpenSearch = { query -> navigator.push(MobileRoute.Search(initialQuery = query)) },
            )
        }
    }
}

/**
 * Renders either the opaque wallpaper image (without any color overlay) or the default Miuix
 * surface background inside a page's [Modifier.layerBackdrop] recorded subtree.
 */
@Composable
internal fun MobilePageBackground(wallpaperBitmap: ImageBitmap?) {
    if (wallpaperBitmap != null) {
        Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        )
    }
}

private fun decodeSampledWallpaper(path: String) = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    val sample = maxOf(1, maxOf(bounds.outWidth / 1080, bounds.outHeight / 1920))
    BitmapFactory.Options().apply { inSampleSize = sample }
        .let { opts -> BitmapFactory.decodeFile(path, opts) }
}.getOrNull()

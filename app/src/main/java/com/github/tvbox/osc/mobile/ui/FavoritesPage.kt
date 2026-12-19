package com.github.tvbox.osc.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import com.github.tvbox.osc.R
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.mobile.data.FavoriteItemUi
import com.github.tvbox.osc.mobile.data.MobileFavoritesBridge
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BookmarkSelected
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FavoritesPage(
    bridge: MobileFavoritesBridge,
    wallpaperBitmap: ImageBitmap? = null,
    onBack: () -> Unit,
    onOpenSearch: (String) -> Unit = {},
    onOpenDetail: (String, String, String, String) -> Unit = { _, _, _, _ -> },
) {
    val scope = rememberCoroutineScope()
    var favorites by remember { mutableStateOf<List<FavoriteItemUi>>(emptyList()) }

    LaunchedEffect(bridge) {
        favorites = bridge.loadFavorites()
    }

    DisposableEffect(bridge) {
        val subscriber = object {
            @Subscribe(threadMode = ThreadMode.MAIN)
            fun onRefresh(event: RefreshEvent) {
                if (event.type == RefreshEvent.TYPE_HISTORY_REFRESH) {
                    scope.launch {
                        favorites = bridge.loadFavorites()
                    }
                }
            }
        }
        EventBus.getDefault().register(subscriber)
        onDispose {
            runCatching { EventBus.getDefault().unregister(subscriber) }
        }
    }

    MobileRecordListPage(
        title = stringResource(R.string.mine_favorites),
        emptyTitle = stringResource(R.string.favorites_empty_title),
        emptyIcon = MiuixIcons.Symbol.BookmarkSelected,
        deleteDialogTitle = "删除收藏",
        deleteItemUnit = "收藏",
        items = favorites.map { item ->
            val sub = buildString {
                if (item.sourceName.isNotBlank()) append(item.sourceName)
                if (item.updateTime > 0L) {
                    if (isNotEmpty()) append(" · ")
                    append(formatTime(item.updateTime))
                }
            }
            MobileMediaListItem(
                key = item.id.toString(),
                title = item.name,
                subtitle = sub,
                posterUrl = item.pic,
            )
        },
        wallpaperBitmap = wallpaperBitmap,
        onBack = onBack,
        onItemClick = { clicked ->
            favorites.firstOrNull { it.id.toString() == clicked.key }?.let { item ->
                bridge.openFavorite(item, onOpenSearch, onOpenDetail)
            }
        },
        onDeleteSelected = { keys ->
            val ids = keys.mapNotNull { it.toIntOrNull() }.toSet()
            scope.launch {
                bridge.deleteFavorites(ids)
                favorites = bridge.loadFavorites()
            }
        },
    )
}

private fun formatTime(millis: Long): String = runCatching {
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}.getOrDefault("")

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
import com.github.tvbox.osc.mobile.data.HistoryItemUi
import com.github.tvbox.osc.mobile.data.MobileHistoryBridge
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Recent

@Composable
fun HistoryPage(
    bridge: MobileHistoryBridge,
    wallpaperBitmap: ImageBitmap? = null,
    onBack: () -> Unit,
    onOpenSearch: (String) -> Unit = {},
    onOpenDetail: (String, String, String, String) -> Unit = { _, _, _, _ -> },
) {
    val scope = rememberCoroutineScope()
    var historyItems by remember { mutableStateOf<List<HistoryItemUi>>(emptyList()) }

    LaunchedEffect(bridge) {
        historyItems = bridge.loadHistory()
    }

    DisposableEffect(bridge) {
        val subscriber = object {
            @Subscribe(threadMode = ThreadMode.MAIN)
            fun onRefresh(event: RefreshEvent) {
                if (event.type == RefreshEvent.TYPE_HISTORY_REFRESH) {
                    scope.launch {
                        historyItems = bridge.loadHistory()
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
        title = stringResource(R.string.mine_history),
        emptyTitle = stringResource(R.string.history_empty_title),
        emptyIcon = MiuixIcons.Symbol.Recent,
        deleteDialogTitle = "删除历史记录",
        deleteItemUnit = "历史记录",
        items = historyItems.map { item ->
            val progressText = when {
                item.playNote.isNotBlank() -> "上次看到${item.playNote}"
                item.fallbackNote.isNotBlank() -> item.fallbackNote
                else -> ""
            }
            val sub = buildString {
                if (item.sourceName.isNotBlank()) append(item.sourceName)
                if (progressText.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(progressText)
                }
            }
            MobileMediaListItem(
                key = item.key,
                title = item.name,
                subtitle = sub,
                posterUrl = item.pic,
            )
        },
        wallpaperBitmap = wallpaperBitmap,
        onBack = onBack,
        onItemClick = { clicked ->
            historyItems.firstOrNull { it.key == clicked.key }?.let { item ->
                bridge.openHistoryItem(item, onOpenSearch, onOpenDetail)
            }
        },
        onDeleteSelected = { keys ->
            val targets = historyItems.filter { it.key in keys }
            scope.launch {
                bridge.deleteHistoryItems(targets)
                historyItems = bridge.loadHistory()
            }
        },
    )
}

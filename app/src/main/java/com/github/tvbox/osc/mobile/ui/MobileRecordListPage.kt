package com.github.tvbox.osc.mobile.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bumptech.glide.Glide
import com.github.tvbox.osc.R
import com.github.tvbox.osc.mobile.design.MobileCard
import com.github.tvbox.osc.util.ImgUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BookmarkSelected
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.MultiSelect
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class MobileMediaListItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val posterUrl: String,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MobileRecordListPage(
    title: String,
    emptyTitle: String,
    emptyIcon: VariableSymbol = MiuixIcons.Symbol.BookmarkSelected,
    deleteDialogTitle: String,
    deleteItemUnit: String,
    items: List<MobileMediaListItem>,
    wallpaperBitmap: ImageBitmap? = null,
    onBack: () -> Unit,
    onItemClick: (MobileMediaListItem) -> Unit,
    onDeleteSelected: (Set<String>) -> Unit,
) {
    val backDescription = stringResource(R.string.back_action)
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val activeCardBackdrop = if (wallpaperBitmap != null) wallpaperBackdrop else null
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedKeys = emptySet()
    }

    fun toggleSelect(key: String) {
        selectedKeys = if (key in selectedKeys) {
            selectedKeys - key
        } else {
            selectedKeys + key
        }
    }

    // Predictive/system back exits selection mode first instead of leaving the page.
    BackHandler(enabled = isSelectionMode) {
        exitSelectionMode()
    }

    val allSelected = items.isNotEmpty() && selectedKeys.size == items.size

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.navigationBars,
        containerColor = Color.Transparent,
        topBar = {
            val topTitle = if (isSelectionMode) {
                "已选择 ${selectedKeys.size} 项"
            } else {
                title
            }
            MobileTopAppBar(
                title = topTitle,
                backdrop = backdrop,
                isContentScrolled = listState.canScrollBackward,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    GlassIconButton(
                        onClick = {
                            if (isSelectionMode) {
                                exitSelectionMode()
                            } else {
                                onBack()
                            }
                        },
                        backdrop = backdrop,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(
                                if (isSelectionMode) {
                                    MiuixIcons.Symbol.Close1
                                } else {
                                    MiuixIcons.Symbol.ChevronBackward
                                },
                            ),
                            contentDescription = backDescription,
                        )
                    }
                },
                actions = {
                    if (items.isNotEmpty()) {
                        GlassIconButton(
                            onClick = {
                                if (!isSelectionMode) {
                                    isSelectionMode = true
                                    selectedKeys = emptySet()
                                } else {
                                    selectedKeys = if (allSelected) {
                                        emptySet()
                                    } else {
                                        items.map { it.key }.toSet()
                                    }
                                }
                            },
                            backdrop = backdrop,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(
                                    if (isSelectionMode) {
                                        MiuixIcons.Symbol.SelectAll
                                    } else {
                                        MiuixIcons.Symbol.MultiSelect
                                    },
                                ),
                                contentDescription = if (isSelectionMode) "全选" else "多选",
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = isSelectionMode && selectedKeys.isNotEmpty(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                FloatingActionButton(
                    onClick = { showDeleteConfirm = true },
                    containerColor = MiuixTheme.colorScheme.error,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                        contentDescription = "删除所选",
                        tint = Color.White,
                    )
                }
            }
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

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .consumeWindowInsets(innerPadding)
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(emptyIcon),
                            contentDescription = emptyTitle,
                            modifier = Modifier.size(56.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                        )
                        Text(
                            text = emptyTitle,
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .consumeWindowInsets(innerPadding),
                    state = listState,
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 4.dp,
                        bottom = innerPadding.calculateBottomPadding() + if (isSelectionMode) 88.dp else 12.dp,
                    ),
                ) {
                    items(items, key = { item -> item.key }) { item ->
                        val checked = item.key in selectedKeys
                        MobileCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 10.dp),
                            wallpaperBackdrop = activeCardBackdrop,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) {
                                                toggleSelect(item.key)
                                            } else {
                                                onItemClick(item)
                                            }
                                        },
                                        onLongClick = {
                                            if (!isSelectionMode) {
                                                isSelectionMode = true
                                                selectedKeys = setOf(item.key)
                                            } else {
                                                toggleSelect(item.key)
                                            }
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MediaPosterThumbnail(url = item.posterUrl)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = item.title.ifBlank { "未命名节目" },
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.subtitle.isNotBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelectionMode) {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Checkbox(
                                        state = ToggleableState(checked),
                                        onClick = { toggleSelect(item.key) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        TvBoxGlassConfirmDialog(
            show = showDeleteConfirm,
            title = deleteDialogTitle,
            message = "是否确认删除选中的 ${selectedKeys.size} 条$deleteItemUnit？",
            cancelLabel = "取消",
            confirmLabel = "删除",
            destructive = true,
            backdrop = backdrop,
            onConfirm = {
                val keysToDelete = selectedKeys
                showDeleteConfirm = false
                exitSelectionMode()
                onDeleteSelected(keysToDelete)
            },
            onDismissRequest = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun MediaPosterThumbnail(url: String) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = url) {
        if (url.isBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val model = ImgUtil.getImageModel(url) ?: return@withContext null
            runCatching {
                Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(model)
                    .submit(160, 220)
                    .get()
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MiuixTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

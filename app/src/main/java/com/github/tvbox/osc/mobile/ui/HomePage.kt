package com.github.tvbox.osc.mobile.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bumptech.glide.Glide
import com.github.tvbox.osc.R
import com.github.tvbox.osc.mobile.data.HomeCategoryPageState
import com.github.tvbox.osc.mobile.data.HomeCategoryUi
import com.github.tvbox.osc.mobile.data.HomeVodItemUi
import com.github.tvbox.osc.mobile.data.MobileHomeBridge
import com.github.tvbox.osc.mobile.design.MobileCard
import com.github.tvbox.osc.util.ImgUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppData
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.PageUp
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomePage(
    bridge: MobileHomeBridge,
    wallpaperBitmap: ImageBitmap? = null,
    onOpenLive: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (String) -> Unit = {},
    onOpenDetail: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    pagePadding: PaddingValues = PaddingValues(0.dp),
) {
    val uiState by bridge.state.collectAsState()
    val barTitle = uiState.sourceName.ifBlank { "未配置数据源" }
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val activeCardBackdrop = if (wallpaperBitmap != null) wallpaperBackdrop else null
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val coroutineScope = rememberCoroutineScope()

    val gridStates = remember { mutableStateMapOf<String, LazyGridState>() }
    val selectedCategory = uiState.selectedCategory
    val selectedCategoryId = selectedCategory?.id.orEmpty()
    val activeGridState = gridStates[selectedCategoryId]
        ?: remember(selectedCategoryId) { LazyGridState() }.also { state ->
            if (selectedCategoryId.isNotEmpty()) {
                gridStates[selectedCategoryId] = state
            }
        }

    var showFilterDialog by remember { mutableStateOf(false) }
    var showSourcePicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        bridge.ensureLoaded()
    }

    val categoryTabs = remember(uiState.categories) {
        val counts = mutableMapOf<String, Int>()
        uiState.categories.map { category ->
            val label = category.name.ifBlank { category.id }
            val seen = counts.getOrDefault(label, 0)
            counts[label] = seen + 1
            label + "\u2060".repeat(seen)
        }
    }
    val selectedIndex = uiState.selectedCategoryIndex.coerceIn(0, uiState.categories.lastIndex.coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { uiState.categories.size.coerceAtLeast(1) },
    )

    LaunchedEffect(pagerState.currentPage, uiState.categories) {
        uiState.categories.getOrNull(pagerState.currentPage)
            ?.takeIf { it.id != uiState.selectedCategoryId }
            ?.let { bridge.selectCategory(it.id) }
    }

    val showScrollToTop by remember(activeGridState) {
        derivedStateOf { activeGridState.firstVisibleItemIndex > 2 }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (showScrollToTop && uiState.categories.isNotEmpty()) {
                GlassFloatingActionButton(
                    onClick = {
                        coroutineScope.launch { activeGridState.animateScrollToItem(0) }
                    },
                    modifier = Modifier.padding(bottom = pagePadding.calculateBottomPadding()),
                    backdrop = backdrop,
                    size = GlassFloatingActionButtonDefaults.Size,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.PageUp),
                        contentDescription = "回到顶部",
                    )
                }
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        topBar = {
            MobileTopAppBar(
                title = barTitle,
                backdrop = backdrop,
                isContentScrolled = activeGridState.canScrollBackward,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (selectedCategory != null && selectedCategory.filters.isNotEmpty()) {
                        GlassIconButton(
                            onClick = { showFilterDialog = true },
                            backdrop = backdrop,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Filter),
                                contentDescription = "筛选",
                                tint = if (selectedCategory.activeFilterCount > 0) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurface
                                },
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    GlassIconButton(
                        onClick = {
                            bridge.refreshAvailableSources()
                            showSourcePicker = true
                        },
                        backdrop = backdrop,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.AppData),
                            contentDescription = "切换首页数据源",
                        )
                    }
                },
                bottomContent = {
                    if (categoryTabs.isNotEmpty()) {
                        GlassScrollableTabRow(
                            tabs = categoryTabs,
                            selectedIndex = pagerState.currentPage.coerceIn(0, categoryTabs.lastIndex),
                            onSelect = { index ->
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                                uiState.categories.getOrNull(index)?.let {
                                    bridge.selectCategory(it.id)
                                }
                            },
                            backdrop = backdrop,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 10.dp,
                            ),
                            modifier = Modifier.fillMaxWidth(),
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(wallpaperBackdrop),
            ) {
                MobilePageBackground(wallpaperBitmap)
            }

            val contentPadding = PaddingValues(
                start = innerPadding.calculateLeftPadding(layoutDirection) +
                    pagePadding.calculateLeftPadding(layoutDirection) + 12.dp,
                top = innerPadding.calculateTopPadding() + pagePadding.calculateTopPadding() + 8.dp,
                end = innerPadding.calculateRightPadding(layoutDirection) +
                    pagePadding.calculateRightPadding(layoutDirection) + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + pagePadding.calculateBottomPadding() + 16.dp,
            )

            when {
                !uiState.isConfigured -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(innerPadding)
                            .padding(contentPadding),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        MobileCard(
                            modifier = Modifier.fillMaxWidth(),
                            wallpaperBackdrop = activeCardBackdrop,
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "尚未配置视频数据源",
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Button(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_open_settings),
                                        style = MiuixTheme.textStyles.button,
                                        color = MiuixTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.isLoadingSort && uiState.categories.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.sortError != null && uiState.categories.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(innerPadding)
                            .padding(contentPadding),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        MobileCard(
                            modifier = Modifier.fillMaxWidth(),
                            wallpaperBackdrop = activeCardBackdrop,
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = uiState.sortError.orEmpty(),
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Button(
                                    onClick = { bridge.ensureLoaded(forceRefresh = true) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                ) {
                                    Text(
                                        text = "重新加载",
                                        style = MiuixTheme.textStyles.button,
                                        color = MiuixTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    val activePageState = uiState.categoryStates[selectedCategoryId] ?: HomeCategoryPageState()
                    val isRefreshing = uiState.isLoadingSort || (activePageState.isLoading && activePageState.items.isNotEmpty())
                    val pullToRefreshState = rememberPullToRefreshState()
                    val refreshInsetPadding = PaddingValues(
                        start = innerPadding.calculateLeftPadding(layoutDirection) +
                            pagePadding.calculateLeftPadding(layoutDirection),
                        top = innerPadding.calculateTopPadding() + pagePadding.calculateTopPadding(),
                        end = innerPadding.calculateRightPadding(layoutDirection) +
                            pagePadding.calculateRightPadding(layoutDirection),
                        bottom = innerPadding.calculateBottomPadding() + pagePadding.calculateBottomPadding(),
                    )
                    PullToRefresh(
                        isRefreshing = isRefreshing,
                        onRefresh = { bridge.refreshCurrentCategory() },
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(innerPadding),
                        pullToRefreshState = pullToRefreshState,
                        contentPadding = refreshInsetPadding,
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 0,
                            userScrollEnabled = uiState.categories.size > 1,
                        ) { pageIndex ->
                            val category = uiState.categories.getOrNull(pageIndex) ?: return@HorizontalPager
                            val pageState = uiState.categoryStates[category.id] ?: HomeCategoryPageState()
                            val pageGridState = gridStates[category.id]
                                ?: remember(category.id) { LazyGridState() }.also {
                                    gridStates[category.id] = it
                                }

                            HomeCategoryGrid(
                                category = category,
                                pageState = pageState,
                                gridState = pageGridState,
                                scrollBehavior = scrollBehavior,
                                contentPadding = contentPadding,
                                wallpaperBackdrop = activeCardBackdrop,
                                onItemClick = { bridge.openDetail(it, onOpenSearch, onOpenDetail) },
                                onLoadMore = { bridge.loadMoreCurrentCategory() },
                                onRetry = { bridge.refreshCurrentCategory() },
                            )
                        }
                    }
                }
            }
        }

        if (selectedCategory != null) {
            HomeFilterDialog(
                show = showFilterDialog && selectedCategory.filters.isNotEmpty(),
                category = selectedCategory,
                backdrop = backdrop,
                onApply = { updated ->
                    showFilterDialog = false
                    bridge.applyFilters(selectedCategory.id, updated)
                },
                onDismissRequest = { showFilterDialog = false },
            )
        }

        TvBoxGlassSingleChoiceDialog(
            show = showSourcePicker,
            title = "切换首页数据源",
            choices = uiState.availableSources.map { source ->
                TvBoxGlassChoice(
                    key = source.key,
                    title = source.name,
                )
            },
            selectedKey = uiState.sourceKey,
            backdrop = backdrop,
            onSelected = { key ->
                showSourcePicker = false
                bridge.switchHomeSource(key)
            },
            onDismissRequest = { showSourcePicker = false },
        )
    }
}

@Composable
private fun HomeCategoryGrid(
    category: HomeCategoryUi,
    pageState: HomeCategoryPageState,
    gridState: LazyGridState,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior,
    contentPadding: PaddingValues,
    wallpaperBackdrop: Backdrop?,
    onItemClick: (HomeVodItemUi) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val shouldLoadMore by remember(gridState, pageState.canLoadMore) {
        derivedStateOf {
            pageState.canLoadMore &&
                gridState.layoutInfo.totalItemsCount > 0 &&
                (gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >=
                gridState.layoutInfo.totalItemsCount - 3
        }
    }

    LaunchedEffect(shouldLoadMore, category.id) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    when {
        pageState.isLoading && pageState.items.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        pageState.errorMessage != null && pageState.items.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                MobileCard(
                    modifier = Modifier.fillMaxWidth(),
                    wallpaperBackdrop = wallpaperBackdrop,
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = pageState.errorMessage.orEmpty(),
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "重试",
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                }
            }
        }

        pageState.loaded && pageState.items.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                MobileCard(
                    modifier = Modifier.fillMaxWidth(),
                    wallpaperBackdrop = wallpaperBackdrop,
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Text(
                        text = "当前分类暂无内容",
                        style = MiuixTheme.textStyles.body1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        else -> {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(
                    items = pageState.items,
                    key = { index, item -> "${index}|${item.sourceKey}|${item.vodId}" },
                ) { _, item ->
                    HomeVodPosterCard(
                        item = item,
                        onClick = { onItemClick(item) },
                    )
                }

                if (pageState.isLoadingMore) {
                    item(
                        key = "loading_more",
                        span = { GridItemSpan(3) },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeVodPosterCard(
    item: HomeVodItemUi,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(10.dp))
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        ) {
            HomePosterImage(url = item.pic)
            if (item.note.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = item.note,
                        style = MiuixTheme.textStyles.footnote1,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            text = item.name.ifBlank { "未命名影片" },
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomePosterImage(url: String) {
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
                    .submit(270, 360)
                    .get()
            }.getOrNull()
        }
    }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeFilterDialog(
    show: Boolean,
    category: HomeCategoryUi,
    backdrop: Backdrop,
    onApply: (Map<String, String>) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var draft by remember(show, category.id, category.filterSelect) {
        mutableStateOf(category.filterSelect)
    }

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        progressiveBlur = true,
        title = "${category.name}筛选",
        startAction = {
            GlassIconButton(
                onClick = { draft = emptyMap() },
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                    contentDescription = "重置",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
        endAction = {
            GlassIconButton(
                onClick = { onApply(draft) },
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = "确定",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { headerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                top = headerPadding.calculateTopPadding(),
                bottom = 24.dp,
            ),
        ) {
            item(key = "filter-groups") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(14.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        category.filters.forEach { group ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = group.name,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                val currentVal = draft[group.key].orEmpty()
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterOptionChip(
                                        label = "全部",
                                        selected = currentVal.isBlank(),
                                        onClick = { draft = draft - group.key },
                                    )
                                    group.options.forEach { option ->
                                        val selected = currentVal == option.value
                                        FilterOptionChip(
                                            label = option.name,
                                            selected = selected,
                                            onClick = {
                                                draft = if (selected) {
                                                    draft - group.key
                                                } else {
                                                    draft + (group.key to option.value)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) {
        MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.outline.copy(alpha = 0.2f)
    }
    val textColor = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
        )
    }
}

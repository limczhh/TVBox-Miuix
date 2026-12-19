package com.github.tvbox.osc.mobile.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.bumptech.glide.Glide
import com.github.tvbox.osc.mobile.data.MobileSearchBridge
import com.github.tvbox.osc.mobile.data.SearchResultItemUi
import com.github.tvbox.osc.util.ImgUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SearchPage(
    bridge: MobileSearchBridge,
    wallpaperBitmap: ImageBitmap?,
    initialQuery: String = "",
    onBack: () -> Unit,
    onOpenDetail: (String, String, String, String) -> Unit = { _, _, _, _ -> },
) {
    val uiState by bridge.state.collectAsState()
    val backdrop = rememberLayerBackdrop()
    val idleListState = rememberLazyListState()
    val suggestListState = rememberLazyListState()
    val resultListState = rememberLazyListState()
    val textFieldState = rememberTextFieldState(initialText = initialQuery)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val filterAnchor = rememberGlassPopupAnchor()

    var isSearchFocused by remember { mutableStateOf(false) }
    var showSourceFilter by remember { mutableStateOf(false) }

    fun resetToInitialState() {
        showSourceFilter = false
        textFieldState.edit { replace(0, length, "") }
        bridge.clearSuggestions()
        bridge.cancelSearch(clearResults = true)
    }

    fun executeSearch(keyword: String) {
        val target = keyword.trim()
        if (target.isEmpty()) return
        if (textFieldState.text.toString() != target) {
            textFieldState.edit {
                replace(0, length, target)
            }
        }
        focusManager.clearFocus()
        keyboardController?.hide()
        bridge.search(target)
    }

    LaunchedEffect(initialQuery) {
        bridge.initialize()
        if (initialQuery.isNotBlank()) {
            executeSearch(initialQuery)
        } else {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    DisposableEffect(bridge) {
        onDispose {
            bridge.cancelSearch(clearResults = false)
        }
    }

    val trimmedQuery = textFieldState.text.toString().trim()

    LaunchedEffect(isSearchFocused) {
        if (isSearchFocused && uiState.hasSearched) {
            showSourceFilter = false
            bridge.cancelSearch(clearResults = true)
        }
    }

    LaunchedEffect(trimmedQuery, isSearchFocused, uiState.hasSearched) {
        if (trimmedQuery.isNotEmpty() && (!uiState.hasSearched || isSearchFocused)) {
            delay(200)
            bridge.loadSuggestions(trimmedQuery)
        } else if (trimmedQuery.isEmpty()) {
            bridge.clearSuggestions()
        }
    }

    val isResultView = uiState.hasSearched && !isSearchFocused

    BackHandler(enabled = showSourceFilter || uiState.folderDepth > 0 || isResultView) {
        when {
            showSourceFilter -> showSourceFilter = false
            uiState.folderDepth > 0 -> bridge.navigateFolderUp()
            isResultView -> resetToInitialState()
        }
    }

    val activeListState = when {
        isResultView -> resultListState
        trimmedQuery.isNotEmpty() -> suggestListState
        else -> idleListState
    }
    val hasBackdropBehind = activeListState.canScrollBackward || wallpaperBitmap != null
    val topBarBackdrop = if (hasBackdropBehind) backdrop else null
    val topBarSurfaceAlpha = if (hasBackdropBehind) 1f else 0f
    val filterEntries = remember(uiState.sources) {
        val checkedCount = uiState.sources.count { it.checked }
        listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "全选",
                        onClick = {
                            bridge.updateCheckedSources(uiState.sources.mapTo(linkedSetOf()) { it.key })
                        },
                    ),
                    DropdownItem(
                        text = "全不选",
                        onClick = {
                            bridge.updateCheckedSources(emptySet())
                        },
                    ),
                ),
            ),
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "选择搜索源",
                        summary = "$checkedCount/${uiState.sources.size}",
                        children = uiState.sources.map { source ->
                            DropdownItem(
                                text = source.name,
                                selected = source.checked,
                                onClick = {
                                    val currentKeys = uiState.sources
                                        .filter { it.checked }
                                        .mapTo(linkedSetOf()) { it.key }
                                    val nextKeys = if (source.checked) {
                                        currentKeys - source.key
                                    } else {
                                        currentKeys + source.key
                                    }
                                    bridge.updateCheckedSources(nextKeys)
                                },
                            )
                        },
                    ),
                ),
            ),
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop),
            ) {
                MobilePageBackground(wallpaperBitmap = wallpaperBitmap)

                val topHeaderPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 62.dp
                val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp

                when {
                    isResultView -> {
                        val displayResults = uiState.filteredResults
                        LazyColumn(
                            state = resultListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = topHeaderPadding,
                                bottom = bottomInset,
                            ),
                        ) {
                            if (uiState.isFolderLoading) {
                                item(key = "folder_loading_status") {
                                    Text(
                                        text = "正在加载文件夹...",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                                    )
                                }
                            } else if (uiState.isSearching) {
                                item(key = "searching_status") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "正在搜索“${uiState.query}” (${uiState.completedSites}/${uiState.totalSites})",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "停止",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { bridge.cancelSearch(clearResults = false) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            if (uiState.sourceCounts.isNotEmpty()) {
                                item(key = "source_filters") {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        item(key = "filter_all") {
                                            SearchFilterPill(
                                                label = "全部 (${uiState.results.size})",
                                                selected = uiState.selectedSourceFilter.isBlank(),
                                                onClick = { bridge.selectSourceFilter("") },
                                            )
                                        }
                                        items(uiState.sourceCounts, key = { it.sourceKey }) { sourceCount ->
                                            SearchFilterPill(
                                                label = "${sourceCount.sourceName} (${sourceCount.count})",
                                                selected = uiState.selectedSourceFilter == sourceCount.sourceKey,
                                                onClick = { bridge.selectSourceFilter(sourceCount.sourceKey) },
                                            )
                                        }
                                    }
                                }
                            }

                            if (displayResults.isEmpty() && !uiState.isSearching) {
                                item(key = "empty_result") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = uiState.statusMessage ?: "未搜索到相关内容",
                                            style = MiuixTheme.textStyles.body1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = displayResults,
                                    key = { index, item -> "${index}|${item.sourceKey}|${item.vodId}|${item.name}" },
                                ) { index, item ->
                                    SearchResultRow(
                                        item = item,
                                        showDivider = index < displayResults.lastIndex,
                                        onClick = { bridge.openResult(item, onOpenDetail) },
                                    )
                                }
                            }
                        }
                    }

                    trimmedQuery.isNotEmpty() -> {
                        LazyColumn(
                            state = suggestListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = topHeaderPadding,
                                bottom = bottomInset,
                            ),
                        ) {
                            items(
                                items = uiState.suggestions,
                                key = { it },
                            ) { suggestion ->
                                SuggestionRow(
                                    text = suggestion,
                                    highlightQuery = trimmedQuery,
                                    onClick = { executeSearch(suggestion) },
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = idleListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = topHeaderPadding,
                                bottom = bottomInset,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (uiState.history.isNotEmpty()) {
                                item(key = "history_section") {
                                    SearchHistorySection(
                                        history = uiState.history,
                                        onClear = { bridge.clearHistory() },
                                        onSelect = { executeSearch(it) },
                                    )
                                }
                            }
                            item(key = "hot_section") {
                                HotWordsSection(
                                    hotWords = uiState.hotWords,
                                    loading = uiState.hotWordsLoading,
                                    onRefresh = { bridge.loadHotWords() },
                                    onSelect = { executeSearch(it) },
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassTopAppBarDefaults.bandBrush(MiuixTheme.colorScheme.surface)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                GlassIconButton(
                    onClick = {
                        when {
                            isResultView && uiState.folderDepth > 0 -> bridge.navigateFolderUp()
                            isResultView -> resetToInitialState()
                            else -> onBack()
                        }
                    },
                    backdrop = topBarBackdrop,
                    surfaceAlpha = topBarSurfaceAlpha,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                        contentDescription = "返回",
                    )
                }

                val pillShape = RoundedCornerShape(22.dp)
                val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
                val pillFillColor = if (hasBackdropBehind) {
                    MiuixTheme.colorScheme.surfaceContainer.copy(
                        alpha = if (isDark) 0.62f else 0.76f,
                    )
                } else {
                    MiuixTheme.colorScheme.surfaceContainerHigh
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(pillShape)
                        .let { mod ->
                            if (hasBackdropBehind) {
                                mod
                                    .textureBlur(
                                        backdrop = backdrop,
                                        shape = pillShape,
                                        blurRadius = 36f,
                                    )
                                    .border(
                                        width = 0.75.dp,
                                        color = Color.White.copy(alpha = if (isDark) 0.14f else 0.45f),
                                        shape = pillShape,
                                    )
                            } else {
                                mod
                            }
                        }
                        .background(pillFillColor)
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(18.dp),
                    )
                    BasicTextField(
                        state = textFieldState,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { isSearchFocused = it.isFocused },
                        textStyle = MiuixTheme.textStyles.body1.copy(
                            color = MiuixTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = KeyboardActionHandler {
                            executeSearch(textFieldState.text.toString())
                        },
                        decorator = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (textFieldState.text.isEmpty()) {
                                    Text(
                                        text = "请输入要搜索的内容",
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    if (textFieldState.text.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                textFieldState.edit { replace(0, length, "") }
                                if (uiState.hasSearched) {
                                    bridge.cancelSearch(clearResults = true)
                                }
                                runCatching { focusRequester.requestFocus() }
                                keyboardController?.show()
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                                contentDescription = "清空",
                                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (!isResultView) {
                    GlassIconButton(
                        onClick = { showSourceFilter = true },
                        modifier = Modifier.glassPopupAnchor(
                            anchor = filterAnchor,
                            cornerRadius = 22.dp,
                            floating = true,
                        ),
                        backdrop = topBarBackdrop,
                        surfaceAlpha = topBarSurfaceAlpha,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Filter),
                            contentDescription = "筛选搜索源",
                            modifier = Modifier.glassPopupAnchorContent(filterAnchor),
                        )
                    }
                }
                }
            }

            GlassIconDropdownMenu(
                show = showSourceFilter && !isResultView,
                onDismissRequest = { showSourceFilter = false },
                anchor = filterAnchor,
                anchorContent = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Filter),
                        contentDescription = null,
                    )
                },
                entries = filterEntries,
                backdrop = backdrop,
                sizing = GlassPopupSizing(
                    minWidth = 200.dp,
                    maxWidth = 200.dp,
                ),
                collapseOnSelection = false,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchHistorySection(
    history: List<String>,
    onClear: () -> Unit,
    onSelect: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SmallTitle(text = "搜索历史")
            Text(
                text = "清空",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = 20.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClear)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            history.forEach { keyword ->
                SearchTagChip(
                    text = keyword,
                    onClick = { onSelect(keyword) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HotWordsSection(
    hotWords: List<String>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onSelect: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SmallTitle(text = "热门搜索")
            Text(
                text = if (loading) "加载中..." else "刷新",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = 20.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !loading, onClick = onRefresh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            hotWords.forEach { word ->
                SearchTagChip(
                    text = word,
                    onClick = { onSelect(word) },
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    text: String,
    highlightQuery: String,
    onClick: () -> Unit,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val annotatedText = remember(text, highlightQuery, primaryColor) {
        buildAnnotatedString {
            if (highlightQuery.isBlank()) {
                append(text)
            } else {
                var startIndex = 0
                while (startIndex < text.length) {
                    val matchIndex = text.indexOf(
                        string = highlightQuery,
                        startIndex = startIndex,
                        ignoreCase = true,
                    )
                    if (matchIndex < 0) {
                        append(text.substring(startIndex))
                        break
                    }
                    if (matchIndex > startIndex) {
                        append(text.substring(startIndex, matchIndex))
                    }
                    withStyle(
                        SpanStyle(
                            color = primaryColor,
                            fontWeight = FontWeight.Medium,
                        ),
                    ) {
                        append(text.substring(matchIndex, matchIndex + highlightQuery.length))
                    }
                    startIndex = matchIndex + highlightQuery.length
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = annotatedText,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun SearchTagChip(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchFilterPill(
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

@Composable
private fun SearchResultRow(
    item: SearchResultItemUi,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SearchPosterThumbnail(url = item.pic)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.name.ifBlank { "未命名影片" },
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    if (item.sourceName.isNotBlank()) add(item.sourceName)
                    if (item.isFolder) add("文件夹")
                    if (item.note.isNotBlank()) add(item.note)
                    if (item.type.isNotBlank()) add(item.type)
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun SearchPosterThumbnail(url: String) {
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
                    .submit(180, 240)
                    .get()
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 64.dp)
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

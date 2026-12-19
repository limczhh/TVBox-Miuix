package com.github.tvbox.osc.mobile.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.BuildConfig
import com.github.tvbox.osc.R
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.mobile.data.TvBoxSettingsBridge
import com.github.tvbox.osc.mobile.design.MobileCard
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private sealed interface ActiveSettingsOverlay {
    data object ApiConfig : ActiveSettingsOverlay
    data object ApiHistory : ActiveSettingsOverlay
    data object LiveApiHistory : ActiveSettingsOverlay
    data object ApiLines : ActiveSettingsOverlay
    data object HomeSource : ActiveSettingsOverlay
    data object DanmuApi : ActiveSettingsOverlay
    data object ClearCacheConfirm : ActiveSettingsOverlay
    data object Backup : ActiveSettingsOverlay
    data class RestoreBackupConfirm(val dirName: String) : ActiveSettingsOverlay
    data class Message(val title: String, val message: String) : ActiveSettingsOverlay
}

@Composable
fun SettingsPage(
    bridge: TvBoxSettingsBridge,
    wallpaperBitmap: ImageBitmap? = null,
    onBack: () -> Unit,
    onWallpaperChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val pageTitle = stringResource(R.string.settings_title)
    val backDescription = stringResource(R.string.back_action)
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val activeCardBackdrop = if (wallpaperBitmap != null) wallpaperBackdrop else null
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    var uiState by remember { mutableStateOf(bridge.loadState()) }
    var activeOverlay by remember { mutableStateOf<ActiveSettingsOverlay?>(null) }
    var backups by remember { mutableStateOf(emptyList<String>()) }
    var hasStoragePermission by remember { mutableStateOf(bridge.hasStoragePermission()) }

    var vodDraft by remember { mutableStateOf(TextFieldValue(uiState.apiUrl)) }
    var liveDraft by remember { mutableStateOf(TextFieldValue(uiState.liveUrl)) }
    var danmuDraft by remember { mutableStateOf(TextFieldValue(uiState.danmuApiCustom)) }
    var pickingLocalLive by remember { mutableStateOf(false) }

    LaunchedEffect(bridge) {
        if (uiState.apiUrl.isNotBlank() && uiState.homeSources.isEmpty()) {
            bridge.reloadApiConfig(useCache = true) { refreshed ->
                uiState = refreshed
            }
        }
    }

    DisposableEffect(bridge) {
        val subscriber = object {
            @Subscribe(threadMode = ThreadMode.MAIN)
            fun onRefresh(event: RefreshEvent) {
                when (event.type) {
                    RefreshEvent.TYPE_API_URL_CHANGE -> {
                        val url = event.obj as? String ?: return
                        vodDraft = TextFieldValue(url, TextRange(url.length))
                        liveDraft = TextFieldValue(url, TextRange(url.length))
                        uiState = bridge.loadState()
                    }
                    RefreshEvent.TYPE_LIVE_API_URL_CHANGE -> {
                        val url = event.obj as? String ?: return
                        liveDraft = TextFieldValue(url, TextRange(url.length))
                        uiState = bridge.loadState()
                    }
                }
            }
        }
        EventBus.getDefault().register(subscriber)
        onDispose {
            runCatching { EventBus.getDefault().unregister(subscriber) }
        }
    }

    val localConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val localApi = bridge.uriToLocalClanApi(uri)
            if (!localApi.isNullOrBlank()) {
                val tf = TextFieldValue(text = localApi, selection = TextRange(localApi.length))
                if (pickingLocalLive) {
                    liveDraft = tf
                } else {
                    vodDraft = tf
                }
            } else {
                Toast.makeText(context, "读取本地配置失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val nextEntryOptions = remember { listOf("点播", "直播") }
    val homeRecOptions = remember { listOf("豆瓣热播", "站点推荐", "观看历史") }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.navigationBars,
        containerColor = Color.Transparent,
        topBar = {
            MobileTopAppBar(
                title = pageTitle,
                backdrop = backdrop,
                isContentScrolled = listState.canScrollBackward,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    GlassIconButton(
                        onClick = onBack,
                        backdrop = backdrop,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                            contentDescription = backDescription,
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .consumeWindowInsets(innerPadding),
                state = listState,
                contentPadding = innerPadding,
            ) {
                item(key = "group-source-title") {
                    SmallTitle(text = "源与首页")
                }
                item(key = "group-source-card") {
                    MobileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        wallpaperBackdrop = activeCardBackdrop,
                    ) {
                        ArrowPreference(
                            title = "配置地址",
                            summary = uiState.apiUrl.ifBlank { "未配置" },
                            onClick = {
                                vodDraft = TextFieldValue(
                                    text = uiState.apiUrl,
                                    selection = TextRange(uiState.apiUrl.length),
                                )
                                liveDraft = TextFieldValue(
                                    text = uiState.liveUrl,
                                    selection = TextRange(uiState.liveUrl.length),
                                )
                                activeOverlay = ActiveSettingsOverlay.ApiConfig
                            },
                        )
                        if (uiState.showApiLine) {
                            ArrowPreference(
                                title = "线路选择",
                                summary = uiState.selectedApiLineName.ifBlank { "选择多线路" },
                                onClick = {
                                    activeOverlay = ActiveSettingsOverlay.ApiLines
                                },
                            )
                        }
                        ArrowPreference(
                            title = "首页站源",
                            summary = uiState.homeSourceName.ifBlank { "暂无可选站源" },
                            onClick = {
                                if (uiState.homeSources.isEmpty()) {
                                    activeOverlay = ActiveSettingsOverlay.Message(
                                        title = "首页站源",
                                        message = "暂无可选站源，请先配置并加载点播地址。",
                                    )
                                } else {
                                    activeOverlay = ActiveSettingsOverlay.HomeSource
                                }
                            },
                        )
                        GlassDropdownPreference(
                            title = "首页推荐",
                            items = homeRecOptions,
                            selectedIndex = uiState.homeRecIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setHomeRec(index)
                            },
                            backdrop = backdrop,
                        )
                        GlassDropdownPreference(
                            title = "下次进入",
                            items = nextEntryOptions,
                            selectedIndex = if (uiState.defaultLoadLive) 1 else 0,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setDefaultLoadLive(index == 1)
                            },
                            backdrop = backdrop,
                        )
                    }
                }

                item(key = "group-search-history-title") {
                    SmallTitle(text = "搜索与历史")
                }
                item(key = "group-search-history-card") {
                    MobileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        wallpaperBackdrop = activeCardBackdrop,
                    ) {
                        SwitchPreference(
                            title = "历史合并",
                            checked = uiState.historyMerge,
                            onCheckedChange = { checked ->
                                uiState = bridge.setHistoryMerge(checked)
                            },
                        )
                        GlassDropdownPreference(
                            title = "历史记录",
                            items = uiState.historyNumOptions,
                            selectedIndex = uiState.selectedHistoryNumIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setHistoryNum(index)
                            },
                            backdrop = backdrop,
                        )
                    }
                }

                item(key = "group-player-title") {
                    SmallTitle(text = "播放与弹幕")
                }
                item(key = "group-player-card") {
                    MobileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        wallpaperBackdrop = activeCardBackdrop,
                    ) {
                        GlassDropdownPreference(
                            title = "播放器",
                            items = uiState.playerOptions.map { it.name },
                            selectedIndex = uiState.selectedPlayerIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setPlayerByIndex(index)
                            },
                            backdrop = backdrop,
                        )
                        GlassDropdownPreference(
                            title = "IJK解码方式",
                            items = uiState.ijkCodecOptions,
                            selectedIndex = uiState.selectedIjkCodecIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setIjkCodecByIndex(index)
                            },
                            backdrop = backdrop,
                        )
                        GlassDropdownPreference(
                            title = "画面缩放",
                            items = uiState.scaleOptions,
                            selectedIndex = uiState.selectedScaleIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setPlayScale(index)
                            },
                            backdrop = backdrop,
                        )
                        GlassDropdownPreference(
                            title = "渲染方式",
                            items = uiState.renderOptions,
                            selectedIndex = uiState.selectedRenderIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setPlayRender(index)
                            },
                            backdrop = backdrop,
                        )
                        SwitchPreference(
                            title = "自动换线",
                            checked = uiState.autoSwitchLine,
                            onCheckedChange = { checked ->
                                uiState = bridge.setAutoSwitchLine(checked)
                            },
                        )
                        SwitchPreference(
                            title = "去广告",
                            checked = uiState.m3u8Purify,
                            onCheckedChange = { checked ->
                                uiState = bridge.setM3u8Purify(checked)
                            },
                        )
                        SwitchPreference(
                            title = "IJK缓存",
                            checked = uiState.ijkCachePlay,
                            onCheckedChange = { checked ->
                                uiState = bridge.setIjkCachePlay(checked)
                            },
                        )
                        SwitchPreference(
                            title = "弹幕",
                            checked = uiState.danmuOpen,
                            onCheckedChange = { checked ->
                                uiState = bridge.setDanmuOpen(checked)
                            },
                        )
                        ArrowPreference(
                            title = "弹幕地址",
                            summary = uiState.danmuApiSummary,
                            onClick = {
                                danmuDraft = TextFieldValue(
                                    text = uiState.danmuApiCustom,
                                    selection = TextRange(uiState.danmuApiCustom.length),
                                )
                                activeOverlay = ActiveSettingsOverlay.DanmuApi
                            },
                        )
                    }
                }

                item(key = "group-network-appearance-title") {
                    SmallTitle(text = "网络与外观")
                }
                item(key = "group-network-appearance-card") {
                    MobileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        wallpaperBackdrop = activeCardBackdrop,
                    ) {
                        GlassDropdownPreference(
                            title = "安全DNS",
                            items = uiState.dnsOptions,
                            selectedIndex = uiState.selectedDnsIndex,
                            onSelectedIndexChange = { index ->
                                uiState = bridge.setDnsIndex(index)
                            },
                            backdrop = backdrop,
                        )
                        ArrowPreference(
                            title = "换张壁纸",
                            onClick = { bridge.downloadWallpaper(onWallpaperChanged) },
                        )
                        ArrowPreference(
                            title = "重置壁纸",
                            onClick = { bridge.resetWallpaper(onWallpaperChanged) },
                        )
                    }
                }

                item(key = "group-storage-about-title") {
                    SmallTitle(text = "存储与应用")
                }
                item(key = "group-storage-about-card") {
                    MobileCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        wallpaperBackdrop = activeCardBackdrop,
                    ) {
                        ArrowPreference(
                            title = "清空缓存",
                            onClick = {
                                activeOverlay = ActiveSettingsOverlay.ClearCacheConfirm
                            },
                        )
                        ArrowPreference(
                            title = "数据备份",
                            onClick = {
                                hasStoragePermission = bridge.hasStoragePermission()
                                backups = bridge.listBackups()
                                activeOverlay = ActiveSettingsOverlay.Backup
                            },
                        )
                        ArrowPreference(
                            title = "关于",
                            summary = "v${BuildConfig.VERSION_NAME}",
                            onClick = {
                                activeOverlay = ActiveSettingsOverlay.Message(
                                    title = "关于",
                                    message = "版本：${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n\n" +
                                        "本软件只提供聚合展示功能，所有资源来自网上，软件不参与任何制作、上传、储存、下载等内容。软件仅供学习参考，请于安装后24小时内删除。\n\n" +
                                        "上游出处：\nhttps://github.com/CatVodTVOfficial/TVBoxOSC\nhttps://github.com/q215613905/TVBoxOS",
                                )
                            },
                        )
                    }
                }
            }
        }

        // Single active dialog identity inside Scaffold so GlassDialog resolves the Scaffold popup host.
        TvBoxGlassApiDialog(
            show = activeOverlay is ActiveSettingsOverlay.ApiConfig,
            title = "配置地址",
            vodValue = vodDraft,
            liveValue = liveDraft,
            controlAddress = uiState.controlAddress,
            onVodValueChange = { vodDraft = it },
            onLiveValueChange = { liveDraft = it },
            onOpenVodHistory = {
                if (uiState.apiHistory.isEmpty()) {
                    Toast.makeText(context, "点播配置历史为空", Toast.LENGTH_SHORT).show()
                } else {
                    activeOverlay = ActiveSettingsOverlay.ApiHistory
                }
            },
            onPickLocalVod = {
                pickingLocalLive = false
                localConfigLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
            },
            onPickLocalLive = {
                pickingLocalLive = true
                localConfigLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
            },
            onOpenLiveHistory = {
                if (uiState.liveApiHistory.isEmpty()) {
                    Toast.makeText(context, "直播历史为空", Toast.LENGTH_SHORT).show()
                } else {
                    activeOverlay = ActiveSettingsOverlay.LiveApiHistory
                }
            },
            confirmLabel = "确认",
            cancelLabel = "取消",
            backdrop = backdrop,
            onConfirm = {
                uiState = bridge.saveApiConfig(vodDraft.text, liveDraft.text) { refreshed ->
                    uiState = refreshed
                }
                activeOverlay = null
            },
            onDismissRequest = { activeOverlay = null },
        )

        TvBoxGlassSingleChoiceDialog(
            show = activeOverlay is ActiveSettingsOverlay.ApiHistory,
            title = "点播配置历史",
            choices = uiState.apiHistory.map { url ->
                TvBoxGlassChoice(key = url, title = url)
            },
            selectedKey = vodDraft.text,
            backdrop = backdrop,
            onSelected = { selected ->
                vodDraft = TextFieldValue(selected, TextRange(selected.length))
                if (liveDraft.text.isBlank() || liveDraft.text == uiState.apiUrl) {
                    liveDraft = TextFieldValue(selected, TextRange(selected.length))
                }
                activeOverlay = ActiveSettingsOverlay.ApiConfig
            },
            onDelete = { target ->
                uiState = bridge.deleteApiHistory(target)
                if (uiState.apiHistory.isEmpty()) {
                    activeOverlay = ActiveSettingsOverlay.ApiConfig
                }
            },
            onDismissRequest = { activeOverlay = ActiveSettingsOverlay.ApiConfig },
        )

        TvBoxGlassSingleChoiceDialog(
            show = activeOverlay is ActiveSettingsOverlay.LiveApiHistory,
            title = "直播历史配置",
            choices = uiState.liveApiHistory.map { url ->
                TvBoxGlassChoice(key = url, title = url)
            },
            selectedKey = liveDraft.text,
            backdrop = backdrop,
            onSelected = { selected ->
                uiState = bridge.selectLiveApiHistory(selected)
                liveDraft = TextFieldValue(selected, TextRange(selected.length))
                activeOverlay = ActiveSettingsOverlay.ApiConfig
            },
            onDelete = { target ->
                uiState = bridge.deleteLiveApiHistory(target)
                if (uiState.liveApiHistory.isEmpty()) {
                    activeOverlay = ActiveSettingsOverlay.ApiConfig
                }
            },
            onDismissRequest = { activeOverlay = ActiveSettingsOverlay.ApiConfig },
        )

        TvBoxGlassSingleChoiceDialog(
            show = activeOverlay is ActiveSettingsOverlay.ApiLines,
            title = "线路选择",
            choices = uiState.apiLines.map { line ->
                TvBoxGlassChoice(key = line.url, title = line.name, summary = line.url)
            },
            selectedKey = uiState.selectedApiLineUrl,
            backdrop = backdrop,
            onSelected = { selectedUrl ->
                uiState = bridge.selectApiLine(selectedUrl) { refreshed ->
                    uiState = refreshed
                }
                activeOverlay = null
            },
            onDismissRequest = { activeOverlay = null },
        )

        TvBoxGlassSingleChoiceDialog(
            show = activeOverlay is ActiveSettingsOverlay.HomeSource,
            title = "请选择首页数据源",
            choices = uiState.homeSources.map { source ->
                TvBoxGlassChoice(key = source.key, title = source.name)
            },
            selectedKey = uiState.homeSourceKey,
            backdrop = backdrop,
            onSelected = { key ->
                uiState = bridge.selectHomeSource(key)
                activeOverlay = null
            },
            onDismissRequest = { activeOverlay = null },
        )

        TvBoxGlassTextInputDialog(
            show = activeOverlay is ActiveSettingsOverlay.DanmuApi,
            title = "弹幕地址",
            summary = "自定义弹幕接口地址；点击“默认”恢复内置或配置接口。",
            placeholder = uiState.danmuApiHint.ifBlank { "请输入弹幕搜索地址" },
            value = danmuDraft,
            onValueChange = { danmuDraft = it },
            confirmLabel = "确认",
            cancelLabel = "取消",
            secondaryLabel = "默认",
            onSecondary = {
                uiState = bridge.resetDanmuApiDefault()
                activeOverlay = null
            },
            backdrop = backdrop,
            onConfirm = {
                uiState = bridge.saveDanmuApi(danmuDraft.text)
                activeOverlay = null
            },
            onDismissRequest = { activeOverlay = null },
        )

        TvBoxGlassConfirmDialog(
            show = activeOverlay is ActiveSettingsOverlay.ClearCacheConfirm,
            title = "清空缓存",
            message = "将清理站点 Spider 缓存与本地临时缓存文件，不会删除配置、历史或收藏记录。",
            cancelLabel = "取消",
            confirmLabel = "确认清空",
            destructive = true,
            backdrop = backdrop,
            onConfirm = {
                activeOverlay = null
                bridge.clearCache {
                    uiState = bridge.loadState()
                }
            },
            onDismissRequest = { activeOverlay = null },
        )

        TvBoxGlassBackupDialog(
            show = activeOverlay is ActiveSettingsOverlay.Backup,
            backups = backups,
            hasStoragePermission = hasStoragePermission,
            backdrop = backdrop,
            onCreateBackup = {
                if (!bridge.hasStoragePermission()) {
                    bridge.requestStoragePermission {
                        hasStoragePermission = true
                        backups = bridge.createBackup()
                    }
                } else {
                    backups = bridge.createBackup()
                }
            },
            onRestoreBackup = { dirName ->
                activeOverlay = ActiveSettingsOverlay.RestoreBackupConfirm(dirName)
            },
            onDeleteBackup = { dirName ->
                backups = bridge.deleteBackup(dirName)
            },
            onRequestStoragePermission = {
                bridge.requestStoragePermission {
                    hasStoragePermission = true
                    backups = bridge.listBackups()
                }
            },
            onDismissRequest = { activeOverlay = null },
        )

        val restoreOverlay = activeOverlay as? ActiveSettingsOverlay.RestoreBackupConfirm
        TvBoxGlassConfirmDialog(
            show = restoreOverlay != null,
            title = "恢复备份",
            message = "将从 ${restoreOverlay?.dirName.orEmpty()} 恢复数据库与配置，完成后自动重启应用。",
            cancelLabel = "取消",
            confirmLabel = "确认恢复",
            destructive = false,
            backdrop = backdrop,
            onConfirm = {
                val target = restoreOverlay?.dirName
                activeOverlay = null
                if (!target.isNullOrBlank()) {
                    bridge.restoreBackup(target)
                }
            },
            onDismissRequest = { activeOverlay = ActiveSettingsOverlay.Backup },
        )

        val messageOverlay = activeOverlay as? ActiveSettingsOverlay.Message
        TvBoxGlassMessageDialog(
            show = messageOverlay != null,
            title = messageOverlay?.title.orEmpty(),
            message = messageOverlay?.message.orEmpty(),
            confirmLabel = "知道了",
            backdrop = backdrop,
            onDismissRequest = { activeOverlay = null },
        )
    }
}

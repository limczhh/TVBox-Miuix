package com.github.tvbox.osc.mobile.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import com.github.tvbox.osc.api.DanmakuApi
import com.github.tvbox.osc.bean.DanmuSearchResult
import com.github.tvbox.osc.bean.Subtitle
import com.github.tvbox.osc.bean.SubtitleData
import com.github.tvbox.osc.dlna.CastDevice
import com.github.tvbox.osc.dlna.CastVideo
import com.github.tvbox.osc.dlna.DLNACastManager
import com.github.tvbox.osc.player.thirdparty.RemoteTVBox
import com.github.tvbox.osc.viewmodel.SubtitleViewModel
import kotlinx.coroutines.delay
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.IOException
import java.net.URLEncoder

/**
 * 投屏设备选择面板（全屏使用右侧 FullscreenSideSheet，竖屏使用 GlassBottomSheet）
 */
@Composable
fun CastDeviceOverlay(
    show: Boolean,
    video: CastVideo?,
    isFullscreen: Boolean,
    backdrop: Backdrop?,
    onCastSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (isFullscreen) {
        if (show && video != null) {
            FullscreenSideSheet(
                onDismiss = onDismiss,
                scrollable = false,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CastDeviceContent(
                    video = video,
                    darkOverlayStyle = true,
                    onCastSuccess = {
                        onCastSuccess()
                        onDismiss()
                    },
                )
            }
        }
    } else {
        GlassBottomSheet(
            show = show && video != null,
            onDismissRequest = onDismiss,
            backdrop = backdrop,
            title = "投屏到设备",
        ) {
            if (video != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CastDeviceContent(
                        video = video,
                        darkOverlayStyle = false,
                        onCastSuccess = {
                            onCastSuccess()
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CastDeviceContent(
    video: CastVideo,
    darkOverlayStyle: Boolean,
    onCastSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val devices = remember { mutableStateListOf<CastDevice>() }
    var searchFinished by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    fun upsertDevice(device: CastDevice) {
        val key = "${device.type}:${device.id}"
        val idx = devices.indexOfFirst { "${it.type}:${it.id}" == key }
        if (idx >= 0) {
            devices[idx] = device
        } else {
            devices.add(device)
        }
    }

    DisposableEffect(refreshTrigger) {
        devices.clear()
        searchFinished = false

        // 搜索局域网 TVBox 设备
        val tvSearchThread = Thread {
            RemoteTVBox.searchAvalible(object : RemoteTVBox.SimpleCallback {
                override fun found(viewHost: String, end: Boolean) {
                    mainHandler.post {
                        upsertDevice(CastDevice.tvbox(viewHost))
                    }
                }

                override fun fail(all: Boolean, end: Boolean) = Unit
            })
        }
        tvSearchThread.start()

        // 搜索 DLNA 设备
        DLNACastManager.get().setDeviceListener {
            mainHandler.post {
                for (d in DLNACastManager.get().devices) {
                    upsertDevice(d)
                }
            }
        }
        DLNACastManager.get().init(context)
        val dlnaSearchRunnable = Runnable {
            DLNACastManager.get().search()
        }
        val finishRunnable = Runnable {
            searchFinished = true
        }
        mainHandler.postDelayed(dlnaSearchRunnable, 1000L)
        mainHandler.postDelayed(finishRunnable, 15_000L)

        onDispose {
            mainHandler.removeCallbacks(dlnaSearchRunnable)
            mainHandler.removeCallbacks(finishRunnable)
            DLNACastManager.get().setDeviceListener(null)
            DLNACastManager.get().release(context)
        }
    }

    fun castToDevice(device: CastDevice) {
        if (device.type == CastDevice.TYPE_TVBOX) {
            castToTvBox(context, mainHandler, device, video) { ok, msg ->
                if (ok) {
                    Toast.makeText(context, "投屏成功", Toast.LENGTH_SHORT).show()
                    onCastSuccess()
                } else {
                    Toast.makeText(context, msg.ifBlank { "TVBox投屏失败" }, Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        DLNACastManager.get().cast(device, video) { success, msg ->
            mainHandler.post {
                if (success) {
                    Toast.makeText(context, "投屏成功", Toast.LENGTH_SHORT).show()
                    onCastSuccess()
                } else {
                    Toast.makeText(context, msg?.takeIf { it.isNotBlank() } ?: "投屏失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val titleColor = if (darkOverlayStyle) Color.White else MiuixTheme.colorScheme.onSurface
    val subColor = if (darkOverlayStyle) Color.White.copy(alpha = 0.65f) else MiuixTheme.colorScheme.onSurfaceVariantSummary

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (darkOverlayStyle) "投屏到设备" else "可用设备",
            style = if (darkOverlayStyle) MiuixTheme.textStyles.subtitle else MiuixTheme.textStyles.footnote1,
            color = if (darkOverlayStyle) titleColor else subColor,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (darkOverlayStyle) Color.White.copy(alpha = 0.1f) else MiuixTheme.colorScheme.secondaryContainer)
                .clickable { refreshTrigger++ }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                    contentDescription = "刷新设备",
                    modifier = Modifier.size(14.dp),
                    tint = titleColor,
                )
                Text(
                    text = "刷新",
                    style = MiuixTheme.textStyles.footnote1,
                    color = titleColor,
                )
            }
        }
    }

    if (devices.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (!searchFinished) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    InfiniteProgressIndicator()
                    Text(
                        text = "正在搜索局域网投屏设备…",
                        style = MiuixTheme.textStyles.footnote1,
                        color = subColor,
                    )
                }
            } else {
                Text(
                    text = "未发现可用投屏设备",
                    style = MiuixTheme.textStyles.body2,
                    color = subColor,
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(devices, key = { "${it.type}:${it.id}" }) { device ->
                val typeTag = if (device.type == CastDevice.TYPE_DLNA) "DLNA" else "TVBox"
                if (darkOverlayStyle) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .clickable { castToDevice(device) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = device.name.orEmpty(),
                            style = MiuixTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$typeTag · ${device.id.orEmpty()}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    GlassCard(
                        onClick = { castToDevice(device) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = device.name.orEmpty(),
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$typeTag · ${device.id.orEmpty()}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = subColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun castToTvBox(
    context: Context,
    handler: Handler,
    device: CastDevice,
    video: CastVideo,
    onResult: (Boolean, String) -> Unit,
) {
    try {
        val headers = video.headers
        val url = if (headers == null || headers.isEmpty()) {
            video.url
        } else {
            val json = JSONObject(headers as Map<*, *>).toString()
            "${video.url}@Headers=${URLEncoder.encode(json, "UTF-8")}@"
        }
        val params = hashMapOf(
            "do" to "push",
            "url" to url,
        )
        RemoteTVBox.post("http://${device.id}/action", params, object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                handler.post { onResult(false, "TVBox投屏失败") }
            }

            override fun onResponse(call: Call, response: Response) {
                val ok = try {
                    response.body()?.string() == "ok"
                } finally {
                    response.close()
                }
                handler.post { onResult(ok, if (ok) "" else "TVBox投屏失败") }
            }
        })
    } catch (_: Exception) {
        handler.post { onResult(false, "TVBox投屏失败") }
    }
}

/**
 * 全屏搜弹幕右侧面板（Miuix Compose）
 */
@Composable
fun FullscreenSearchDanmuOverlay(
    initialKeyword: String,
    episode: String,
    onLoadDanmu: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val textFieldState = rememberTextFieldState(initialKeyword.trim())
    var results by remember { mutableStateOf<List<DanmuSearchResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var searchedOnce by remember { mutableStateOf(false) }

    fun performSearch(word: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) {
            Toast.makeText(context, "输入内容不能为空", Toast.LENGTH_SHORT).show()
            return
        }
        isLoading = true
        searchedOnce = true
        results = emptyList()
        DanmakuApi.searchList(trimmed, episode, object : DanmakuApi.SearchListCallback {
            override fun onSuccess(list: MutableList<DanmuSearchResult>?) {
                isLoading = false
                results = list?.toList().orEmpty()
                if (results.isEmpty()) {
                    Toast.makeText(context, "未查询到匹配弹幕", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onError(message: String?) {
                isLoading = false
                results = emptyList()
                Toast.makeText(context, message ?: "搜索弹幕失败", Toast.LENGTH_SHORT).show()
            }
        })
    }

    LaunchedEffect(initialKeyword) {
        if (initialKeyword.isNotBlank()) {
            performSearch(initialKeyword)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            DanmakuApi.cancel()
        }
    }

    FullscreenSideSheet(
        onDismiss = {
            DanmakuApi.cancel()
            onDismiss()
        },
        scrollable = false,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "搜索弹幕",
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                state = textFieldState,
                label = "剧名关键词",
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MiuixTheme.colorScheme.primary)
                    .clickable { performSearch(textFieldState.text.toString()) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                    contentDescription = "搜索",
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                InfiniteProgressIndicator()
            }
        } else if (results.isEmpty() && searchedOnce) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "未查询到匹配弹幕",
                    style = MiuixTheme.textStyles.body2,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(results) { item ->
                    val label = item.name.orEmpty().ifBlank { item.url.orEmpty() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .clickable {
                                isLoading = true
                                DanmakuApi.loadSearchResult(item, object : DanmakuApi.SearchResultCallback {
                                    override fun onSuccess(danmu: String?) {
                                        isLoading = false
                                        if (!danmu.isNullOrBlank()) {
                                            onLoadDanmu(danmu)
                                            onDismiss()
                                        }
                                    }

                                    override fun onError(message: String?) {
                                        isLoading = false
                                        Toast.makeText(context, message ?: "加载弹幕失败", Toast.LENGTH_SHORT).show()
                                    }
                                })
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = label,
                            style = MiuixTheme.textStyles.body2,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 全屏搜字幕右侧面板（Miuix Compose）
 */
@Composable
fun FullscreenSearchSubtitleOverlay(
    initialKeyword: String,
    onSelectSubtitle: (Subtitle) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val cleanedInitial = remember(initialKeyword) {
        var wd = initialKeyword
            .replace(Regex("(?:（|\\(|\\[|【|\\.mp4|\\.mkv|\\.avi|\\.MP4|\\.MKV|\\.AVI)"), "")
            .replace(Regex("(?:：|:|）|\\)|\\]|】|\\.)"), " ")
        if (wd.length > 36) wd = wd.substring(0, 36)
        wd.trim()
    }
    val textFieldState = rememberTextFieldState(cleanedInitial)
    val subtitleViewModel = remember(context) {
        (context as? ViewModelStoreOwner)?.let { ViewModelProvider(it)[SubtitleViewModel::class.java] }
    }
    var results by remember { mutableStateOf<List<Subtitle>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var searchedOnce by remember { mutableStateOf(false) }

    DisposableEffect(subtitleViewModel, context) {
        val owner = context as? LifecycleOwner
        val observer = Observer<SubtitleData> { subtitleData ->
            isLoading = false
            val data = subtitleData?.subtitleList
            if (data.isNullOrEmpty()) {
                if (searchedOnce) {
                    Toast.makeText(context, "未查询到匹配字幕", Toast.LENGTH_SHORT).show()
                }
                return@Observer
            }
            results = data.toList()
        }
        if (subtitleViewModel != null && owner != null) {
            subtitleViewModel.searchResult.observe(owner, observer)
        }
        onDispose {
            subtitleViewModel?.searchResult?.removeObserver(observer)
        }
    }

    fun performSearch(word: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) {
            Toast.makeText(context, "输入内容不能为空", Toast.LENGTH_SHORT).show()
            return
        }
        isLoading = true
        searchedOnce = true
        results = emptyList()
        subtitleViewModel?.searchResult(trimmed, 1)
    }

    LaunchedEffect(cleanedInitial) {
        if (cleanedInitial.isNotBlank()) {
            performSearch(cleanedInitial)
        }
    }

    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = false,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "搜索字幕",
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                state = textFieldState,
                label = "字幕关键词",
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MiuixTheme.colorScheme.primary)
                    .clickable { performSearch(textFieldState.text.toString()) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                    contentDescription = "搜索",
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                InfiniteProgressIndicator()
            }
        } else if (results.isEmpty() && searchedOnce) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "未查询到匹配字幕",
                    style = MiuixTheme.textStyles.body2,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(results) { sub ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .clickable {
                                if (sub.isZip) {
                                    isLoading = true
                                    subtitleViewModel?.getSearchResultSubtitleUrls(sub)
                                } else {
                                    onSelectSubtitle(sub)
                                    onDismiss()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = sub.name.orEmpty(),
                            style = MiuixTheme.textStyles.body2,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

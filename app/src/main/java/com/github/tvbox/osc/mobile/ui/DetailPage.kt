package com.github.tvbox.osc.mobile.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Typeface
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.view.OrientationEventListener
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.bean.ParseBean
import com.github.tvbox.osc.bean.Subtitle
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.mobile.data.DetailAltSourceUi
import com.github.tvbox.osc.mobile.data.DetailSeriesUi
import com.github.tvbox.osc.mobile.data.DetailUiState
import com.github.tvbox.osc.mobile.data.MobileDetailBridge
import com.github.tvbox.osc.mobile.player.MobilePlayerEngine
import com.github.tvbox.osc.player.MyVideoView
import com.github.tvbox.osc.player.TrackInfoBean
import com.github.tvbox.osc.dlna.CastVideo
import com.github.tvbox.osc.subtitle.widget.SimpleSubtitleView
import com.github.tvbox.osc.util.DanmuHelper
import com.github.tvbox.osc.util.PlayerHelper
import com.github.tvbox.osc.util.SubtitleHelper
import com.google.android.exoplayer2.ui.SubtitleView as ExoSubtitleView
import com.obsez.android.lib.filechooser.ChooserDialog
import master.flame.danmaku.ui.widget.DanmakuView
import org.greenrobot.eventbus.EventBus
import java.io.File
import xyz.doikki.videoplayer.player.VideoView
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.BookmarkSelected
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.ExpandList
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore2
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.PlaybackSpeed
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.ScreenMirroring
import top.yukonga.miuix.kmp.icon.symbol.ScreenSize
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.icon.symbol.Sort2
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.icon.symbol.VolumeOff
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import java.util.Locale
import kotlin.math.roundToInt

private val SmallSectionIconSize = 22.dp
private val DetailHorizontalPadding = 28.dp

private enum class GestureHudType {
    BRIGHTNESS,
    VOLUME,
}

@Composable
fun DetailPage(
    vodId: String,
    sourceKey: String,
    title: String,
    pic: String,
    wallpaperBitmap: ImageBitmap? = null,
    onBack: () -> Unit,
    onOpenSearch: (String) -> Unit,
) {
    val context = LocalContext.current
    val bridge = remember(context) { MobileDetailBridge(context) }
    val uiState by bridge.state.collectAsState()
    val playerEngine = remember(context) { MobilePlayerEngine(context) }
    val playerState by playerEngine.state.collectAsState()

    val backdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPlayUrlDialog by remember { mutableStateOf(false) }
    var showAltSourceSheet by remember { mutableStateOf(false) }
    var showSeriesSheet by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var buttonRequestedFullscreen by remember { mutableStateOf<Boolean?>(null) }
    var lastPhysicalIsLandscape by remember { mutableStateOf<Boolean?>(null) }
    var isLocked by remember { mutableStateOf(false) }
    var showFullscreenEpisodes by remember { mutableStateOf(false) }
    var showFullscreenSpeeds by remember { mutableStateOf(false) }
    var showFullscreenParses by remember { mutableStateOf(false) }
    var showFullscreenMore by remember { mutableStateOf(false) }
    var showFullscreenSubtitles by remember { mutableStateOf(false) }
    var showFullscreenDanmu by remember { mutableStateOf(false) }
    var showFullscreenSearchDanmu by remember { mutableStateOf(false) }
    var showFullscreenSearchSubtitle by remember { mutableStateOf(false) }
    var castOverlayVideo by remember { mutableStateOf<CastVideo?>(null) }
    var fullscreenTrackTitle by remember { mutableStateOf<String?>(null) }
    var fullscreenTrackMode by remember { mutableIntStateOf(0) } // 0=audio, 1=video, 2=internal subtitle
    var fullscreenTrackList by remember { mutableStateOf<List<TrackInfoBean>>(emptyList()) }
    var showPlayerControls by remember { mutableStateOf(false) }
    var isDraggingProgress by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var isGestureActive by remember { mutableStateOf(false) }
    var gestureHudType by remember { mutableStateOf<GestureHudType?>(null) }
    var gestureHudProgress by remember { mutableFloatStateOf(0f) }
    var gestureHudSeq by remember { mutableIntStateOf(0) }
    var isMetaExpanded by remember { mutableStateOf(false) }
    var isDescExpanded by remember { mutableStateOf(false) }
    var belowPlayerHeight by remember { mutableStateOf(420.dp) }
    var lastPlayedVersion by remember { mutableIntStateOf(0) }
    var lastCompletedSeq by remember { mutableIntStateOf(0) }

    fun closeFullscreenOverlays() {
        showFullscreenEpisodes = false
        showFullscreenSpeeds = false
        showFullscreenParses = false
        showFullscreenMore = false
        showFullscreenSubtitles = false
        showFullscreenDanmu = false
        showFullscreenSearchDanmu = false
        showFullscreenSearchSubtitle = false
        castOverlayVideo = null
        fullscreenTrackTitle = null
    }

    fun exitFullscreen(fromButton: Boolean) {
        isFullscreen = false
        isLocked = false
        closeFullscreenOverlays()
        buttonRequestedFullscreen = if (fromButton) false else null
    }

    fun enterFullscreen(fromButton: Boolean) {
        isFullscreen = true
        closeFullscreenOverlays()
        buttonRequestedFullscreen = if (fromButton) true else null
    }

    BackHandler(
        enabled = isFullscreen || showFullscreenEpisodes || showFullscreenSpeeds || showFullscreenParses || showFullscreenMore || showFullscreenSubtitles || showFullscreenDanmu || showFullscreenSearchDanmu || showFullscreenSearchSubtitle || castOverlayVideo != null || fullscreenTrackTitle != null,
    ) {
        when {
            showFullscreenSpeeds -> showFullscreenSpeeds = false
            showFullscreenParses -> showFullscreenParses = false
            showFullscreenEpisodes -> showFullscreenEpisodes = false
            showFullscreenMore -> showFullscreenMore = false
            showFullscreenSubtitles -> showFullscreenSubtitles = false
            showFullscreenDanmu -> showFullscreenDanmu = false
            showFullscreenSearchDanmu -> showFullscreenSearchDanmu = false
            showFullscreenSearchSubtitle -> showFullscreenSearchSubtitle = false
            castOverlayVideo != null -> castOverlayVideo = null
            fullscreenTrackTitle != null -> fullscreenTrackTitle = null
            isFullscreen && isLocked -> {
                isLocked = false
                showPlayerControls = true
            }
            isFullscreen -> exitFullscreen(fromButton = true)
        }
    }

    // 监听物理传感器方向与系统自动旋转：不保留手动按钮优先级，物理方向变化时以手机真实旋转方向为准
    val latestFullscreen by rememberUpdatedState(isFullscreen)
    val latestLocked by rememberUpdatedState(isLocked)
    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val autoRotateEnabled = runCatching {
                    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                }.getOrDefault(false)
                if (!autoRotateEnabled) return

                val physicalIsLandscape = when {
                    orientation <= 35 || orientation >= 325 -> false
                    orientation in 55..125 || orientation in 235..305 -> true
                    else -> null
                } ?: return

                val previousPhysical = lastPhysicalIsLandscape
                val hasPhysicalChanged = previousPhysical != null && previousPhysical != physicalIsLandscape
                lastPhysicalIsLandscape = physicalIsLandscape

                if (hasPhysicalChanged || buttonRequestedFullscreen == physicalIsLandscape) {
                    buttonRequestedFullscreen = null
                }

                if (!latestLocked && buttonRequestedFullscreen == null) {
                    if (physicalIsLandscape && !latestFullscreen) {
                        enterFullscreen(fromButton = false)
                    } else if (!physicalIsLandscape && latestFullscreen) {
                        exitFullscreen(fromButton = false)
                    }
                }
            }
        }
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose {
            listener.disable()
        }
    }

    LaunchedEffect(configuration.orientation) {
        val autoRotateEnabled = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)
        if (autoRotateEnabled && !isLocked && buttonRequestedFullscreen == null) {
            if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && !isFullscreen) {
                enterFullscreen(fromButton = false)
            } else if (configuration.orientation == Configuration.ORIENTATION_PORTRAIT && isFullscreen) {
                exitFullscreen(fromButton = false)
            }
        }
    }

    DisposableEffect(isFullscreen, buttonRequestedFullscreen, view) {
        val activity = context as? Activity
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        val targetOrientation = when {
            buttonRequestedFullscreen == true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            buttonRequestedFullscreen == false -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            isFullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        activity?.requestedOrientation = targetOrientation
        if (isFullscreen) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            controller?.isAppearanceLightStatusBars = false
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(gestureHudSeq, isGestureActive) {
        if (gestureHudType != null && !isGestureActive) {
            delay(850L)
            gestureHudType = null
        }
    }

    val hasAnyFullscreenOverlay = showFullscreenEpisodes || showFullscreenSpeeds || showFullscreenParses ||
        showFullscreenMore || showFullscreenSubtitles || showFullscreenDanmu ||
        showFullscreenSearchDanmu || showFullscreenSearchSubtitle || castOverlayVideo != null || fullscreenTrackTitle != null
    LaunchedEffect(showPlayerControls, playerState.isPlaying, isDraggingProgress, hasAnyFullscreenOverlay, isLocked) {
        if (showPlayerControls && playerState.isPlaying && !isDraggingProgress && !hasAnyFullscreenOverlay) {
            delay(4000L)
            showPlayerControls = false
        }
    }

    LaunchedEffect(vodId, sourceKey) {
        isMetaExpanded = false
        isDescExpanded = false
        lastPlayedVersion = 0
        lastCompletedSeq = playerState.completedSeq
        playerEngine.stopAndReset()
        bridge.load(vodId = vodId, sourceKey = sourceKey, title = title, pic = pic)
    }

    // 离开详情页时彻底释放播放器引擎与详情桥接状态
    DisposableEffect(playerEngine, bridge) {
        onDispose {
            playerEngine.release()
            bridge.dispose()
        }
    }

    // 应用退到后台时自动暂停小窗播放
    DisposableEffect(lifecycleOwner, playerEngine) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && playerEngine.state.value.isPlaying) {
                playerEngine.togglePlayPause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // 详情加载完成 / 切集 / 换线 / 换源时直接驱动纯原生播放引擎
    LaunchedEffect(uiState.playRequestVersion) {
        val version = uiState.playRequestVersion
        if (version > 0 && version != lastPlayedVersion) {
            val (info, targetSourceKey) = bridge.getPlayTarget() ?: return@LaunchedEffect
            lastPlayedVersion = version
            playerEngine.playEpisode(info, targetSourceKey)
        }
    }

    // 播完当前集自动切换下一集
    LaunchedEffect(playerState.completedSeq) {
        if (playerState.completedSeq > lastCompletedSeq) {
            lastCompletedSeq = playerState.completedSeq
            val nextIdx = uiState.selectedSeriesIndex + 1
            if (nextIdx in uiState.seriesList.indices) {
                bridge.selectSeries(nextIdx, autoPlayFull = false)
            }
        }
    }

    val effectivePlayUrl = playerState.currentPlayUrl.ifBlank { uiState.currentPlayUrl }
    val displayDurationMs = playerState.durationMs
    val displayPosMs = if (isDraggingProgress && displayDurationMs > 0L) {
        (displayDurationMs * dragFraction).toLong()
    } else {
        playerState.positionMs
    }
    val displayProgress = if (isDraggingProgress) {
        dragFraction
    } else if (displayDurationMs > 0L) {
        (playerState.positionMs.toFloat() / displayDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
        containerColor = Color.Transparent,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 顶部纯原生裸画布播放窗口（支持小窗 16:9 与横屏全屏无缝切换，不经过 layerBackdrop）
                Box(
                    modifier = if (isFullscreen) {
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                            .statusBarsPadding()
                            .aspectRatio(16f / 9f)
                    },
                ) {
                    AndroidView(
                        factory = { ctx ->
                            MyVideoView(ctx).also { vv ->
                                playerEngine.attachVideoView(vv)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    // 弹幕与字幕原生渲染层（叠加于视频画面上方、手势与控制条下方）
                    AndroidView(
                        factory = { ctx ->
                            val padPx = with(density) { 14.dp.roundToPx() }
                            val hPadPx = with(density) { 16.dp.roundToPx() }
                            val dm = DanmakuView(ctx).apply {
                                isClickable = false
                                isFocusable = false
                                visibility = View.GONE
                            }
                            val exoSub = ExoSubtitleView(ctx).apply {
                                isClickable = false
                                isFocusable = false
                                visibility = View.GONE
                            }
                            val simpleSub = SimpleSubtitleView(ctx).apply {
                                isClickable = false
                                isFocusable = false
                                gravity = Gravity.CENTER
                                setTextColor(android.graphics.Color.WHITE)
                                typeface = Typeface.DEFAULT_BOLD
                                setPadding(hPadPx, 0, hPadPx, padPx)
                                visibility = View.GONE
                            }
                            FrameLayout(ctx).apply {
                                isClickable = false
                                isFocusable = false
                                addView(
                                    dm,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                                addView(
                                    exoSub,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                                addView(
                                    simpleSub,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.WRAP_CONTENT,
                                        Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                                    ),
                                )
                            }.also {
                                playerEngine.attachOverlayViews(simpleSub, exoSub, dm)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    // 加载中灰色转圈指示器
                    if (uiState.isLoading || playerState.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            InfiniteProgressIndicator()
                        }
                    } else if ((playerState.errorMessage != null || uiState.errorMessage != null) && !playerState.isPlaying) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = (playerState.errorMessage ?: uiState.errorMessage).orEmpty(),
                                style = MiuixTheme.textStyles.body2,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }

                    val latestPositionMs by rememberUpdatedState(playerState.positionMs)
                    val latestDurationMs by rememberUpdatedState(displayDurationMs)
                    val latestPlaying by rememberUpdatedState(playerState.isPlaying)
                    val latestLongPressSpeedActive by rememberUpdatedState(playerState.isLongPressSpeedActive)
                    val latestGestureActive by rememberUpdatedState(isGestureActive)

                    // 拦截播放区域单击（显隐控制栏）、双击（播放/暂停）、长按（临时倍速）与滑动手势（进度/左亮度/右音量）
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { showPlayerControls = !showPlayerControls },
                                    onDoubleTap = {
                                        if (!latestLocked) {
                                            playerEngine.togglePlayPause()
                                        }
                                    },
                                    onLongPress = {
                                        if (!latestLocked && latestPlaying && !latestGestureActive) {
                                            playerEngine.setTempLongPressSpeed(true)
                                        }
                                    },
                                    onPress = {
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            playerEngine.setTempLongPressSpeed(false)
                                        }
                                    },
                                )
                            }
                            .pointerInput(context) {
                                val touchSlop = viewConfiguration.touchSlop
                                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    if (latestLocked || latestLongPressSpeedActive) return@awaitEachGesture
                                    val startX = down.position.x
                                    val startY = down.position.y
                                    val viewWidth = size.width.coerceAtLeast(1)
                                    val viewHeight = size.height.coerceAtLeast(1)
                                    val verticalEdgeGuardPx = minOf(with(density) { 48.dp.toPx() }, viewHeight * 0.18f)
                                    val inVerticalEdgeGuard = startY < verticalEdgeGuardPx || startY > (viewHeight - verticalEdgeGuardPx)
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var gestureMode = 0 // 0=none, 1=seek, 2=brightness, 3=volume
                                    var startSeekPosMs = latestPositionMs
                                    var startBrightness = 0.5f
                                    var startVolume = 0
                                    var maxVolume = 15

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            if (latestLongPressSpeedActive) break
                                            val delta = change.positionChange()
                                            totalDx += delta.x
                                            totalDy += delta.y

                                            if (gestureMode == 0) {
                                                if (kotlin.math.abs(totalDx) > touchSlop || kotlin.math.abs(totalDy) > touchSlop) {
                                                    if (kotlin.math.abs(totalDx) >= kotlin.math.abs(totalDy)) {
                                                        if (latestDurationMs > 0L) {
                                                            gestureMode = 1
                                                            startSeekPosMs = latestPositionMs
                                                            isGestureActive = true
                                                            isDraggingProgress = true
                                                        } else {
                                                            break
                                                        }
                                                    } else if (!inVerticalEdgeGuard && startX < viewWidth / 3f) {
                                                        gestureMode = 2
                                                        isGestureActive = true
                                                        val attrs = (context as? Activity)?.window?.attributes
                                                        val currentB = attrs?.screenBrightness ?: -1f
                                                        startBrightness = if (currentB >= 0f) {
                                                            currentB.coerceIn(0.01f, 1f)
                                                        } else {
                                                            val sys = runCatching {
                                                                Settings.System.getInt(
                                                                    context.contentResolver,
                                                                    Settings.System.SCREEN_BRIGHTNESS,
                                                                    128,
                                                                )
                                                            }.getOrDefault(128)
                                                            (sys / 255f).coerceIn(0.01f, 1f)
                                                        }
                                                    } else if (!inVerticalEdgeGuard && startX > viewWidth / 2f && audioManager != null) {
                                                        gestureMode = 3
                                                        isGestureActive = true
                                                        maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                        startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                    } else {
                                                        break
                                                    }
                                                }
                                            }

                                            when (gestureMode) {
                                                1 -> {
                                                    change.consume()
                                                    val dur = latestDurationMs
                                                    if (dur > 0L) {
                                                        val deltaMs = (totalDx / viewWidth.toFloat() * 120_000f).toLong()
                                                        val targetPos = (startSeekPosMs + deltaMs).coerceIn(0L, dur)
                                                        val fraction = (targetPos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                                                        dragFraction = fraction
                                                        playerEngine.setSeeking(true, fraction)
                                                    }
                                                }

                                                2 -> {
                                                    change.consume()
                                                    val window = (context as? Activity)?.window
                                                    val attrs = window?.attributes
                                                    if (window != null && attrs != null) {
                                                        val newBrightness = (startBrightness - totalDy / viewHeight.toFloat()).coerceIn(0.01f, 1f)
                                                        attrs.screenBrightness = newBrightness
                                                        window.attributes = attrs
                                                        gestureHudType = GestureHudType.BRIGHTNESS
                                                        gestureHudProgress = newBrightness
                                                    }
                                                }

                                                3 -> {
                                                    change.consume()
                                                    if (audioManager != null) {
                                                        val deltaVol = (-totalDy / viewHeight.toFloat()) * maxVolume
                                                        val targetVol = (startVolume + deltaVol).roundToInt().coerceIn(0, maxVolume)
                                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                                        gestureHudType = GestureHudType.VOLUME
                                                        gestureHudProgress = (targetVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        if (gestureMode == 1 && isDraggingProgress) {
                                            isDraggingProgress = false
                                            playerEngine.seekToFraction(dragFraction)
                                        }
                                        if (isGestureActive) {
                                            isGestureActive = false
                                            gestureHudSeq++
                                        }
                                    }
                                }
                            },
                    )

                    // 亮度 / 音量居中一行指示条（图标 + 进度条，半透明背景，无百分比文字）
                    val activeHudType = gestureHudType
                    if (activeHudType != null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val hudSymbol = when (activeHudType) {
                                GestureHudType.BRIGHTNESS -> MiuixIcons.Symbol.DisplayBrightness
                                GestureHudType.VOLUME -> if (gestureHudProgress <= 0f) {
                                    MiuixIcons.Symbol.VolumeOff
                                } else {
                                    MiuixIcons.Symbol.VolumeUp
                                }
                            }
                            Icon(
                                painter = rememberSymbolPainter(hudSymbol),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = Color.White,
                            )
                            Box(
                                modifier = Modifier
                                    .width(110.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.30f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(gestureHudProgress.coerceIn(0f, 1f))
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White),
                                )
                            }
                        }
                    }

                    // 长按倍速居中提示（同款半透明背景：PlaybackSpeed 图标 + 倍速x）
                    if (playerState.isLongPressSpeedActive) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.PlaybackSpeed),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = Color.White,
                            )
                            Text(
                                text = "${formatSpeedBadge(playerState.longPressSpeed)}x",
                                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                                color = Color.White,
                            )
                        }
                    } else if (isDraggingProgress) {
                        // 拖动进度居中提示（同款半透明背景，无图标：已播/总时长）
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            val seekPosMs = (dragFraction.coerceIn(0f, 1f) * displayDurationMs).toLong()
                            Text(
                                text = "${formatDurationMs(seekPosMs)} / ${formatDurationMs(displayDurationMs)}",
                                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    // 全屏左侧锁屏按钮
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isFullscreen && showPlayerControls,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .displayCutoutPadding()
                            .padding(start = 16.dp),
                    ) {
                        PlayerOverlayIconButton(
                            symbol = if (isLocked) MiuixIcons.Symbol.Lock else MiuixIcons.Symbol.Unlock,
                            contentDescription = if (isLocked) "解锁屏幕" else "锁定屏幕",
                            onClick = {
                                isLocked = !isLocked
                                closeFullscreenOverlays()
                            },
                        )
                    }

                    // 顶部操作栏（无背景）
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isLocked && showPlayerControls,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                                    .padding(
                                        horizontal = if (isFullscreen) 20.dp else 12.dp,
                                        vertical = if (isFullscreen) 14.dp else 10.dp,
                                    ),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PlayerOverlayIconButton(
                                        symbol = MiuixIcons.Symbol.ChevronBackward,
                                        contentDescription = "返回",
                                        onClick = {
                                            if (isFullscreen) {
                                                exitFullscreen(fromButton = true)
                                            } else {
                                                onBack()
                                            }
                                        },
                                    )
                                    if (isFullscreen) {
                                        val epName = uiState.seriesList.getOrNull(uiState.selectedSeriesIndex)?.name.orEmpty()
                                        val titleLine = if (epName.isNotBlank()) "${uiState.title} · $epName" else uiState.title
                                        Text(
                                            text = titleLine,
                                            style = MiuixTheme.textStyles.body1,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                val launchCastDialog = {
                                    val epName = uiState.seriesList.getOrNull(uiState.selectedSeriesIndex)?.name.orEmpty()
                                    val castTitle = if (epName.isNotBlank()) "${uiState.title} $epName" else uiState.title
                                    val castVideo = playerEngine.buildCastVideo(castTitle, effectivePlayUrl)
                                    if (castVideo == null) {
                                        Toast.makeText(context, "暂无可投屏播放地址", Toast.LENGTH_SHORT).show()
                                    } else {
                                        closeFullscreenOverlays()
                                        castOverlayVideo = castVideo
                                    }
                                }
                                if (isFullscreen) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PlayerOverlayIconButton(
                                            symbol = MiuixIcons.Symbol.ScreenMirroring,
                                            contentDescription = "投屏",
                                            onClick = launchCastDialog,
                                        )
                                        PlayerOverlayIconButton(
                                            symbol = MiuixIcons.Symbol.Info,
                                            contentDescription = "播放地址",
                                            onClick = { showPlayUrlDialog = true },
                                        )
                                        PlayerOverlayIconButton(
                                            symbol = MiuixIcons.Symbol.More,
                                            contentDescription = "更多设置",
                                            onClick = {
                                                val target = !showFullscreenMore
                                                closeFullscreenOverlays()
                                                showFullscreenMore = target
                                            },
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        PlayerOverlayIconButton(
                                            symbol = MiuixIcons.Symbol.ScreenMirroring,
                                            contentDescription = "投屏",
                                            onClick = launchCastDialog,
                                        )
                                        PlayerOverlayIconButton(
                                            symbol = MiuixIcons.Symbol.Info,
                                            contentDescription = "播放地址",
                                            onClick = { showPlayUrlDialog = true },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 底部控制栏（无矩形背景）：点击显隐
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !isLocked && showPlayerControls,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val timeTextStyle = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum")
                            val hasHours = displayDurationMs >= 3_600_000L
                            val ratioTimeWidth = remember(hasHours, density, timeTextStyle) {
                                val template = if (hasHours) "88:88:88 / 88:88:88" else "88:88 / 88:88"
                                val px = textMeasurer.measure(template, style = timeTextStyle).size.width
                                with(density) { (px + 4).toDp() }
                            }
                            val singleTimeWidth = remember(hasHours, density, timeTextStyle) {
                                val template = if (hasHours) "88:88:88" else "88:88"
                                val px = textMeasurer.measure(template, style = timeTextStyle).size.width
                                with(density) { (px + 4).toDp() }
                            }

                            if (!isFullscreen) {
                                // 小窗底部单行控制栏（无矩形背景）
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PlayerOverlayIconButton(
                                        symbol = if (playerState.isPlaying) MiuixIcons.Symbol.Pause else MiuixIcons.Symbol.Play,
                                        contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                                        onClick = { playerEngine.togglePlayPause() },
                                        modifier = Modifier.size(32.dp),
                                    )
                                    ThinVideoProgressBar(
                                        progress = displayProgress,
                                        onSeekChanged = { fraction ->
                                            isDraggingProgress = true
                                            dragFraction = fraction
                                            playerEngine.setSeeking(true, fraction)
                                        },
                                        onSeekFinished = { fraction ->
                                            isDraggingProgress = false
                                            playerEngine.seekToFraction(fraction)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${formatDurationMs(displayPosMs)} / ${formatDurationMs(displayDurationMs)}",
                                        style = timeTextStyle,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(ratioTimeWidth),
                                    )
                                    PlayerOverlayIconButton(
                                        symbol = MiuixIcons.Symbol.ScreenSize,
                                        contentDescription = "全屏播放",
                                        onClick = { enterFullscreen(fromButton = true) },
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            } else {
                                // 全屏底部两行控制栏：第一行 已播时间 + 进度条 + 总时长；第二行 播放/下一集/全部控制按钮
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .displayCutoutPadding()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    // 第一行：左边已播时间，中间进度条，右边总时长
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = formatDurationMs(displayPosMs),
                                            style = timeTextStyle,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.width(singleTimeWidth),
                                        )
                                        ThinVideoProgressBar(
                                            progress = displayProgress,
                                            onSeekChanged = { fraction ->
                                                isDraggingProgress = true
                                                dragFraction = fraction
                                                playerEngine.setSeeking(true, fraction)
                                            },
                                            onSeekFinished = { fraction ->
                                                isDraggingProgress = false
                                                playerEngine.seekToFraction(fraction)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = formatDurationMs(displayDurationMs),
                                            style = timeTextStyle,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(singleTimeWidth),
                                        )
                                    }

                                    // 第二行：左右分区（左：播放、下一集、刷新、弹幕、搜弹幕；右：片头、片尾、字幕、音轨、视轨、倍速、选集、解析）
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            PlayerOverlayIconButton(
                                                symbol = if (playerState.isPlaying) MiuixIcons.Symbol.Pause else MiuixIcons.Symbol.Play,
                                                contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                                                onClick = { playerEngine.togglePlayPause() },
                                                modifier = Modifier.size(34.dp),
                                            )
                                            val hasNextEpisode = uiState.selectedSeriesIndex + 1 in uiState.seriesList.indices
                                            PlayerOverlayIconButton(
                                                symbol = MiuixIcons.Symbol.Next,
                                                contentDescription = "下一集",
                                                tint = if (hasNextEpisode) Color.White else Color.White.copy(alpha = 0.45f),
                                                onClick = {
                                                    if (hasNextEpisode) {
                                                        bridge.selectSeries(uiState.selectedSeriesIndex + 1, autoPlayFull = false)
                                                    } else {
                                                        Toast.makeText(context, "已是最后一集", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                modifier = Modifier.size(34.dp),
                                            )
                                            PlayerOverlayIconButton(
                                                symbol = MiuixIcons.Symbol.Refresh,
                                                contentDescription = "刷新",
                                                onClick = { playerEngine.replay(resetProgress = false) },
                                                modifier = Modifier.size(34.dp),
                                            )
                                            FullscreenTextActionButton(
                                                text = "弹幕",
                                                highlighted = playerState.danmuOpen,
                                                onClick = {
                                                    val target = !showFullscreenDanmu
                                                    closeFullscreenOverlays()
                                                    showFullscreenDanmu = target
                                                },
                                                onLongClick = {
                                                    val opened = playerEngine.toggleDanmu()
                                                    Toast.makeText(context, if (opened) "弹幕已开启" else "弹幕已临时关闭", Toast.LENGTH_SHORT).show()
                                                },
                                            )
                                            FullscreenTextActionButton(
                                                text = "搜弹幕",
                                                onClick = {
                                                    val target = !showFullscreenSearchDanmu
                                                    closeFullscreenOverlays()
                                                    showFullscreenSearchDanmu = target
                                                },
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                                        ) {
                                            val skipStartLabel = if (playerState.skipStartSec > 0) {
                                                "片头 ${formatDurationMs(playerState.skipStartSec * 1000L)}"
                                            } else {
                                                "片头"
                                            }
                                            FullscreenTextActionButton(
                                                text = skipStartLabel,
                                                highlighted = playerState.skipStartSec > 0,
                                                onClick = {
                                                    val tip = if (playerState.skipStartSec > 0) {
                                                        playerEngine.resetSkipStart()
                                                        "已重置片头"
                                                    } else if (playerEngine.markSkipStart()) {
                                                        "已设置片头 ${formatDurationMs(playerEngine.state.value.skipStartSec * 1000L)}"
                                                    } else {
                                                        "请在视频前半段设置片头"
                                                    }
                                                    Toast.makeText(context, tip, Toast.LENGTH_SHORT).show()
                                                },
                                            )
                                            val skipEndLabel = if (playerState.skipEndSec > 0) {
                                                "片尾 ${formatDurationMs(playerState.skipEndSec * 1000L)}"
                                            } else {
                                                "片尾"
                                            }
                                            FullscreenTextActionButton(
                                                text = skipEndLabel,
                                                highlighted = playerState.skipEndSec > 0,
                                                onClick = {
                                                    val tip = if (playerState.skipEndSec > 0) {
                                                        playerEngine.resetSkipEnd()
                                                        "已重置片尾"
                                                    } else if (playerEngine.markSkipEnd()) {
                                                        "已设置片尾 ${formatDurationMs(playerEngine.state.value.skipEndSec * 1000L)}"
                                                    } else {
                                                        "请在视频后半段设置片尾"
                                                    }
                                                    Toast.makeText(context, tip, Toast.LENGTH_SHORT).show()
                                                },
                                            )
                                            FullscreenTextActionButton(
                                                text = "字幕",
                                                onClick = {
                                                    val target = !showFullscreenSubtitles
                                                    closeFullscreenOverlays()
                                                    showFullscreenSubtitles = target
                                                },
                                                onLongClick = {
                                                    playerEngine.closeSubtitle()
                                                    Toast.makeText(context, "字幕已关闭", Toast.LENGTH_SHORT).show()
                                                },
                                            )
                                            FullscreenTextActionButton(
                                                text = "音轨",
                                                onClick = {
                                                    val tracks = playerEngine.getAudioTracks()
                                                    if (tracks.isEmpty()) {
                                                        Toast.makeText(context, "暂无可切换音轨", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        closeFullscreenOverlays()
                                                        fullscreenTrackList = tracks
                                                        fullscreenTrackMode = 0
                                                        fullscreenTrackTitle = "切换音轨"
                                                    }
                                                },
                                            )
                                            FullscreenTextActionButton(
                                                text = "视轨",
                                                onClick = {
                                                    val tracks = playerEngine.getVideoTracks()
                                                    if (tracks.isEmpty()) {
                                                        Toast.makeText(context, "暂无可切换视轨", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        closeFullscreenOverlays()
                                                        fullscreenTrackList = tracks
                                                        fullscreenTrackMode = 1
                                                        fullscreenTrackTitle = "切换视轨"
                                                    }
                                                },
                                            )
                                            FullscreenTextActionButton(
                                                text = if (playerState.speed == 1.0f) "倍速" else "${formatSpeedBadge(playerState.speed)}x",
                                                highlighted = playerState.speed != 1.0f,
                                                onClick = {
                                                    val target = !showFullscreenSpeeds
                                                    closeFullscreenOverlays()
                                                    showFullscreenSpeeds = target
                                                },
                                            )
                                            if (uiState.seriesList.size > 1) {
                                                FullscreenTextActionButton(
                                                    text = "选集",
                                                    onClick = {
                                                        val target = !showFullscreenEpisodes
                                                        closeFullscreenOverlays()
                                                        showFullscreenEpisodes = target
                                                    },
                                                )
                                            }
                                            val parseList = remember { runCatching { ApiConfig.get().parseBeanList }.getOrDefault(emptyList()) }
                                            if (playerState.usingParse && parseList.isNotEmpty()) {
                                                FullscreenTextActionButton(
                                                    text = "解析",
                                                    onClick = {
                                                        val target = !showFullscreenParses
                                                        closeFullscreenOverlays()
                                                        showFullscreenParses = target
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 全屏倍速选择浮层（普通倍速 + 长按倍速）
                    if (isFullscreen && showFullscreenSpeeds) {
                        FullscreenSpeedOverlay(
                            currentSpeed = playerState.speed,
                            currentLongPressSpeed = playerState.longPressSpeed,
                            onSelectSpeed = { speed ->
                                playerEngine.setPlaybackSpeed(speed)
                                showFullscreenSpeeds = false
                            },
                            onSelectLongPressSpeed = { lpSpeed ->
                                playerEngine.setLongPressSpeed(lpSpeed)
                            },
                            onDismiss = { showFullscreenSpeeds = false },
                        )
                    }

                    // 全屏解析线路选择浮层
                    if (isFullscreen && showFullscreenParses) {
                        FullscreenParseOverlay(
                            selectedParseName = playerState.selectedParseName,
                            onSelectParse = { pb ->
                                playerEngine.reparseWith(pb)
                                showFullscreenParses = false
                            },
                            onDismiss = { showFullscreenParses = false },
                        )
                    }

                    // 全屏选集抽屉浮层
                    if (isFullscreen && showFullscreenEpisodes) {
                        FullscreenEpisodeDrawer(
                            uiState = uiState,
                            onSelectFlag = { bridge.selectFlag(it) },
                            onToggleReverse = { bridge.toggleReverseSort() },
                            onSelectSeries = { index ->
                                bridge.selectSeries(index, autoPlayFull = false)
                                showFullscreenEpisodes = false
                            },
                            onDismiss = { showFullscreenEpisodes = false },
                        )
                    }

                    // 全屏音轨 / 视轨 / 内置字幕选择浮层
                    val activeTrackTitle = fullscreenTrackTitle
                    if (isFullscreen && activeTrackTitle != null) {
                        FullscreenTrackOverlay(
                            title = activeTrackTitle,
                            tracks = fullscreenTrackList,
                            onSelectTrack = { track ->
                                val ok = when (fullscreenTrackMode) {
                                    0 -> playerEngine.selectTrack(track, isAudio = true)
                                    1 -> playerEngine.selectTrack(track, isAudio = false)
                                    else -> playerEngine.selectInternalSubtitleTrack(track)
                                }
                                if (!ok) {
                                    Toast.makeText(context, "切换轨道失败", Toast.LENGTH_SHORT).show()
                                }
                                fullscreenTrackTitle = null
                            },
                            onDismiss = { fullscreenTrackTitle = null },
                        )
                    }

                    // 全屏更多设置半透明面板（画面比例 + 播放器切换 + 解码模式）
                    if (isFullscreen && showFullscreenMore) {
                        FullscreenMoreOverlay(
                            currentScaleType = playerState.scaleType,
                            currentPlayerType = playerState.playerType,
                            currentCodec = playerState.ijkCodec.ifBlank { "硬解码" },
                            onSelectScale = { scale ->
                                playerEngine.setScaleType(scale)
                                showFullscreenMore = false
                            },
                            onSelectPlayerType = { type ->
                                playerEngine.switchPlayerType(type)
                                showFullscreenMore = false
                            },
                            onSelectCodec = { codec ->
                                playerEngine.selectIjkCodec(codec)
                                showFullscreenMore = false
                            },
                            onDismiss = { showFullscreenMore = false },
                        )
                    }

                    // 全屏字幕面板
                    if (isFullscreen && showFullscreenSubtitles) {
                        val activity = context as? Activity
                        val internalTracks = remember(showFullscreenSubtitles) { playerEngine.getSubtitleTracks() }
                        FullscreenSubtitleOverlay(
                            hasInternal = internalTracks.isNotEmpty(),
                            defaultSize = remember {
                                activity?.let { SubtitleHelper.getTextSize(it) } ?: 16
                            },
                            onSelectInternal = {
                                showFullscreenSubtitles = false
                                fullscreenTrackList = internalTracks
                                fullscreenTrackMode = 2
                                fullscreenTrackTitle = "切换内置字幕"
                            },
                            onSearchRemote = {
                                showFullscreenSubtitles = false
                                showFullscreenSearchSubtitle = true
                            },
                            onPickLocal = {
                                showFullscreenSubtitles = false
                                if (activity != null) {
                                    ChooserDialog(activity)
                                        .withFilter(false, false, "srt", "ass", "scc", "stl", "ttml")
                                        .withStartFile("/storage/emulated/0/Download")
                                        .withChosenListener { path: String, _: File? ->
                                            if (!path.isNullOrBlank()) {
                                                playerEngine.setExternalSubtitle(path)
                                            }
                                        }
                                        .build()
                                        .show()
                                }
                            },
                            onSetSize = { newSize ->
                                SubtitleHelper.setTextSize(newSize)
                                EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SUBTITLE_SIZE_CHANGE, newSize))
                            },
                            onSetStyle = { style ->
                                playerEngine.applySubtitleTextStyle(style)
                            },
                            onCloseSubtitle = {
                                playerEngine.closeSubtitle()
                                showFullscreenSubtitles = false
                                Toast.makeText(context, "字幕已关闭", Toast.LENGTH_SHORT).show()
                            },
                            onDismiss = { showFullscreenSubtitles = false },
                        )
                    }

                    // 全屏弹幕设置面板
                    if (isFullscreen && showFullscreenDanmu) {
                        FullscreenDanmuOverlay(
                            danmuOpen = playerState.danmuOpen,
                            onToggleDanmu = { playerEngine.toggleDanmu() },
                            onSearchDanmu = {
                                showFullscreenDanmu = false
                                showFullscreenSearchDanmu = true
                            },
                            onDismiss = { showFullscreenDanmu = false },
                        )
                    }

                    // 全屏搜弹幕右侧面板
                    if (isFullscreen && showFullscreenSearchDanmu) {
                        val epName = uiState.seriesList.getOrNull(uiState.selectedSeriesIndex)?.name.orEmpty()
                        FullscreenSearchDanmuOverlay(
                            initialKeyword = uiState.title.ifBlank { title },
                            episode = epName,
                            onLoadDanmu = { danmu ->
                                EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_DANMU_REFRESH, danmu))
                            },
                            onDismiss = { showFullscreenSearchDanmu = false },
                        )
                    }

                    // 全屏搜字幕右侧面板
                    if (isFullscreen && showFullscreenSearchSubtitle) {
                        FullscreenSearchSubtitleOverlay(
                            initialKeyword = uiState.title.ifBlank { title },
                            onSelectSubtitle = { sub: Subtitle ->
                                val zimuUrl = sub.url
                                if (!zimuUrl.isNullOrBlank()) {
                                    playerEngine.setExternalSubtitle(zimuUrl)
                                }
                            },
                            onDismiss = { showFullscreenSearchSubtitle = false },
                        )
                    }

                    // 全屏投屏右侧面板
                    if (isFullscreen && castOverlayVideo != null) {
                        CastDeviceOverlay(
                            show = true,
                            video = castOverlayVideo,
                            isFullscreen = true,
                            backdrop = backdrop,
                            onCastSuccess = { playerEngine.pausePlayback() },
                            onDismiss = { castOverlayVideo = null },
                        )
                    }

                    // 全屏播放地址弹窗
                    if (isFullscreen && showPlayUrlDialog) {
                        FullscreenPlayUrlOverlay(
                            playUrl = effectivePlayUrl,
                            episodeName = uiState.seriesList.getOrNull(uiState.selectedSeriesIndex)?.name.orEmpty(),
                            onDismiss = { showPlayUrlDialog = false },
                        )
                    }
                }

                // 下方详情与选集区（全屏时隐藏，小窗时保留并套 layerBackdrop 供毛玻璃采样）
                if (!isFullscreen) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .layerBackdrop(backdrop)
                            .onGloballyPositioned { coords ->
                                val measured = with(density) { coords.size.height.toDp() }
                                if (measured > 0.dp) {
                                    belowPlayerHeight = measured
                                }
                            },
                    ) {
                    MobilePageBackground(wallpaperBitmap)

                    when {
                        uiState.isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                InfiniteProgressIndicator()
                            }
                        }

                        uiState.errorMessage != null && uiState.seriesList.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = uiState.errorMessage.orEmpty(),
                                    style = MiuixTheme.textStyles.body1,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = { bridge.retry() },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                    ) {
                                        Text(
                                            text = "重试",
                                            style = MiuixTheme.textStyles.button,
                                            color = MiuixTheme.colorScheme.onPrimary,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            showAltSourceSheet = true
                                            bridge.startAltSourceSearch()
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = "换源搜索",
                                            style = MiuixTheme.textStyles.button,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            DetailContentList(
                                uiState = uiState,
                                isMetaExpanded = isMetaExpanded,
                                isDescExpanded = isDescExpanded,
                                onToggleMeta = { isMetaExpanded = !isMetaExpanded },
                                onToggleDesc = { isDescExpanded = !isDescExpanded },
                                onOpenAltSources = {
                                    showAltSourceSheet = true
                                    bridge.startAltSourceSearch()
                                },
                                onToggleCollect = { bridge.toggleCollect() },
                                onQuickSearch = {
                                    val q = uiState.title.ifBlank { title }
                                    if (q.isNotBlank()) onOpenSearch(q)
                                },
                                onSelectFlag = { bridge.selectFlag(it) },
                                onSelectSeries = { index -> bridge.selectSeries(index, autoPlayFull = false) },
                                onOpenSeriesSheet = { showSeriesSheet = true },
                            )
                        }
                    }
                    }
                }
            }
        }

        DetailPlayUrlDialog(
            show = showPlayUrlDialog && !isFullscreen,
            playUrl = effectivePlayUrl,
            episodeName = uiState.seriesList.getOrNull(uiState.selectedSeriesIndex)?.name.orEmpty(),
            backdrop = backdrop,
            onDismissRequest = { showPlayUrlDialog = false },
        )

        DetailAltSourceSheet(
            show = showAltSourceSheet && !isFullscreen,
            isSearching = uiState.isSearchingAltSources,
            altSources = uiState.altSources,
            backdrop = backdrop,
            onSelectSource = { alt ->
                showAltSourceSheet = false
                bridge.switchToAltSource(alt)
            },
            onDismissRequest = {
                showAltSourceSheet = false
                bridge.stopAltSearch()
            },
        )

        DetailSeriesSheet(
            show = showSeriesSheet && !isFullscreen,
            sheetHeight = belowPlayerHeight,
            seriesList = uiState.seriesList,
            isReverse = uiState.isReverse,
            backdrop = backdrop,
            onToggleReverse = { bridge.toggleReverseSort() },
            onSelectSeries = { index ->
                bridge.selectSeries(index, autoPlayFull = false)
            },
            onDismissRequest = { showSeriesSheet = false },
        )

        if (!isFullscreen) {
            CastDeviceOverlay(
                show = castOverlayVideo != null,
                video = castOverlayVideo,
                isFullscreen = false,
                backdrop = backdrop,
                onCastSuccess = { playerEngine.pausePlayback() },
                onDismiss = { castOverlayVideo = null },
            )
        }
    }
}

@Composable
private fun ThinVideoProgressBar(
    progress: Float,
    onSeekChanged: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    val thumbSize = if (isDragging) 12.dp else 10.dp

    BoxWithConstraints(
        modifier = modifier
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekChanged(fraction)
                        onSeekFinished(fraction)
                    }
                }
            }
            .pointerInput(Unit) {
                var latestFraction = clamped
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        if (size.width > 0) {
                            latestFraction = (startOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekChanged(latestFraction)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            latestFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekChanged(latestFraction)
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeekFinished(latestFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                        onSeekFinished(latestFraction)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val trackHeight = 3.dp
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val thumbOffsetX = ((maxWidthPx - thumbSizePx).coerceAtLeast(0f) * clamped).roundToInt()

        // 半透明灰色背景轨道
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(1.5.dp))
                .background(Color.White.copy(alpha = 0.32f)),
        ) {
            // 已播进度轨道
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(trackHeight)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White),
            )
        }

        // 圆点指示器（比进度条稍大）
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX, 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

private fun formatDurationMs(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Composable
private fun PlayerOverlayIconButton(
    symbol: VariableSymbol,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp),
            tint = tint,
        )
    }
}

@Composable
private fun DetailContentList(
    uiState: DetailUiState,
    isMetaExpanded: Boolean,
    isDescExpanded: Boolean,
    onToggleMeta: () -> Unit,
    onToggleDesc: () -> Unit,
    onOpenAltSources: () -> Unit,
    onToggleCollect: () -> Unit,
    onQuickSearch: () -> Unit,
    onSelectFlag: (String) -> Unit,
    onSelectSeries: (Int) -> Unit,
    onOpenSeriesSheet: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp + navBarBottom),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 大片名 + 右侧展开/收起按钮（点击整行可展开/收起） + 年份/地区/类型（空格分隔）
        item(key = "detail-header") {
            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleMeta,
                        )
                        .padding(horizontal = DetailHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = uiState.title.ifBlank { "未命名影片" },
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    )
                    Icon(
                        painter = rememberSymbolPainter(
                            if (isMetaExpanded) MiuixIcons.Symbol.CollapseList else MiuixIcons.Symbol.ExpandList,
                        ),
                        contentDescription = if (isMetaExpanded) "收起详情" else "展开详情",
                        modifier = Modifier.size(SmallSectionIconSize),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }

                val summaryMeta = buildList {
                    if (uiState.year.isNotBlank()) add("年份：${uiState.year}")
                    if (uiState.area.isNotBlank()) add("地区：${uiState.area}")
                    if (uiState.type.isNotBlank()) add("类型：${uiState.type}")
                }
                if (summaryMeta.isNotEmpty()) {
                    Text(
                        text = summaryMeta.joinToString("  "),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DetailHorizontalPadding)
                            .padding(top = 6.dp),
                    )
                }

                AnimatedVisibility(visible = isMetaExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = DetailHorizontalPadding)
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (uiState.lang.isNotBlank()) {
                            Text(
                                text = "语言：${uiState.lang}",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (uiState.director.isNotBlank()) {
                            Text(
                                text = "导演：${uiState.director}",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (uiState.actor.isNotBlank()) {
                            Text(
                                text = "演员：${uiState.actor}",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }

        // 2. 简介（小标题和右侧展开/收起图标同一行；点击标题行或简介区均可展开/收起）
        if (uiState.description.isNotBlank()) {
            item(key = "detail-desc") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onToggleDesc,
                            )
                            .padding(end = DetailHorizontalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SmallTitle(text = "简介")
                        Icon(
                            painter = rememberSymbolPainter(
                                if (isDescExpanded) {
                                    MiuixIcons.Symbol.CollapseList
                                } else {
                                    MiuixIcons.Symbol.ExpandList
                                },
                            ),
                            contentDescription = if (isDescExpanded) "收起简介" else "展开完整简介",
                            modifier = Modifier.size(SmallSectionIconSize),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                    Text(
                        text = uiState.description,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = if (isDescExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onToggleDesc,
                            )
                            .padding(horizontal = DetailHorizontalPadding),
                    )
                }
            }
        }

        // 3. 快捷操作按钮：收藏（仅变色，不改字）、快速搜索、切源
        item(key = "detail-actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailActionButton(
                    symbol = if (uiState.isCollected) {
                        MiuixIcons.Symbol.BookmarkSelected
                    } else {
                        MiuixIcons.Symbol.Bookmark
                    },
                    label = "收藏",
                    highlighted = uiState.isCollected,
                    onClick = onToggleCollect,
                )
                DetailActionButton(
                    symbol = MiuixIcons.Symbol.Search,
                    label = "快速搜索",
                    onClick = onQuickSearch,
                )
                DetailActionButton(
                    symbol = MiuixIcons.Symbol.Link,
                    label = "切源",
                    onClick = onOpenAltSources,
                )
            }
        }

        // 4. 播放线路（小标题右侧括号显示来源名称 + 单行横向滚动）
        if (uiState.flags.isNotEmpty()) {
            item(key = "detail-flags") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val flagTitle = if (uiState.sourceName.isNotBlank()) {
                        "播放线路 (${uiState.sourceName})"
                    } else {
                        "播放线路"
                    }
                    SmallTitle(text = flagTitle)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = DetailHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(uiState.flags, key = { it.name }) { flag ->
                            DetailChoiceChip(
                                label = flag.name,
                                selected = flag.selected,
                                onClick = { onSelectFlag(flag.name) },
                            )
                        }
                    }
                }
            }
        }

        // 5. 选集（小标题与右侧 ExpandMore2 同一行 + 单行横向滚动）
        if (uiState.seriesList.isNotEmpty()) {
            item(key = "detail-series") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenSeriesSheet,
                            )
                            .padding(end = DetailHorizontalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SmallTitle(text = "选集")
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ExpandMore2),
                            contentDescription = "展开全部选集",
                            modifier = Modifier.size(SmallSectionIconSize),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = DetailHorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(uiState.seriesList, key = { "${it.index}|${it.name}" }) { episode ->
                            DetailEpisodeChip(
                                episode = episode,
                                onClick = { onSelectSeries(episode.index) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailActionButton(
    symbol: VariableSymbol,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (highlighted) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurface
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = label,
            modifier = Modifier.size(24.dp),
            tint = tint,
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = tint,
        )
    }
}

@Composable
private fun DetailChoiceChip(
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
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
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
private fun DetailEpisodeChip(
    episode: DetailSeriesUi,
    onClick: () -> Unit,
) {
    val bgColor = if (episode.selected) {
        MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (episode.selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.outline.copy(alpha = 0.18f)
    }
    val textColor = if (episode.selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = episode.name,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (episode.selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailSeriesSheet(
    show: Boolean,
    sheetHeight: Dp,
    seriesList: List<DetailSeriesUi>,
    isReverse: Boolean,
    backdrop: Backdrop,
    onToggleReverse: () -> Unit,
    onSelectSeries: (Int) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        modifier = Modifier.height(sheetHeight),
        renderInRootScaffold = true,
        progressiveBlur = true,
        title = "选集 (${seriesList.size})",
        startAction = {
            GlassIconButton(
                onClick = onDismissRequest,
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = "关闭",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
        endAction = {
            GlassIconButton(
                onClick = onToggleReverse,
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        if (isReverse) MiuixIcons.Symbol.Sort2 else MiuixIcons.Symbol.Sort1,
                    ),
                    contentDescription = if (isReverse) "切换为正序" else "切换为倒序",
                    modifier = Modifier.size(28.dp),
                    tint = if (isReverse) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                )
            }
        },
    ) { headerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = headerPadding.calculateTopPadding(),
                bottom = navBarBottom + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(seriesList, key = { "${it.index}|${it.name}" }) { episode ->
                val textColor = if (episode.selected) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onSurface
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    pressFeedbackType = PressFeedbackType.Sink,
                    showIndication = true,
                    onClick = { onSelectSeries(episode.index) },
                ) {
                    Text(
                        text = episode.name,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = if (episode.selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailPlayUrlDialog(
    show: Boolean,
    playUrl: String,
    episodeName: String,
    backdrop: Backdrop,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        title = if (episodeName.isNotBlank()) "播放地址 · $episodeName" else "播放地址",
        summary = playUrl.ifBlank { "暂无播放地址" },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassDialogButton(
                onClick = onDismissRequest,
                modifier = Modifier.weight(1f),
            ) {
                Text("关闭", style = MiuixTheme.textStyles.button)
            }
            if (playUrl.isNotBlank()) {
                GlassDialogButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("play_url", playUrl))
                        Toast.makeText(context, "已复制播放地址", Toast.LENGTH_SHORT).show()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text("复制地址", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
private fun DetailAltSourceSheet(
    show: Boolean,
    isSearching: Boolean,
    altSources: List<DetailAltSourceUi>,
    backdrop: Backdrop,
    onSelectSource: (DetailAltSourceUi) -> Unit,
    onDismissRequest: () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        renderInRootScaffold = true,
        progressiveBlur = true,
        title = "切换站源",
        endAction = {
            GlassIconButton(
                onClick = onDismissRequest,
                backdrop = backdrop,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = "关闭",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { headerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = headerPadding.calculateTopPadding(), bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isSearching) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfiniteProgressIndicator()
                    Text(
                        text = "正在搜索其他站源...",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (altSources.isEmpty() && !isSearching) {
                Text(
                    text = "暂无其他可用站源",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else if (altSources.isNotEmpty()) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                    ) {
                        items(altSources, key = { "${it.sourceKey}|${it.vodId}" }) { alt ->
                            ArrowPreference(
                                title = alt.sourceName,
                                summary = listOfNotNull(
                                    alt.title.takeIf { it.isNotBlank() },
                                    alt.note.takeIf { it.isNotBlank() },
                                ).joinToString(" · ").ifBlank { null },
                                onClick = { onSelectSource(alt) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FullscreenSideSheet(
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        val maxSheetWidth = (maxWidth / 3f).coerceAtLeast(200.dp)
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .background(Color(0xD916181E))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
        ) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.16f)),
            )
            val contentModifier = Modifier
                .widthIn(min = 160.dp, max = maxSheetWidth)
                .fillMaxHeight()
                .displayCutoutPadding()
                .navigationBarsPadding()
                .let { if (scrollable) it.verticalScroll(rememberScrollState()) else it }
                .padding(16.dp)
            Column(
                modifier = contentModifier,
                verticalArrangement = verticalArrangement,
                content = content,
            )
        }
    }
}

@Composable
private fun FullscreenSpeedOverlay(
    currentSpeed: Float,
    currentLongPressSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onSelectLongPressSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val speeds = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f) }
    val longPressSpeeds = remember { listOf(1.5f, 2.0f, 2.5f, 3.0f) }
    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = true,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "播放倍速",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            speeds.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { speed ->
                        val selected = kotlin.math.abs(currentSpeed - speed) < 0.01f
                        FullscreenOptionChip(
                            text = "${formatSpeedBadge(speed)}x",
                            selected = selected,
                            onClick = { onSelectSpeed(speed) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "长按倍速",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            longPressSpeeds.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { lpSpeed ->
                        val selected = kotlin.math.abs(currentLongPressSpeed - lpSpeed) < 0.01f
                        FullscreenOptionChip(
                            text = "${formatSpeedBadge(lpSpeed)}x",
                            selected = selected,
                            onClick = { onSelectLongPressSpeed(lpSpeed) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenEpisodeDrawer(
    uiState: DetailUiState,
    onSelectFlag: (String) -> Unit,
    onToggleReverse: () -> Unit,
    onSelectSeries: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = false,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (uiState.selectedFlag.isNotBlank()) "选集 · ${uiState.selectedFlag}" else "选集",
                style = MiuixTheme.textStyles.subtitle,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            PlayerOverlayIconButton(
                symbol = if (uiState.isReverse) MiuixIcons.Symbol.Sort2 else MiuixIcons.Symbol.Sort1,
                contentDescription = if (uiState.isReverse) "切换为正序" else "切换为倒序",
                onClick = onToggleReverse,
                modifier = Modifier.size(34.dp),
            )
        }

        if (uiState.flags.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.flags, key = { it.name }) { flag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (flag.selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.1f),
                            )
                            .border(
                                width = 1.dp,
                                color = if (flag.selected) MiuixTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectFlag(flag.name) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = flag.name,
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (flag.selected) MiuixTheme.colorScheme.primary else Color.White,
                        )
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(uiState.seriesList, key = { "${it.index}|${it.name}" }) { ep ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (ep.selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.25f)
                            else Color.White.copy(alpha = 0.1f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (ep.selected) MiuixTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectSeries(ep.index) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ep.name,
                        style = MiuixTheme.textStyles.body2,
                        color = if (ep.selected) MiuixTheme.colorScheme.primary else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenPlayUrlOverlay(
    playUrl: String,
    episodeName: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.75f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1F1F23))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (episodeName.isNotBlank()) "播放地址 · $episodeName" else "播放地址",
                style = MiuixTheme.textStyles.subtitle,
                color = Color.White,
            )
            Text(
                text = playUrl.ifBlank { "暂无播放地址" },
                style = MiuixTheme.textStyles.body2,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "关闭",
                        style = MiuixTheme.textStyles.button,
                        color = Color.White,
                    )
                }
                if (playUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MiuixTheme.colorScheme.primary)
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("play_url", playUrl))
                                Toast.makeText(context, "已复制播放地址", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "复制地址",
                            style = MiuixTheme.textStyles.button,
                            color = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

private fun formatSpeedBadge(speed: Float): String {
    val intVal = speed.toInt()
    return if (kotlin.math.abs(speed - intVal) < 0.001f) {
        intVal.toString()
    } else {
        speed.toString()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullscreenTextActionButton(
    text: String,
    highlighted: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        )
    }
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
        color = if (highlighted) MiuixTheme.colorScheme.primary else Color.White,
        maxLines = 1,
        softWrap = false,
        modifier = clickModifier.padding(horizontal = 5.dp, vertical = 6.dp),
    )
}

@Composable
private fun FullscreenMoreOverlay(
    currentScaleType: Int,
    currentPlayerType: Int,
    currentCodec: String,
    onSelectScale: (Int) -> Unit,
    onSelectPlayerType: (Int) -> Unit,
    onSelectCodec: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scales = remember {
        listOf(
            VideoView.SCREEN_SCALE_DEFAULT,
            VideoView.SCREEN_SCALE_16_9,
            VideoView.SCREEN_SCALE_4_3,
            VideoView.SCREEN_SCALE_MATCH_PARENT,
            VideoView.SCREEN_SCALE_ORIGINAL,
            VideoView.SCREEN_SCALE_CENTER_CROP,
        )
    }
    val playerTypes = remember {
        PlayerHelper.getExistPlayerTypes().ifEmpty { arrayListOf(2, 1) }
    }
    val codecs = remember {
        runCatching {
            ApiConfig.get().ijkCodes.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
        }.getOrDefault(emptyList()).ifEmpty { listOf("硬解码", "软解码") }
    }

    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = true,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "更多设置",
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "画面比例",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            scales.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { scale ->
                        val selected = currentScaleType == scale
                        FullscreenOptionChip(
                            text = PlayerHelper.getScaleName(scale),
                            selected = selected,
                            onClick = { onSelectScale(scale) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "播放器切换",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            playerTypes.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { type ->
                        val selected = currentPlayerType == type
                        FullscreenOptionChip(
                            text = PlayerHelper.getPlayerName(type),
                            selected = selected,
                            onClick = { onSelectPlayerType(type) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "解码模式",
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White.copy(alpha = 0.7f),
                )
                if (currentPlayerType != 1) {
                    Text(
                        text = "切换 IJK 后生效",
                        style = MiuixTheme.textStyles.footnote2,
                        color = Color.White.copy(alpha = 0.45f),
                    )
                }
            }
            codecs.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { codec ->
                        val selected = currentCodec == codec
                        FullscreenOptionChip(
                            text = codec,
                            selected = selected,
                            onClick = { onSelectCodec(codec) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenOptionChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.25f)
                else Color.White.copy(alpha = 0.08f),
            )
            .border(
                width = 1.dp,
                color = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MiuixTheme.colorScheme.primary else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FullscreenTrackOverlay(
    title: String,
    tracks: List<TrackInfoBean>,
    onSelectTrack: (TrackInfoBean) -> Unit,
    onDismiss: () -> Unit,
) {
    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = false,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tracks, key = { "${it.renderId}|${it.trackGroupId}|${it.trackId}|${it.name.orEmpty()}" }) { track ->
                val label = track.name?.takeIf { it.isNotBlank() }
                    ?: track.language?.takeIf { it.isNotBlank() }
                    ?: "轨道 ${track.trackId}"
                FullscreenOptionChip(
                    text = label,
                    selected = track.selected,
                    onClick = { onSelectTrack(track) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun FullscreenSubtitleOverlay(
    hasInternal: Boolean,
    defaultSize: Int,
    onSelectInternal: () -> Unit,
    onSearchRemote: () -> Unit,
    onPickLocal: () -> Unit,
    onSetSize: (Int) -> Unit,
    onSetStyle: (Int) -> Unit,
    onCloseSubtitle: () -> Unit,
    onDismiss: () -> Unit,
) {
    var textSize by remember { mutableIntStateOf(defaultSize) }
    var textStyle by remember { mutableIntStateOf(0) }

    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = true,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "字幕设置",
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FullscreenOptionChip(
                text = "搜索字幕",
                selected = false,
                onClick = onSearchRemote,
                modifier = Modifier.weight(1f),
            )
            FullscreenOptionChip(
                text = "本地字幕",
                selected = false,
                onClick = onPickLocal,
                modifier = Modifier.weight(1f),
            )
        }

        if (hasInternal) {
            FullscreenOptionChip(
                text = "选择内置字幕",
                selected = false,
                onClick = onSelectInternal,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "字号 ($textSize)",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FullscreenOptionChip(
                    text = "A-",
                    selected = false,
                    onClick = {
                        val next = (textSize - 2).coerceAtLeast(10)
                        textSize = next
                        onSetSize(next)
                    },
                    modifier = Modifier.width(52.dp),
                )
                FullscreenOptionChip(
                    text = "A+",
                    selected = false,
                    onClick = {
                        val next = (textSize + 2).coerceAtMost(36)
                        textSize = next
                        onSetSize(next)
                    },
                    modifier = Modifier.width(52.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FullscreenOptionChip(
                text = "白色字体",
                selected = textStyle == 0,
                onClick = {
                    textStyle = 0
                    onSetStyle(0)
                },
                modifier = Modifier.weight(1f),
            )
            FullscreenOptionChip(
                text = "粉色字体",
                selected = textStyle == 1,
                onClick = {
                    textStyle = 1
                    onSetStyle(1)
                },
                modifier = Modifier.weight(1f),
            )
        }

        FullscreenOptionChip(
            text = "关闭字幕",
            selected = false,
            onClick = onCloseSubtitle,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FullscreenDanmuOverlay(
    danmuOpen: Boolean,
    onToggleDanmu: () -> Boolean,
    onSearchDanmu: () -> Unit,
    onDismiss: () -> Unit,
) {
    var randomColor by remember { mutableStateOf(DanmuHelper.useRandomColor()) }
    var speed by remember { mutableFloatStateOf(DanmuHelper.getSpeed()) }
    var alphaPct by remember { mutableIntStateOf((DanmuHelper.getAlpha() * 100f).roundToInt()) }
    val speeds = remember { listOf(2.4f to "超慢", 1.8f to "慢", 1.5f to "适中", 1.0f to "快") }

    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = true,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "弹幕设置",
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FullscreenOptionChip(
                text = if (danmuOpen) "已开启弹幕" else "已关闭弹幕",
                selected = danmuOpen,
                onClick = { onToggleDanmu() },
                modifier = Modifier.weight(1f),
            )
            FullscreenOptionChip(
                text = "搜索弹幕",
                selected = false,
                onClick = onSearchDanmu,
                modifier = Modifier.weight(1f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "弹幕颜色",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FullscreenOptionChip(
                    text = "默认",
                    selected = !randomColor,
                    onClick = {
                        randomColor = false
                        DanmuHelper.setRandomColor(false)
                        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, true))
                    },
                    modifier = Modifier.weight(1f),
                )
                FullscreenOptionChip(
                    text = "随机",
                    selected = randomColor,
                    onClick = {
                        randomColor = true
                        DanmuHelper.setRandomColor(true)
                        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, true))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "弹幕速度",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            speeds.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { (valSpeed, label) ->
                        val selected = kotlin.math.abs(speed - valSpeed) < 0.05f
                        FullscreenOptionChip(
                            text = label,
                            selected = selected,
                            onClick = {
                                speed = valSpeed
                                DanmuHelper.setSpeed(valSpeed)
                                EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, false))
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "透明度 ($alphaPct%)",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.7f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FullscreenOptionChip(
                    text = "-10%",
                    selected = false,
                    onClick = {
                        val next = (alphaPct - 10).coerceAtLeast(10)
                        alphaPct = next
                        DanmuHelper.setAlpha(next / 100f)
                        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, false))
                    },
                    modifier = Modifier.width(62.dp),
                )
                FullscreenOptionChip(
                    text = "+10%",
                    selected = false,
                    onClick = {
                        val next = (alphaPct + 10).coerceAtMost(100)
                        alphaPct = next
                        DanmuHelper.setAlpha(next / 100f)
                        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, false))
                    },
                    modifier = Modifier.width(62.dp),
                )
            }
        }
    }
}

@Composable
private fun FullscreenParseOverlay(
    selectedParseName: String,
    onSelectParse: (ParseBean) -> Unit,
    onDismiss: () -> Unit,
) {
    val parses = remember { runCatching { ApiConfig.get().parseBeanList }.getOrDefault(emptyList()) }
    FullscreenSideSheet(
        onDismiss = onDismiss,
        scrollable = false,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "解析路线",
            style = MiuixTheme.textStyles.subtitle,
            color = Color.White,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(parses, key = { "${it.name}|${it.url}" }) { pb ->
                val selected = pb.name == selectedParseName
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.25f)
                            else Color.White.copy(alpha = 0.1f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectParse(pb) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = pb.name.orEmpty(),
                        style = MiuixTheme.textStyles.body2,
                        color = if (selected) MiuixTheme.colorScheme.primary else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

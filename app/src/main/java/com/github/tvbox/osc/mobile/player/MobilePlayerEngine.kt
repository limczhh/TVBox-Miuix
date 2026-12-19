package com.github.tvbox.osc.mobile.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.lifecycle.Observer
import com.github.tvbox.osc.R
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.api.DanmakuApi
import com.github.tvbox.osc.base.App
import com.github.tvbox.osc.bean.ParseBean
import com.github.tvbox.osc.bean.SourceBean
import com.github.tvbox.osc.bean.Subtitle
import com.github.tvbox.osc.bean.VodInfo
import com.github.tvbox.osc.cache.CacheManager
import com.github.tvbox.osc.cache.RoomDataManger
import com.github.tvbox.osc.dlna.CastVideo
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.player.ExoPlayer
import com.github.tvbox.osc.player.IjkMediaPlayer
import com.github.tvbox.osc.player.MyVideoView
import com.github.tvbox.osc.player.TrackInfo
import com.github.tvbox.osc.player.TrackInfoBean
import com.github.tvbox.osc.player.danmu.DanmuLoadController
import com.github.tvbox.osc.server.ControlManager
import com.github.tvbox.osc.subtitle.widget.SimpleSubtitleView
import com.github.tvbox.osc.ui.dialog.DanmuSettingDialog
import com.github.tvbox.osc.ui.dialog.SearchDanmuDialog
import com.github.tvbox.osc.ui.dialog.SearchSubtitleDialog
import com.github.tvbox.osc.ui.dialog.SubtitleDialog
import com.github.tvbox.osc.util.AdBlocker
import com.github.tvbox.osc.util.DanmuHelper
import com.github.tvbox.osc.util.DefaultConfig
import com.github.tvbox.osc.util.FileUtils
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.LOG
import com.github.tvbox.osc.util.MD5
import com.github.tvbox.osc.util.PlayerHelper
import com.github.tvbox.osc.util.SubtitleHelper
import com.github.tvbox.osc.util.VideoParseRuler
import com.github.tvbox.osc.util.parser.SuperParse
import com.github.tvbox.osc.util.thunder.Jianpian
import com.github.tvbox.osc.util.thunder.Thunder
import com.github.tvbox.osc.viewmodel.SourceViewModel
import com.google.android.exoplayer2.text.Cue
import com.google.android.exoplayer2.ui.SubtitleView as ExoSubtitleView
import com.lzy.okgo.OkGo
import com.lzy.okgo.callback.AbsCallback
import com.lzy.okgo.model.HttpHeaders
import com.lzy.okgo.model.Response
import com.obsez.android.lib.filechooser.ChooserDialog
import com.orhanobut.hawk.Hawk
import master.flame.danmaku.ui.widget.DanmakuView
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import tv.danmaku.ijk.media.player.IMediaPlayer
import tv.danmaku.ijk.media.player.IjkTimedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import xyz.doikki.videoplayer.player.ProgressManager
import xyz.doikki.videoplayer.player.VideoView
import java.net.URLEncoder
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

data class MobilePlayerState(
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val longPressSpeed: Float = 2.0f,
    val isLongPressSpeedActive: Boolean = false,
    val playerType: Int = 2,
    val scaleType: Int = 0,
    val ijkCodec: String = "硬解码",
    val skipStartSec: Int = 0,
    val skipEndSec: Int = 0,
    val usingParse: Boolean = false,
    val selectedParseName: String = "",
    val currentPlayUrl: String = "",
    val hasDanmu: Boolean = false,
    val danmuOpen: Boolean = DanmuHelper.isOpen(),
    val hasInternalSubtitle: Boolean = false,
    val errorMessage: String? = null,
    val completedSeq: Int = 0,
)

class MobilePlayerEngine(private val context: Context) {

    private companion object {
        const val TAG = "MobilePlayerEngine"
        const val KEY_LONG_PRESS_SPEED = "mobile_long_press_speed"
        const val PARSE_TIMEOUT_MS = 20_000L
        const val RESOLVE_TIMEOUT_MS = 20_000L
        const val PREPARE_TIMEOUT_MS = 25_000L
    }

    private data class PendingPlayback(
        val sessionId: Int,
        val rawPlayUrl: String,
        val headers: HashMap<String, String>?,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sourceViewModel = SourceViewModel()
    private val sessionSeq = AtomicInteger(0)
    private val loadFoundCount = AtomicInteger(0)
    private val loadedUrls = ConcurrentHashMap<String, Boolean>()

    private var parseExecutor: ExecutorService? = null
    private var videoView: MyVideoView? = null
    private var subtitleView: SimpleSubtitleView? = null
    private var exoSubtitleView: ExoSubtitleView? = null
    private var danmuView: DanmakuView? = null
    private var danmuLoadController: DanmuLoadController? = null
    private val exoCues = ArrayList<Cue>()
    private var exoInternalSubtitle: Boolean = false
    private var playSubtitle: String = ""
    private var subtitleCacheKey: String = ""
    private var pendingDanmuUrl: String = ""
    private var currentSessionId: Int = 0
    private var currentSourceKey: String = ""
    private var currentSourceBean: SourceBean? = null
    private var currentVodInfo: VodInfo? = null
    private var currentProgressKey: String = ""
    private var currentPlayFlag: String = ""
    private var currentWebUrl: String = ""
    private var lastRawPlayUrl: String = ""
    private var lastPlayHeaders: HashMap<String, String>? = null
    private var skipStartAppliedForSession: Boolean = false
    private var webUserAgent: String? = null
    private var webHeaderMap: HashMap<String, String>? = null
    private var sniffWebView: WebView? = null
    private var progressJob: Job? = null
    private var resolveTimeoutRunnable: Runnable? = null
    private var parseTimeoutRunnable: Runnable? = null
    private var playPrepareTimeoutRunnable: Runnable? = null
    private var pendingPlayback: PendingPlayback? = null
    private var isSeeking = false

    private val _state = MutableStateFlow(
        MobilePlayerState(
            longPressSpeed = Hawk.get(KEY_LONG_PRESS_SPEED, 2.0f).coerceIn(1.25f, 4.0f),
            danmuOpen = DanmuHelper.isOpen(),
        ),
    )
    val state: StateFlow<MobilePlayerState> = _state.asStateFlow()

    private val playObserver = Observer<JSONObject?> { info ->
        if (currentSessionId == 0) return@Observer
        if (info == null) {
            resolveTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            resolveTimeoutRunnable = null
            stopParse()
            _state.update { it.copy(isLoading = false, errorMessage = "获取播放信息错误") }
            return@Observer
        }
        handlePlayResult(info)
    }

    private val stateListener = object : VideoView.SimpleOnStateChangeListener() {
        override fun onPlayStateChanged(playState: Int) {
            when (playState) {
                VideoView.STATE_PREPARING,
                VideoView.STATE_BUFFERING,
                -> {
                    _state.update { it.copy(isLoading = true, errorMessage = null) }
                }

                VideoView.STATE_PREPARED -> {
                    cancelPrepareTimeout()
                    val dur = videoView?.duration?.coerceAtLeast(0L) ?: 0L
                    val pos = videoView?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    _state.update {
                        it.copy(
                            isLoading = false,
                            durationMs = dur,
                            positionMs = pos,
                            errorMessage = null,
                        )
                    }
                    initSubtitleView()
                }

                VideoView.STATE_BUFFERED -> {
                    cancelPrepareTimeout()
                    val dur = videoView?.duration?.coerceAtLeast(0L) ?: 0L
                    val pos = videoView?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    _state.update {
                        it.copy(
                            isLoading = false,
                            durationMs = dur,
                            positionMs = pos,
                            errorMessage = null,
                        )
                    }
                }

                VideoView.STATE_PLAYING -> {
                    cancelPrepareTimeout()
                    val activeSpeed = if (_state.value.isLongPressSpeedActive) {
                        _state.value.longPressSpeed
                    } else {
                        _state.value.speed
                    }
                    if (activeSpeed != 1.0f) {
                        runCatching { videoView?.setSpeed(activeSpeed) }
                    }
                    val dur = videoView?.duration?.coerceAtLeast(0L) ?: 0L
                    var pos = videoView?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    val skipStartMs = _state.value.skipStartSec * 1000L
                    if (!skipStartAppliedForSession && skipStartMs > 0L && dur > skipStartMs && pos < skipStartMs) {
                        skipStartAppliedForSession = true
                        videoView?.seekTo(skipStartMs)
                        pos = skipStartMs
                    }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = true,
                            durationMs = dur,
                            positionMs = pos,
                            errorMessage = null,
                        )
                    }
                    startDanmuIfReady()
                    startProgressTicker()
                }

                VideoView.STATE_PAUSED -> {
                    stopProgressTicker()
                    val pos = videoView?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    _state.update {
                        it.copy(isLoading = false, isPlaying = false, positionMs = pos)
                    }
                }

                VideoView.STATE_PLAYBACK_COMPLETED -> {
                    stopProgressTicker()
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            positionMs = it.durationMs,
                            completedSeq = it.completedSeq + 1,
                        )
                    }
                }

                VideoView.STATE_ERROR -> {
                    cancelPrepareTimeout()
                    stopProgressTicker()
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            errorMessage = "播放失败",
                        )
                    }
                }

                VideoView.STATE_IDLE -> {
                    stopProgressTicker()
                    _state.update {
                        it.copy(isPlaying = false)
                    }
                }
            }
        }
    }

    private val progressManager = object : ProgressManager() {
        override fun saveProgress(url: String?, progress: Long) {
            if (url.isNullOrBlank()) return
            CacheManager.save(MD5.string2MD5(url), progress)
        }

        override fun getSavedProgress(url: String?): Long {
            if (url.isNullOrBlank()) return 0L
            return readSavedProgress(url)
        }
    }

    init {
        mainHandler.post {
            sourceViewModel.playResult.observeForever(playObserver)
        }
        runCatching {
            if (!EventBus.getDefault().isRegistered(this)) {
                EventBus.getDefault().register(this)
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onRefreshEvent(event: RefreshEvent) {
        when (event.type) {
            RefreshEvent.TYPE_SUBTITLE_SIZE_CHANGE -> {
                val size = event.obj as? Int ?: return
                subtitleView?.setTextSize(size.toFloat())
            }
            RefreshEvent.TYPE_SET_DANMU_SETTINGS -> {
                val reload = event.obj as? Boolean == true
                danmuLoadController?.applySettings(reload)
                _state.update { it.copy(danmuOpen = DanmuHelper.isOpen()) }
            }
            RefreshEvent.TYPE_DANMU_REFRESH -> {
                val url = (event.obj as? String).orEmpty()
                checkDanmu(url)
            }
        }
    }

    fun attachVideoView(target: MyVideoView) {
        if (videoView === target) return
        detachVideoView()
        videoView = target
        target.setVideoController(null)
        target.setProgressManager(progressManager)
        target.addOnStateChangeListener(stateListener)
        applyPlayerConfig(target, forceExo = false)
        initDanmuControllerIfReady()
        val pending = pendingPlayback
        if (pending != null && pending.sessionId == currentSessionId) {
            pendingPlayback = null
            startPlayback(pending.sessionId, pending.rawPlayUrl, pending.headers)
        }
    }

    fun attachOverlayViews(
        subtitle: SimpleSubtitleView,
        exoSubtitle: ExoSubtitleView,
        danmu: DanmakuView,
    ) {
        if (subtitleView === subtitle && exoSubtitleView === exoSubtitle && danmuView === danmu) return
        subtitleView = subtitle
        exoSubtitleView = exoSubtitle
        danmuView = danmu
        val size = (context as? Activity)?.let { SubtitleHelper.getTextSize(it) } ?: 16
        subtitle.setTextSize(size.toFloat())
        initDanmuControllerIfReady()
    }

    private fun initDanmuControllerIfReady() {
        val vv = videoView ?: return
        val dv = danmuView ?: return
        if (danmuLoadController == null) {
            danmuLoadController = DanmuLoadController(vv, null, dv)
            if (pendingDanmuUrl.isNotBlank()) {
                val url = pendingDanmuUrl
                pendingDanmuUrl = ""
                checkDanmu(url)
            }
        }
    }

    fun detachVideoView() {
        stopProgressTicker()
        saveCurrentProgress()
        danmuLoadController?.destroy()
        danmuLoadController = null
        videoView?.let { old ->
            runCatching {
                old.removeOnStateChangeListener(stateListener)
                old.pause()
                old.release()
            }
        }
        videoView = null
    }

    fun playEpisode(vodInfo: VodInfo, sourceKey: String) {
        val flag = vodInfo.playFlag
        val seriesList = if (!flag.isNullOrBlank()) vodInfo.seriesMap?.get(flag) else null
        if (seriesList.isNullOrEmpty()) return
        val index = vodInfo.playIndex.coerceIn(0, seriesList.lastIndex)
        val series = seriesList[index]

        saveCurrentProgress()
        stopAllPendingTasks()
        pendingPlayback = null
        val sessionId = sessionSeq.incrementAndGet()
        currentSessionId = sessionId
        currentSourceKey = sourceKey
        currentSourceBean = ApiConfig.get().getSource(sourceKey)
        currentVodInfo = vodInfo
        currentProgressKey = "${sourceKey}${vodInfo.id ?: ""}${flag ?: ""}${index}${series.name ?: ""}"
        currentPlayFlag = flag.orEmpty()
        currentWebUrl = ""
        lastRawPlayUrl = ""
        lastPlayHeaders = null
        skipStartAppliedForSession = false
        webUserAgent = null
        webHeaderMap = null
        LOG.i("$TAG: playEpisode source=$sourceKey flag=$flag index=$index")

        val cfg = parseVodPlayerCfg(vodInfo, currentSourceBean)
        val initPl = cfg.optInt("pl", 2).let { if (it == 0) 2 else it }
        val initSc = cfg.optInt("sc", 0)
        val initIjk = cfg.optString("ijk", Hawk.get(HawkConfig.IJK_CODEC, "硬解码"))
        val initSp = cfg.optDouble("sp", 1.0).toFloat().coerceIn(0.5f, 3.0f)
        val initSt = cfg.optInt("st", 0).coerceAtLeast(0)
        val initEt = cfg.optInt("et", 0).coerceAtLeast(0)

        val subtitleCacheKeyDefault = "${sourceKey}_${vodInfo.id ?: ""}_${flag ?: ""}_${series.name ?: ""}"
        playSubtitle = ""
        subtitleCacheKey = subtitleCacheKeyDefault
        pendingDanmuUrl = ""
        resetDanmuState()
        clearAllSubtitles()

        _state.update {
            it.copy(
                isLoading = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                speed = initSp,
                isLongPressSpeedActive = false,
                playerType = initPl,
                scaleType = initSc,
                ijkCodec = initIjk,
                skipStartSec = initSt,
                skipEndSec = initEt,
                usingParse = false,
                selectedParseName = ApiConfig.get().defaultParse?.name.orEmpty(),
                currentPlayUrl = "",
                hasDanmu = false,
                danmuOpen = DanmuHelper.isOpen(),
                hasInternalSubtitle = false,
                errorMessage = null,
            )
        }

        val subtitleCacheKey = subtitleCacheKeyDefault
        App.getInstance().vodInfo = vodInfo
        ApiConfig.get().setCurrentPlaySourceKey(sourceKey)

        val rawSeriesUrl = series.url.orEmpty()
        if (Jianpian.isJpUrl(rawSeriesUrl)) {
            val jpUrl = if (rawSeriesUrl.startsWith("tvbox-xg:")) {
                Jianpian.JPUrlDec(rawSeriesUrl.substring(9))
            } else {
                Jianpian.JPUrlDec(rawSeriesUrl)
            }
            startPlayback(sessionId, jpUrl, null)
            return
        }

        if (Thunder.play(rawSeriesUrl, object : Thunder.ThunderCallback {
                override fun status(code: Int, info: String?) {
                    if (code < 0 && currentSessionId == sessionId) {
                        mainHandler.post {
                            if (currentSessionId == sessionId) {
                                _state.update { it.copy(isLoading = false, errorMessage = info ?: "播放失败") }
                            }
                        }
                    }
                }

                override fun list(urlMap: MutableMap<Int, String>?) = Unit

                override fun play(url: String?) {
                    mainHandler.post {
                        if (currentSessionId == sessionId && !url.isNullOrBlank()) {
                            startPlayback(sessionId, url, null)
                        }
                    }
                }
            })
        ) {
            return
        }

        val timeoutRunnable = Runnable {
            if (currentSessionId == sessionId && _state.value.isLoading && !_state.value.isPlaying) {
                runCatching { sourceViewModel.cancelPlayRequest() }
                stopParse()
                _state.update { it.copy(isLoading = false, errorMessage = "获取播放地址超时") }
            }
        }
        resolveTimeoutRunnable = timeoutRunnable
        mainHandler.postDelayed(timeoutRunnable, RESOLVE_TIMEOUT_MS)

        sourceViewModel.getPlay(sourceKey, flag, currentProgressKey, rawSeriesUrl, subtitleCacheKey)
    }

    fun togglePlayPause(): Boolean? {
        val vv = videoView ?: return null
        if (_state.value.currentPlayUrl.isBlank()) return null
        return if (vv.isPlaying) {
            vv.pause()
            false
        } else {
            if (vv.currentPlayState == VideoView.STATE_PLAYBACK_COMPLETED) {
                vv.replay(false)
            } else {
                vv.start()
            }
            true
        }
    }

    fun setSeeking(seeking: Boolean, previewFraction: Float? = null) {
        isSeeking = seeking
        if (previewFraction != null) {
            val dur = _state.value.durationMs
            if (dur > 0L) {
                _state.update { it.copy(positionMs = (dur * previewFraction.coerceIn(0f, 1f)).toLong()) }
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        isSeeking = false
        val vv = videoView ?: return
        val dur = _state.value.durationMs
        if (dur > 0L) {
            val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
            vv.seekTo(target)
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 3.0f)
        _state.update { it.copy(speed = safeSpeed) }
        if (!_state.value.isLongPressSpeedActive) {
            runCatching { videoView?.setSpeed(safeSpeed) }
        }
        persistPlayerCfg { put("sp", safeSpeed.toDouble()) }
    }

    fun setLongPressSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(1.25f, 4.0f)
        Hawk.put(KEY_LONG_PRESS_SPEED, safeSpeed)
        _state.update { it.copy(longPressSpeed = safeSpeed) }
        if (_state.value.isLongPressSpeedActive) {
            runCatching { videoView?.setSpeed(safeSpeed) }
        }
    }

    fun setTempLongPressSpeed(active: Boolean) {
        val current = _state.value
        if (current.isLongPressSpeedActive == active) return
        _state.update { it.copy(isLongPressSpeedActive = active) }
        val target = if (active) current.longPressSpeed else current.speed
        runCatching { videoView?.setSpeed(target) }
    }

    fun setScaleType(scaleType: Int) {
        _state.update { it.copy(scaleType = scaleType) }
        runCatching { videoView?.setScreenScaleType(scaleType) }
        persistPlayerCfg { put("sc", scaleType) }
    }

    fun switchPlayerType(targetType: Int? = null) {
        val nextType = targetType ?: if (_state.value.playerType == 1) 2 else 1
        if (targetType != null && targetType == _state.value.playerType) return
        _state.update { it.copy(playerType = nextType) }
        persistPlayerCfg { put("pl", nextType) }
        replay(resetProgress = false)
    }

    fun selectIjkCodec(codecName: String) {
        if (codecName.isBlank() || codecName == _state.value.ijkCodec) return
        _state.update { it.copy(ijkCodec = codecName) }
        persistPlayerCfg { put("ijk", codecName) }
        if (_state.value.playerType == 1) {
            replay(resetProgress = false)
        }
    }

    fun cycleIjkCodec() {
        val codes = runCatching { ApiConfig.get().ijkCodes }.getOrNull().orEmpty()
        val current = _state.value.ijkCodec
        val next = if (codes.isNotEmpty()) {
            val idx = codes.indexOfFirst { it.name == current }
            if (idx >= 0 && idx < codes.lastIndex) codes[idx + 1].name else codes.first().name
        } else {
            if (current == "硬解码") "软解码" else "硬解码"
        }
        selectIjkCodec(next)
    }

    fun getAudioTracks(): List<TrackInfoBean> = readTrackInfo()?.audio.orEmpty()

    fun getVideoTracks(): List<TrackInfoBean> = readTrackInfo()?.video.orEmpty()

    fun getSubtitleTracks(): List<TrackInfoBean> = readTrackInfo()?.subtitle.orEmpty()

    fun selectInternalSubtitleTrack(selected: TrackInfoBean): Boolean {
        val mp = videoView?.mediaPlayer ?: return false
        val list = getSubtitleTracks()
        list.forEach { item ->
            item.selected = item.renderId == selected.renderId &&
                item.trackGroupId == selected.trackGroupId &&
                item.trackId == selected.trackId
        }
        return runCatching {
            when (mp) {
                is IjkMediaPlayer -> {
                    mp.pause()
                    val progress = mp.currentPosition.coerceAtLeast(0L)
                    subtitleView?.destroy()
                    subtitleView?.clearSubtitleCache()
                    subtitleView?.isInternal = true
                    subtitleView?.visibility = View.VISIBLE
                    mp.setTrack(selected.trackId)
                    mainHandler.postDelayed({
                        runCatching {
                            mp.seekTo(progress)
                            mp.start()
                        }
                    }, 500L)
                    true
                }
                is ExoPlayer -> {
                    subtitleView?.visibility = View.GONE
                    subtitleView?.destroy()
                    subtitleView?.clearSubtitleCache()
                    subtitleView?.isInternal = false
                    exoInternalSubtitle = true
                    mp.setTrack(selected, "")
                    mp.setInternalSubtitleDelay(SubtitleHelper.getTimeDelay())
                    exoSubtitleView?.visibility = View.VISIBLE
                    applyExoSubtitleSettings()
                    true
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    fun setExternalSubtitle(path: String) {
        if (path.isBlank()) return
        hideExoInternalSubtitle()
        val sv = subtitleView ?: return
        sv.visibility = View.GONE
        sv.isInternal = false
        sv.setSubtitlePath(path)
        sv.visibility = View.VISIBLE
    }

    fun closeSubtitle() {
        hideExoInternalSubtitle()
        subtitleView?.let { sv ->
            sv.visibility = View.GONE
            sv.destroy()
            sv.clearSubtitleCache()
            sv.isInternal = false
        }
    }

    fun openSubtitleDialog(
        hostActivity: Activity,
        onRequestInternalTracks: (List<TrackInfoBean>) -> Unit,
    ) {
        val mp = videoView?.mediaPlayer
        val subDialog = SubtitleDialog(hostActivity)
        val hasInternal = (subtitleView?.hasInternal == true) || hasExoInternalSubtitle()
        subDialog.selectInternal.visibility = if (hasInternal) View.VISIBLE else View.GONE
        subDialog.setExoInternalSubtitle(mp is ExoPlayer && exoInternalSubtitle)
        subDialog.setSubtitleViewListener(object : SubtitleDialog.SubtitleViewListener {
            override fun setTextSize(size: Int) {
                subtitleView?.setTextSize(size.toFloat())
            }

            override fun setSubtitleDelay(milliseconds: Int) {
                if (mp is ExoPlayer && exoInternalSubtitle) {
                    mp.setInternalSubtitleDelay(SubtitleHelper.getTimeDelay())
                } else {
                    subtitleView?.setSubtitleDelay(milliseconds)
                }
            }

            override fun selectInternalSubtitle() {
                val tracks = getSubtitleTracks()
                if (tracks.isEmpty()) {
                    Toast.makeText(hostActivity, "没有内置字幕", Toast.LENGTH_SHORT).show()
                } else {
                    onRequestInternalTracks(tracks)
                }
            }

            override fun setTextStyle(style: Int) {
                applySubtitleTextStyle(style)
            }

            override fun setSubtitleScale(scale: Int) {
                if (mp is ExoPlayer && exoInternalSubtitle) {
                    applyExoSubtitleSettings()
                }
            }

            override fun moveSubtitle(offset: Float) {
                if (mp is ExoPlayer && exoInternalSubtitle) {
                    applyExoSubtitleSettings()
                }
            }
        })
        subDialog.setSearchSubtitleListener {
            val searchDialog = SearchSubtitleDialog(hostActivity)
            searchDialog.setSubtitleLoader { subtitle: Subtitle ->
                mainHandler.post {
                    val zimuUrl = subtitle.url
                    if (!zimuUrl.isNullOrBlank()) {
                        setExternalSubtitle(zimuUrl)
                    }
                    searchDialog.dismiss()
                }
            }
            val info = currentVodInfo
            val keyword = if (info != null && ((info.playFlag?.contains("Ali") == true) || (info.playFlag?.contains("parse") == true))) {
                info.playNote.orEmpty().ifBlank { info.name.orEmpty() }
            } else {
                info?.name.orEmpty()
            }
            searchDialog.setSearchWord(keyword)
            searchDialog.show()
        }
        subDialog.setLocalFileChooserListener {
            ChooserDialog(hostActivity)
                .withFilter(false, false, "srt", "ass", "scc", "stl", "ttml")
                .withStartFile("/storage/emulated/0/Download")
                .withChosenListener { path: String, _: File? ->
                    if (!path.isNullOrBlank()) {
                        setExternalSubtitle(path)
                    }
                }
                .build()
                .show()
        }
        subDialog.show()
    }

    fun openDanmuSettingDialog(hostContext: Context) {
        val dialog = DanmuSettingDialog(hostContext)
        dialog.setDanmuSearchListener {
            val searchDialog = SearchDanmuDialog(hostContext)
            searchDialog.setDanmuLoader { danmu ->
                checkDanmu(danmu)
            }
            val info = currentVodInfo
            val epName = info?.let {
                it.seriesMap?.get(it.playFlag)?.getOrNull(it.playIndex)?.name
            }.orEmpty()
            searchDialog.setEpisode(epName)
            searchDialog.setSearchWord(info?.name.orEmpty())
            searchDialog.show()
        }
        dialog.show()
    }

    fun toggleDanmu(): Boolean {
        val opened = danmuLoadController?.toggle() ?: run {
            val next = !DanmuHelper.isOpen()
            DanmuHelper.setOpen(next)
            next
        }
        _state.update { it.copy(danmuOpen = opened) }
        return opened
    }

    fun selectTrack(selected: TrackInfoBean, isAudio: Boolean): Boolean {
        val mp = videoView?.mediaPlayer ?: return false
        val info = readTrackInfo() ?: return false
        val list = if (isAudio) info.audio else info.video
        list.forEach { item ->
            item.selected = item.renderId == selected.renderId &&
                item.trackGroupId == selected.trackGroupId &&
                item.trackId == selected.trackId
        }
        return runCatching {
            mp.pause()
            val progress = mp.currentPosition.coerceAtLeast(0L)
            when (mp) {
                is IjkMediaPlayer -> {
                    if (isAudio) mp.setTrack(selected.trackId, currentProgressKey)
                    else mp.setTrack(selected.trackId)
                }
                is ExoPlayer -> mp.setTrack(selected, if (isAudio) currentProgressKey else "")
                else -> return false
            }
            mainHandler.postDelayed({
                runCatching {
                    mp.seekTo(progress)
                    mp.start()
                }
            }, 200L)
            true
        }.getOrDefault(false)
    }

    fun pausePlayback() {
        runCatching {
            if (videoView?.isPlaying == true) {
                videoView?.pause()
            }
        }
    }

    fun buildCastVideo(title: String, rawUrl: String): CastVideo? {
        if (rawUrl.isBlank()) return null
        val local = ControlManager.get().getAddress(true)
        val server = ControlManager.get().getAddress(false)
        val castUrl = if (!local.isNullOrBlank() && !server.isNullOrBlank() && rawUrl.startsWith(local)) {
            server + rawUrl.substring(local.length)
        } else {
            rawUrl
        }
        val headers = (lastPlayHeaders ?: webHeaderMap)?.let { HashMap(it) }
        return CastVideo(castUrl, title.ifBlank { "TVBox" }, headers, _state.value.positionMs.coerceAtLeast(0L))
    }

    private fun readTrackInfo(): TrackInfo? {
        val mp = videoView?.mediaPlayer ?: return null
        return runCatching {
            when (mp) {
                is IjkMediaPlayer -> mp.trackInfo
                is ExoPlayer -> mp.trackInfo
                else -> null
            }
        }.getOrNull()
    }

    fun handleSkipStartEndToggle(): String {
        val cur = _state.value.positionMs
        val dur = _state.value.durationMs
        val st = _state.value.skipStartSec
        val et = _state.value.skipEndSec
        if (dur <= 0L) {
            if (st > 0 || et > 0) {
                resetSkipTimes()
                return "已重置片头片尾"
            }
            return "请等待视频加载完成"
        }
        return if (cur <= dur / 2L) {
            if (st > 0) {
                resetSkipTimes()
                "已重置片头片尾"
            } else if (markSkipStart()) {
                val sec = _state.value.skipStartSec
                "已设置片头 ${formatSkipSec(sec)}"
            } else {
                "请在播放后设置片头"
            }
        } else {
            if (et > 0) {
                resetSkipTimes()
                "已重置片头片尾"
            } else if (markSkipEnd()) {
                val sec = _state.value.skipEndSec
                "已设置片尾 ${formatSkipSec(sec)}"
            } else {
                "请在视频后半段设置片尾"
            }
        }
    }

    private fun formatSkipSec(sec: Int): String {
        val m = sec / 60
        val s = sec % 60
        return String.format("%02d:%02d", m, s)
    }

    fun markSkipStart(): Boolean {
        val cur = _state.value.positionMs
        val dur = _state.value.durationMs
        if (cur <= 0L || (dur > 0L && cur > dur / 2L)) return false
        val sec = (cur / 1000L).toInt().coerceAtLeast(1)
        _state.update { it.copy(skipStartSec = sec) }
        persistPlayerCfg { put("st", sec) }
        return true
    }

    fun markSkipEnd(): Boolean {
        val cur = _state.value.positionMs
        val dur = _state.value.durationMs
        if (dur <= 0L || cur < dur / 2L) return false
        val sec = ((dur - cur).coerceAtLeast(0L) / 1000L).toInt()
        _state.update { it.copy(skipEndSec = sec) }
        persistPlayerCfg { put("et", sec) }
        return true
    }

    fun resetSkipStart() {
        _state.update { it.copy(skipStartSec = 0) }
        persistPlayerCfg { put("st", 0) }
    }

    fun resetSkipEnd() {
        _state.update { it.copy(skipEndSec = 0) }
        persistPlayerCfg { put("et", 0) }
    }

    fun resetSkipTimes() {
        _state.update { it.copy(skipStartSec = 0, skipEndSec = 0) }
        persistPlayerCfg {
            put("st", 0)
            put("et", 0)
        }
    }

    fun replay(resetProgress: Boolean) {
        val info = currentVodInfo
        val srcKey = currentSourceKey
        if (resetProgress && currentProgressKey.isNotBlank()) {
            runCatching { CacheManager.delete(MD5.string2MD5(currentProgressKey), 0) }
        } else {
            saveCurrentProgress()
        }
        val raw = lastRawPlayUrl
        if (!resetProgress && raw.isNotBlank() && currentSessionId != 0) {
            skipStartAppliedForSession = true
            startPlayback(currentSessionId, raw, lastPlayHeaders)
        } else if (info != null && srcKey.isNotBlank()) {
            playEpisode(info, srcKey)
        }
    }

    fun reparseWith(parseBean: ParseBean) {
        val rawUrl = currentWebUrl
        if (rawUrl.isBlank()) return
        val sessionId = currentSessionId.takeIf { it != 0 } ?: sessionSeq.incrementAndGet().also {
            currentSessionId = it
        }
        _state.update {
            it.copy(
                isLoading = true,
                selectedParseName = parseBean.name.orEmpty(),
                errorMessage = null,
            )
        }
        doParse(sessionId, currentPlayFlag, rawUrl, parseBean)
    }

    fun stopAndReset() {
        saveCurrentProgress()
        stopAllPendingTasks()
        pendingPlayback = null
        runCatching { sourceViewModel.cancelPlayRequest() }
        sessionSeq.incrementAndGet()
        currentSessionId = 0
        resetDanmuState()
        clearAllSubtitles()
        videoView?.let { vv ->
            runCatching {
                vv.pause()
                vv.release()
            }
        }
        _state.value = MobilePlayerState(
            longPressSpeed = Hawk.get(KEY_LONG_PRESS_SPEED, 2.0f).coerceIn(1.25f, 4.0f),
            danmuOpen = DanmuHelper.isOpen(),
        )
    }

    fun release() {
        stopAndReset()
        detachVideoView()
        runCatching {
            if (EventBus.getDefault().isRegistered(this)) {
                EventBus.getDefault().unregister(this)
            }
        }
        mainHandler.post {
            sourceViewModel.playResult.removeObserver(playObserver)
        }
        scope.cancel()
    }

    private fun handlePlayResult(info: JSONObject) {
        val sessionId = currentSessionId
        if (sessionId == 0) return

        resolveTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        resolveTimeoutRunnable = null

        val proKey = info.optString("proKey", "")
        if (proKey.isNotBlank()) {
            currentProgressKey = proKey
        }

        val msg = info.optString("msg", "")
        if (msg.isNotBlank()) {
            stopParse()
            _state.update { it.copy(isLoading = false, errorMessage = msg) }
            return
        }

        playSubtitle = info.optString("subt", "")
        val subtKey = info.optString("subtKey", "")
        if (subtKey.isNotBlank()) {
            subtitleCacheKey = subtKey
        }
        val subtitles = info.optJSONArray("subs")
        if (subtitles != null) {
            for (i in 0 until subtitles.length()) {
                val obj = subtitles.optJSONObject(i) ?: continue
                val subUrl = getSubtitleUrl(obj)
                val subName = obj.optString("name", "")
                if (subUrl.isNotBlank() && !isLyricSubtitle(subName) && playSubtitle.isBlank()) {
                    playSubtitle = subUrl
                }
            }
        }
        val danmaku = info.optString("danmaku", "").trim()

        val parse = info.optString("parse", "1") == "1"
        val jx = info.optString("jx", "0") == "1"
        val playUrl = info.optString("playUrl", "")
        val flag = info.optString("flag", "")
        val rawUrlObj = info.opt("url")
        var url = if (rawUrlObj is JSONArray) rawUrlObj.toString() else rawUrlObj?.toString().orEmpty()
        if (url.startsWith("[")) {
            url = firstUrlFromArray(url)
        }

        webUserAgent = null
        webHeaderMap = null
        val headers = extractHeaders(info)
        if (headers != null) {
            webHeaderMap = headers
            webUserAgent = getHeaderValue(headers, "user-agent")?.trim()
        }

        if (parse || jx) {
            val userJxList = (playUrl.isEmpty() && ApiConfig.get().vipParseFlags.contains(flag)) || jx
            initParse(sessionId, flag, userJxList, playUrl, url)
        } else {
            startPlayback(sessionId, playUrl + url, headers)
        }

        if (danmaku.isEmpty()) {
            checkDanmu("")
            searchDanmuAuto(sessionId)
        } else {
            checkDanmu(
                danmaku,
                DanmuLoadController.LoadCallback {
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            searchDanmuAuto(sessionId)
                        }
                    }
                },
            )
        }
    }

    private fun initParse(
        sessionId: Int,
        flag: String,
        useParse: Boolean,
        playUrl: String,
        url: String,
    ) {
        currentWebUrl = url
        _state.update { it.copy(usingParse = useParse) }
        var parseBean: ParseBean? = null
        if (useParse) {
            parseBean = ApiConfig.get().defaultParse
        } else {
            if (playUrl.startsWith("json:")) {
                parseBean = ParseBean().apply {
                    type = 1
                    this.url = playUrl.substring(5)
                }
            } else if (playUrl.startsWith("parse:")) {
                val parseRedirect = playUrl.substring(6)
                parseBean = ApiConfig.get().parseBeanList.firstOrNull { it.name == parseRedirect }
            }
            if (parseBean == null) {
                parseBean = ParseBean().apply {
                    type = 0
                    this.url = playUrl
                }
            }
        }
        if (parseBean == null) {
            parseBean = ParseBean().apply {
                type = 0
                this.url = playUrl
            }
        }
        doParse(sessionId, flag, url, parseBean)
    }

    private fun doParse(sessionId: Int, flag: String, rawUrl: String, pb: ParseBean) {
        stopParse()
        initParseLoadFound()

        when (pb.type) {
            4 -> parseMix(sessionId, flag, rawUrl, pb, isSuper = true)
            3 -> parseMix(sessionId, flag, rawUrl, pb, isSuper = false)
            0 -> {
                scheduleParseTimeout(sessionId)
                parseExtHeadersIntoWeb(pb.ext)
                loadWebView(sessionId, rawUrl, pb.url.orEmpty() + rawUrl)
            }
            1 -> {
                scheduleParseTimeout(sessionId)
                val reqHeaders = HttpHeaders()
                runCatching {
                    if (!pb.ext.isNullOrBlank()) {
                        extractHeaders(JSONObject(pb.ext))?.forEach { (k, v) ->
                            reqHeaders.put(k, v)
                        }
                    }
                }
                val requestUrl = pb.url.orEmpty() + encodeUrl(rawUrl)
                OkGo.get<String>(requestUrl)
                    .tag("json_jx")
                    .headers(reqHeaders)
                    .execute(object : AbsCallback<String>() {
                        override fun convertResponse(response: okhttp3.Response): String {
                            return response.body()?.string() ?: throw IllegalStateException("网络请求错误")
                        }

                        override fun onSuccess(response: Response<String>) {
                            if (currentSessionId != sessionId) return
                            val json = response.body().orEmpty()
                            runCatching {
                                val rs = jsonParse(rawUrl, json)
                                if (rs == null) {
                                    _state.update { it.copy(isLoading = false, errorMessage = "解析错误") }
                                    return
                                }
                                val headers = extractHeaders(rs)
                                if (rs.optInt("parse", 0) == 1) {
                                    webHeaderMap = headers
                                    webUserAgent = headers?.let { getHeaderValue(it, "user-agent")?.trim() }
                                    loadWebView(
                                        sessionId,
                                        rawUrl,
                                        DefaultConfig.checkReplaceProxy(rs.getString("url")),
                                    )
                                } else {
                                    startPlayback(sessionId, rs.getString("url"), headers)
                                }
                            }.onFailure {
                                _state.update { it.copy(isLoading = false, errorMessage = "解析错误") }
                            }
                        }

                        override fun onError(response: Response<String>) {
                            super.onError(response)
                            if (currentSessionId != sessionId) return
                            _state.update { it.copy(isLoading = false, errorMessage = "解析错误") }
                        }
                    })
            }
            2 -> {
                scheduleParseTimeout(sessionId)
                val jxs = LinkedHashMap<String, String>()
                ApiConfig.get().parseBeanList.forEach { p ->
                    if (p.type == 1) {
                        jxs[p.name] = p.mixUrl()
                    }
                }
                val executor = Executors.newSingleThreadExecutor().also { parseExecutor = it }
                executor.execute {
                    if (currentSessionId != sessionId) return@execute
                    val rs = runCatching { ApiConfig.get().jsonExt(pb.url, jxs, rawUrl) }.getOrNull()
                    if (currentSessionId != sessionId) return@execute
                    if (rs == null || !rs.has("url") || rs.optString("url").isEmpty()) {
                        mainHandler.post {
                            if (currentSessionId == sessionId) {
                                _state.update { it.copy(isLoading = false, errorMessage = "解析错误") }
                            }
                        }
                    } else {
                        val headers = extractHeaders(rs)
                        val parseWv = rs.optInt("parse", 0) == 1
                        val parsedUrl = rs.optString("url", "")
                        mainHandler.post {
                            if (currentSessionId != sessionId) return@post
                            if (parseWv) {
                                loadWebView(
                                    sessionId,
                                    rawUrl,
                                    DefaultConfig.checkReplaceProxy(parsedUrl),
                                )
                            } else {
                                startPlayback(sessionId, parsedUrl, headers)
                            }
                        }
                    }
                }
            }
            else -> {
                scheduleParseTimeout(sessionId)
                loadWebView(sessionId, rawUrl, pb.url.orEmpty() + rawUrl)
            }
        }
    }

    private fun parseMix(
        sessionId: Int,
        flag: String,
        rawUrl: String,
        pb: ParseBean,
        isSuper: Boolean,
    ) {
        scheduleParseTimeout(sessionId)
        val jxs = LinkedHashMap<String, HashMap<String, String>>()
        var extendName = ""
        ApiConfig.get().parseBeanList.forEach { p ->
            val data = HashMap<String, String>()
            data["url"] = p.url.orEmpty()
            if (p.url == pb.url) {
                extendName = p.name.orEmpty()
            }
            data["type"] = p.type.toString()
            data["ext"] = p.ext.orEmpty()
            jxs[p.name] = data
        }
        val executor = Executors.newSingleThreadExecutor().also { parseExecutor = it }
        executor.execute {
            if (currentSessionId != sessionId) return@execute
            if (isSuper) {
                val rs = runCatching { SuperParse.parse(jxs, "${flag}123", rawUrl) }.getOrNull()
                if (currentSessionId != sessionId) return@execute
                if (rs == null || !rs.has("url") || rs.optString("url").isEmpty()) {
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            _state.update { it.copy(isLoading = false, errorMessage = "解析错误") }
                        }
                    }
                    return@execute
                }
                if (rs.has("parse") && rs.optInt("parse", 0) == 1) {
                    if (rs.has("ua")) {
                        webUserAgent = rs.optString("ua").trim()
                    }
                    val mixParseUrl = DefaultConfig.checkReplaceProxy(rs.optString("url", ""))
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            stopParse()
                            scheduleParseTimeout(sessionId)
                            loadWebView(sessionId, rawUrl, mixParseUrl)
                            val subExecutor = Executors.newSingleThreadExecutor().also { parseExecutor = it }
                            subExecutor.execute {
                                val res = runCatching { SuperParse.doJsonJx(rawUrl) }.getOrNull()
                                if (currentSessionId == sessionId && res != null && res.has("url")) {
                                    val headers = extractHeaders(res)
                                    mainHandler.post {
                                        if (currentSessionId == sessionId) {
                                            destroySniffWebView()
                                            startPlayback(sessionId, res.optString("url", ""), headers)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val headers = extractHeaders(rs)
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            startPlayback(sessionId, rs.optString("url", ""), headers)
                        }
                    }
                }
            } else {
                val rs = runCatching {
                    ApiConfig.get().jsonExtMix("${flag}111", pb.url, extendName, jxs, rawUrl)
                }.getOrNull()
                if (currentSessionId != sessionId) return@execute
                if (rs == null || !rs.has("url") || rs.optString("url").isEmpty()) {
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            _state.update { it.copy(isLoading = false, errorMessage = "解析错误") }
                        }
                    }
                    return@execute
                }
                if (rs.has("parse") && rs.optInt("parse", 0) == 1) {
                    if (rs.has("ua")) {
                        webUserAgent = rs.optString("ua").trim()
                    }
                    val mixParseUrl = DefaultConfig.checkReplaceProxy(rs.optString("url", ""))
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            stopParse()
                            scheduleParseTimeout(sessionId)
                            loadWebView(sessionId, rawUrl, mixParseUrl)
                        }
                    }
                } else {
                    val headers = extractHeaders(rs)
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            startPlayback(sessionId, rs.optString("url", ""), headers)
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun loadWebView(sessionId: Int, webUrl: String, targetUrl: String) {
        if (currentSessionId != sessionId) return
        destroySniffWebView()
        if (targetUrl.isBlank()) {
            _state.update { it.copy(isLoading = false, errorMessage = "无效播放地址") }
            return
        }

        val activity = context as? Activity
        val webView = WebView(activity ?: context.applicationContext).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            clearFocus()
            overScrollMode = View.OVER_SCROLL_ALWAYS
            setBackgroundColor(Color.BLACK)

            val settings = this.settings
            settings.setNeedInitialFocus(false)
            settings.allowContentAccess = true
            settings.allowFileAccess = true
            settings.allowUniversalAccessFromFileURLs = true
            settings.allowFileAccessFromFileURLs = true
            settings.databaseEnabled = true
            settings.domStorageEnabled = true
            settings.javaScriptEnabled = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
                settings.mediaPlaybackRequiresUserGesture = false
            }
            settings.blockNetworkImage = !Hawk.get(HawkConfig.DEBUG_OPEN, false)
            settings.useWideViewPort = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.setSupportZoom(false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.defaultTextEncodingName = "utf-8"

            if (!webUserAgent.isNullOrBlank()) {
                settings.userAgentString = webUserAgent
            }

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = false
                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean = true
                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean = true
                override fun onJsPrompt(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    defaultValue: String?,
                    result: JsPromptResult?,
                ): Boolean = true
            }

            webViewClient = object : WebViewClient() {
                @SuppressLint("WebViewClientOnReceivedSslError")
                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    handler?.proceed()
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean = false

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!url.isNullOrBlank() && url != "about:blank" && view != null) {
                        evaluateScript(currentSourceBean, url, view)
                    }
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString().orEmpty()
                    if (reqUrl.isBlank()) return null
                    val reqHeaders = HashMap<String, String>().apply {
                        request?.requestHeaders?.forEach { (k, v) -> put(k, v) }
                    }
                    return checkIsVideo(sessionId, webUrl, reqUrl, reqHeaders)
                }
            }
        }

        activity?.addContentView(webView, ViewGroup.LayoutParams(1, 1))
        sniffWebView = webView

        val headers = webHeaderMap
        if (!headers.isNullOrEmpty()) {
            webView.loadUrl(targetUrl, headers)
        } else {
            webView.loadUrl(targetUrl)
        }
    }

    private fun checkIsVideo(
        sessionId: Int,
        webUrl: String,
        url: String,
        headers: HashMap<String, String>,
    ): WebResourceResponse? {
        if (currentSessionId != sessionId) return AdBlocker.createEmptyResource()
        if (url.endsWith("/favicon.ico")) {
            return if (url.startsWith("http://127.0.0.1")) {
                WebResourceResponse("image/x-icon", "UTF-8", null)
            } else {
                null
            }
        }
        if (VideoParseRuler.isFilter(webUrl, url)) {
            return null
        }
        val ad = loadedUrls.getOrPut(url) { AdBlocker.isAd(url) }
        if (!ad && checkVideoFormat(webUrl, url)) {
            if (loadFoundCount.incrementAndGet() == 1) {
                val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (!cookie.isNullOrBlank()) {
                    headers["Cookie"] = " $cookie"
                }
                mainHandler.post {
                    if (currentSessionId == sessionId) {
                        stopParse()
                        runCatching { SuperParse.stopJsonJx() }
                        startPlayback(sessionId, url, headers)
                    }
                }
            }
        }
        return if (ad || loadFoundCount.get() > 0) {
            AdBlocker.createEmptyResource()
        } else {
            null
        }
    }

    private fun checkVideoFormat(webUrl: String, url: String): Boolean {
        return runCatching {
            if (url.contains("url=http") || url.contains(".html")) {
                return@runCatching false
            }
            val sb = currentSourceBean
            if (sb != null && sb.type == 3) {
                val sp = ApiConfig.get().getCSP(sb)
                if (sp != null && sp.manualVideoCheck()) {
                    return@runCatching sp.isVideoFormat(url)
                }
            }
            VideoParseRuler.checkIsVideoForParse(webUrl, url)
        }.getOrDefault(false)
    }

    private fun evaluateScript(sourceBean: SourceBean?, url: String, webView: WebView) {
        var clickSelector = sourceBean?.clickSelector?.trim().orEmpty()
        if (clickSelector.isEmpty()) {
            clickSelector = VideoParseRuler.getHostScript(url).orEmpty()
        }
        if (clickSelector.isEmpty()) return
        val js = if (clickSelector.contains(";") && !clickSelector.endsWith(";")) {
            val parts = clickSelector.split(";", limit = 2)
            if (!url.contains(parts[0])) return
            parts[1].trim()
        } else {
            clickSelector
        }
        if (js.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            webView.evaluateJavascript(js, null)
        } else {
            webView.loadUrl("javascript:$js")
        }
    }

    private fun startPlayback(
        sessionId: Int,
        rawPlayUrl: String,
        headers: HashMap<String, String>?,
    ) {
        if (currentSessionId != sessionId) return
        stopParse()

        val vv = videoView
        if (rawPlayUrl.isBlank()) {
            _state.update { it.copy(isLoading = false, errorMessage = "未获取到有效播放地址") }
            return
        }
        if (vv == null) {
            pendingPlayback = PendingPlayback(sessionId, rawPlayUrl, headers)
            return
        }

        lastRawPlayUrl = rawPlayUrl
        lastPlayHeaders = headers

        var finalUrl = attachProxySiteKey(rawPlayUrl)
        val forceExo = finalUrl.startsWith("data:application/dash+xml;base64,") ||
            finalUrl.contains(".mpd") ||
            finalUrl.contains("type=mpd")
        if (finalUrl.startsWith("data:application/dash+xml;base64,")) {
            App.getInstance().dashData = finalUrl.split("base64,")[1]
            finalUrl = ControlManager.get().getAddress(true) + "dash/proxy.mpd"
        }

        LOG.i("$TAG: startPlayback url=$finalUrl forceExo=$forceExo")
        _state.update { it.copy(currentPlayUrl = finalUrl, isLoading = true, errorMessage = null) }

        applyPlayerConfig(vv, forceExo)
        val savedPos = readSavedProgress(currentProgressKey)
        if (vv.mediaPlayer != null) {
            runCatching { vv.release() }
        }
        vv.setProgressKey(currentProgressKey)
        if (!headers.isNullOrEmpty()) {
            vv.setUrl(finalUrl, headers)
        } else {
            vv.setUrl(finalUrl)
        }
        if (savedPos > 0L) {
            vv.skipPositionWhenPlay(savedPos.toInt())
        }
        schedulePrepareTimeout(sessionId)
        vv.start()
    }

    private fun applyPlayerConfig(target: MyVideoView, forceExo: Boolean) {
        val s = _state.value
        val effectiveType = if (forceExo) 2 else if (s.playerType == 0) 2 else s.playerType
        val cfg = JSONObject().apply {
            put("pl", effectiveType)
            put("pr", Hawk.get(HawkConfig.PLAY_RENDER, 0))
            put("ijk", s.ijkCodec.ifBlank { Hawk.get(HawkConfig.IJK_CODEC, "硬解码") })
            put("sc", s.scaleType)
        }
        PlayerHelper.updateCfg(target, cfg, if (forceExo) 2 else -1)
    }

    private fun parseVodPlayerCfg(vodInfo: VodInfo, sourceBean: SourceBean?): JSONObject {
        val cfg = runCatching {
            if (!vodInfo.playerCfg.isNullOrBlank()) JSONObject(vodInfo.playerCfg) else JSONObject()
        }.getOrElse { JSONObject() }
        if (!cfg.has("pl")) {
            val sp = sourceBean?.playerType ?: -1
            cfg.put("pl", if (sp == -1) Hawk.get(HawkConfig.PLAY_TYPE, 2) else sp)
        }
        if (cfg.optInt("pl", 2) == 0) {
            cfg.put("pl", 2)
        }
        if (!cfg.has("ijk")) cfg.put("ijk", Hawk.get(HawkConfig.IJK_CODEC, "硬解码"))
        if (!cfg.has("sc")) cfg.put("sc", Hawk.get(HawkConfig.PLAY_SCALE, 0))
        if (!cfg.has("sp")) cfg.put("sp", 1.0)
        if (!cfg.has("st")) cfg.put("st", 0)
        if (!cfg.has("et")) cfg.put("et", 0)
        return cfg
    }

    private inline fun persistPlayerCfg(block: JSONObject.() -> Unit) {
        val info = currentVodInfo ?: return
        val cfg = parseVodPlayerCfg(info, currentSourceBean)
        cfg.block()
        info.playerCfg = cfg.toString()
        if (currentSourceKey.isNotBlank()) {
            runCatching { RoomDataManger.insertVodRecord(currentSourceKey, info) }
        }
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                if (!isSeeking) {
                    val vv = videoView
                    if (vv != null && vv.isPlaying) {
                        val pos = vv.currentPosition.coerceAtLeast(0L)
                        val dur = vv.duration.coerceAtLeast(0L)
                        val skipEndMs = _state.value.skipEndSec * 1000L
                        if (skipEndMs > 0L && dur > skipEndMs && pos >= dur - skipEndMs) {
                            stopProgressTicker()
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    isPlaying = false,
                                    positionMs = dur,
                                    completedSeq = it.completedSeq + 1,
                                )
                            }
                        } else {
                            _state.update { it.copy(positionMs = pos, durationMs = dur) }
                        }
                    }
                }
                delay(500L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun scheduleParseTimeout(sessionId: Int) {
        parseTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        val timeout = Runnable {
            if (currentSessionId == sessionId && _state.value.isLoading && !_state.value.isPlaying) {
                stopParse()
                _state.update { it.copy(isLoading = false, errorMessage = "视频嗅探超时") }
            }
        }
        parseTimeoutRunnable = timeout
        mainHandler.postDelayed(timeout, PARSE_TIMEOUT_MS)
    }

    private fun initParseLoadFound() {
        loadFoundCount.set(0)
        loadedUrls.clear()
    }

    private fun stopParse() {
        parseTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        parseTimeoutRunnable = null
        destroySniffWebView()
        runCatching { OkGo.getInstance().cancelTag("play") }
        runCatching { OkGo.getInstance().cancelTag("json_jx") }
        runCatching { parseExecutor?.shutdownNow() }
        parseExecutor = null
    }

    private fun schedulePrepareTimeout(sessionId: Int) {
        cancelPrepareTimeout()
        val timeout = Runnable {
            if (currentSessionId == sessionId && _state.value.isLoading && !_state.value.isPlaying) {
                LOG.i("$TAG: prepare timeout")
                _state.update { it.copy(isLoading = false, errorMessage = "播放加载超时") }
            }
        }
        playPrepareTimeoutRunnable = timeout
        mainHandler.postDelayed(timeout, PREPARE_TIMEOUT_MS)
    }

    private fun cancelPrepareTimeout() {
        playPrepareTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        playPrepareTimeoutRunnable = null
    }

    private fun saveCurrentProgress() {
        val vv = videoView ?: return
        val key = currentProgressKey
        if (key.isBlank()) return
        val pos = runCatching { vv.currentPosition }.getOrDefault(0L)
        if (pos > 0L) {
            runCatching { CacheManager.save(MD5.string2MD5(key), pos) }
        }
    }

    private fun stopAllPendingTasks() {
        resolveTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        resolveTimeoutRunnable = null
        cancelPrepareTimeout()
        stopParse()
        stopProgressTicker()
        runCatching { SuperParse.stopJsonJx() }
    }

    private fun destroySniffWebView() {
        sniffWebView?.let { wv ->
            runCatching {
                wv.stopLoading()
                wv.loadUrl("about:blank")
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        sniffWebView = null
    }

    private fun jsonParse(input: String, json: String): JSONObject? {
        val jsonPlayData = JSONObject(json)
        val playData = jsonPlayData.optJSONObject("data") ?: jsonPlayData
        var url = playData.optString("url", jsonPlayData.optString("url", ""))
        if (url.startsWith("//")) {
            url = "http:$url"
        }
        var parse = false
        if (url.startsWith("video://")) {
            url = url.substring(8)
            parse = true
        }
        url = DefaultConfig.checkReplaceProxy(url)
        if (!url.startsWith("http") && !url.startsWith("data:application")) {
            return null
        }
        parse = parse || playData.optInt("parse", jsonPlayData.optInt("parse", 0)) == 1
        val headers = JSONObject()
        extractHeaders(jsonPlayData)?.forEach { (k, v) -> headers.put(k, v) }
        extractHeaders(playData)?.forEach { (k, v) -> headers.put(k, v) }
        val ua = playData.optString("user-agent", jsonPlayData.optString("user-agent", ""))
        if (ua.trim().isNotEmpty()) {
            headers.put("User-Agent", " $ua")
        }
        val referer = playData.optString("referer", jsonPlayData.optString("referer", ""))
        if (referer.trim().isNotEmpty()) {
            headers.put("Referer", " $referer")
        }
        return JSONObject().apply {
            put("header", headers)
            put("url", url)
            put("parse", if (parse) 1 else 0)
        }
    }

    private fun parseExtHeadersIntoWeb(ext: String?) {
        if (ext.isNullOrBlank()) return
        runCatching {
            val headerMap = extractHeaders(JSONObject(ext)) ?: return
            val reqHeaders = HashMap<String, String>()
            headerMap.forEach { (k, v) ->
                if (k.equals("user-agent", ignoreCase = true)) {
                    webUserAgent = v.trim()
                } else {
                    reqHeaders[k] = v
                }
            }
            if (reqHeaders.isNotEmpty()) {
                webHeaderMap = reqHeaders
            }
        }
    }

    private fun encodeUrl(url: String): String = runCatching {
        URLEncoder.encode(url, "UTF-8")
    }.getOrDefault(url)

    private fun readSavedProgress(key: String): Long {
        if (key.isBlank()) return 0L
        val cached = CacheManager.getCache(MD5.string2MD5(key)) ?: return 0L
        return when (cached) {
            is Long -> cached
            is Int -> cached.toLong()
            is String -> cached.toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    private fun attachProxySiteKey(url: String): String {
        if (url.isBlank() || currentSourceKey.isBlank()) return url
        val proxyPrefix = ControlManager.get().getAddress(true) + "proxy?"
        if (!url.startsWith(proxyPrefix) || url.contains("siteKey=")) return url
        return runCatching {
            url + (if (url.contains("?")) "&" else "?") + "siteKey=" + URLEncoder.encode(currentSourceKey, "UTF-8")
        }.getOrElse {
            url + (if (url.contains("?")) "&" else "?") + "siteKey=" + currentSourceKey
        }
    }

    private fun firstUrlFromArray(jsonArrayStr: String): String = runCatching {
        val arr = JSONArray(jsonArrayStr)
        for (i in 0 until arr.length()) {
            val item = arr.optString(i)
            if (item.contains("http")) return@runCatching item
        }
        ""
    }.getOrDefault("")

    private fun extractHeaders(obj: JSONObject?): HashMap<String, String>? {
        if (obj == null) return null
        val map = HashMap<String, String>()
        appendHeaders(map, obj.opt("header"))
        appendHeaders(map, obj.opt("headers"))
        return map.takeIf { it.isNotEmpty() }
    }

    private fun appendHeaders(target: HashMap<String, String>, raw: Any?) {
        if (raw == null || raw === JSONObject.NULL) return
        val json = when (raw) {
            is JSONObject -> raw
            is String -> runCatching { JSONObject(raw.trim()) }.getOrNull()
            else -> null
        } ?: return
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.isNotBlank()) {
                target[k] = json.optString(k, "")
            }
        }
    }

    private fun getHeaderValue(headers: Map<String, String>, targetKey: String): String? {
        headers.forEach { (k, v) ->
            if (k.equals(targetKey, ignoreCase = true)) return v
        }
        return null
    }

    private fun checkDanmu(danmu: String, callback: DanmuLoadController.LoadCallback? = null) {
        val controller = danmuLoadController
        if (controller == null) {
            pendingDanmuUrl = danmu.trim()
            return
        }
        val info = currentVodInfo
        val epName = info?.let {
            it.seriesMap?.get(it.playFlag)?.getOrNull(it.playIndex)?.name
        }.orEmpty()
        controller.check(danmu, info?.name.orEmpty(), epName, callback)
        _state.update { it.copy(hasDanmu = danmu.isNotBlank()) }
    }

    private fun searchDanmuAuto(sessionId: Int) {
        if (!DanmakuApi.canSearch()) return
        val info = currentVodInfo ?: return
        val epName = info.seriesMap?.get(info.playFlag)?.getOrNull(info.playIndex)?.name.orEmpty()
        DanmakuApi.search(
            info.name.orEmpty(),
            epName,
            object : DanmakuApi.SearchCallback {
                override fun onFound(url: String?) {
                    mainHandler.post {
                        if (currentSessionId == sessionId && !url.isNullOrBlank()) {
                            checkDanmu(url)
                        }
                    }
                }

                override fun onNotFound() {
                    mainHandler.post {
                        if (currentSessionId == sessionId) {
                            checkDanmu("")
                        }
                    }
                }
            },
        )
    }

    private fun startDanmuIfReady() {
        danmuLoadController?.startIfReady()
    }

    private fun resetDanmuState() {
        danmuLoadController?.reset()
    }

    private fun clearAllSubtitles() {
        hideExoInternalSubtitle()
        subtitleView?.let { sv ->
            sv.hasInternal = false
            sv.isInternal = false
            sv.visibility = View.GONE
            sv.destroy()
            sv.clearSubtitleCache()
        }
    }

    private fun initSubtitleView() {
        val vv = videoView ?: return
        val mp = vv.mediaPlayer ?: return
        val sv = subtitleView ?: return
        sv.hasInternal = false
        sv.isInternal = false
        hideExoInternalSubtitle()

        var trackInfo: TrackInfo? = null
        if (mp is IjkMediaPlayer) {
            trackInfo = mp.trackInfo
            if (trackInfo != null && trackInfo.subtitle.isNotEmpty()) {
                sv.hasInternal = true
            }
            mp.loadDefaultTrack(trackInfo, currentProgressKey)
            mp.setOnTimedTextListener(
                IMediaPlayer.OnTimedTextListener { _: IMediaPlayer?, text: IjkTimedText? ->
                    if (text == null) return@OnTimedTextListener
                    if (sv.isInternal) {
                        val sub = com.github.tvbox.osc.subtitle.model.Subtitle().apply {
                            content = text.text
                        }
                        sv.onSubtitleChanged(sub)
                    }
                },
            )
        } else if (mp is ExoPlayer) {
            trackInfo = mp.trackInfo
            if (trackInfo != null && trackInfo.subtitle.isNotEmpty()) {
                sv.hasInternal = true
                exoInternalSubtitle = true
                exoSubtitleView?.visibility = View.VISIBLE
                mp.setInternalSubtitleDelay(SubtitleHelper.getTimeDelay())
                mp.setOnCuesListener { cues -> onExoCues(cues) }
                applyExoSubtitleSettings()
            }
            mp.loadDefaultTrack(currentProgressKey)
        }

        _state.update { it.copy(hasInternalSubtitle = sv.hasInternal) }
        sv.bindToMediaPlayer(mp)
        sv.setPlaySubtitleCacheKey(subtitleCacheKey)

        val cachedPath = runCatching {
            CacheManager.getCache(MD5.string2MD5(subtitleCacheKey)) as? String
        }.getOrNull()

        when {
            !cachedPath.isNullOrEmpty() -> {
                hideExoInternalSubtitle()
                sv.setSubtitlePath(cachedPath)
                sv.visibility = View.VISIBLE
            }
            playSubtitle.isNotEmpty() -> {
                hideExoInternalSubtitle()
                sv.setSubtitlePath(playSubtitle)
                sv.visibility = View.VISIBLE
            }
            sv.hasInternal -> {
                if (mp is ExoPlayer) {
                    mp.setInternalSubtitleDelay(SubtitleHelper.getTimeDelay())
                    exoInternalSubtitle = true
                    exoSubtitleView?.visibility = View.VISIBLE
                    applyExoSubtitleSettings()
                } else if (mp is IjkMediaPlayer && trackInfo != null && trackInfo.subtitle.isNotEmpty()) {
                    sv.isInternal = true
                    sv.visibility = View.VISIBLE
                    val list = trackInfo.subtitle
                    val selectedId = trackInfo.getSubtitleSelected(true)
                    val mandarin = list.firstOrNull { it.language == "国语" }
                    if (mandarin != null) {
                        if (selectedId != mandarin.trackId) {
                            mp.setTrack(mandarin.trackId)
                        }
                    } else {
                        mp.setTrack(list.first().trackId)
                    }
                }
            }
        }
    }

    private fun hasExoInternalSubtitle(): Boolean {
        val mp = videoView?.mediaPlayer as? ExoPlayer ?: return false
        val info = mp.trackInfo
        return info != null && info.subtitle.isNotEmpty()
    }

    private fun hideExoInternalSubtitle() {
        exoInternalSubtitle = false
        exoCues.clear()
        exoSubtitleView?.let { view ->
            view.setCues(exoCues)
            view.visibility = View.GONE
        }
    }

    private fun onExoCues(cues: List<Cue>?) {
        if (!exoInternalSubtitle) return
        exoCues.clear()
        if (cues != null) exoCues.addAll(cues)
        mainHandler.post {
            applyExoSubtitleSettings()
        }
    }

    private fun applyExoSubtitleSettings() {
        val view = exoSubtitleView ?: return
        if (!exoInternalSubtitle) return
        val scale = SubtitleHelper.getExoSubtitleScale() / 100f
        val position = SubtitleHelper.getExoSubtitlePosition()
        view.setFractionalTextSize(0.0533f * scale)
        view.setBottomPaddingFraction((0.08f + position / 100f).coerceIn(0f, 0.9f))
        val displayCues = exoCues.map { cue ->
            if (cue.bitmap == null) {
                cue
            } else {
                val builder = cue.buildUpon()
                if (cue.size != Cue.DIMEN_UNSET) {
                    builder.setSize((cue.size * scale).coerceIn(0f, 1f))
                }
                if (cue.bitmapHeight != Cue.DIMEN_UNSET) {
                    builder.setBitmapHeight((cue.bitmapHeight * scale).coerceIn(0f, 1f))
                }
                if (cue.line != Cue.DIMEN_UNSET) {
                    builder.setLine((cue.line - position / 100f).coerceIn(0f, 1f), cue.lineType)
                }
                builder.build()
            }
        }
        view.setCues(displayCues)
    }

    fun applySubtitleTextStyle(style: Int) {
        val sv = subtitleView ?: return
        if (style == 0) {
            sv.setTextColor(context.resources.getColorStateList(R.color.color_FFFFFF, context.theme))
        } else if (style == 1) {
            sv.setTextColor(context.resources.getColorStateList(R.color.color_FFB6C1, context.theme))
        }
    }

    private fun getSubtitleUrl(obj: JSONObject?): String {
        if (obj == null) return ""
        var url = obj.optString("url", "")
        if (url.isNotBlank() && !FileUtils.hasExtension(url)) {
            val format = obj.optString("format", "")
            val name = obj.optString("name", "字幕")
            val ext = when (format) {
                "text/x-ssa" -> ".ass"
                "text/vtt" -> ".vtt"
                "text/lrc" -> ".lrc"
                else -> ".srt"
            }
            val filename = if (name.lowercase(Locale.ROOT).endsWith(ext)) name else "$name$ext"
            url += "#" + encodeUrl(filename)
        }
        return url
    }

    private fun isLyricSubtitle(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val value = name.lowercase(Locale.ROOT)
        return value.contains("lyric") || value.contains("lrc") || name.contains("歌词")
    }
}

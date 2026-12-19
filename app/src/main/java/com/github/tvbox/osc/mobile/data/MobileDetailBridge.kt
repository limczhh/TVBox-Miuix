package com.github.tvbox.osc.mobile.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Html
import android.widget.Toast
import androidx.lifecycle.Observer
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.base.App
import com.github.tvbox.osc.bean.AbsXml
import com.github.tvbox.osc.bean.Movie
import com.github.tvbox.osc.bean.VodInfo
import com.github.tvbox.osc.cache.RoomDataManger
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.ui.activity.DetailActivity
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.SearchHelper
import com.github.tvbox.osc.viewmodel.SourceViewModel
import com.lzy.okgo.OkGo
import com.orhanobut.hawk.Hawk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class DetailFlagUi(
    val name: String,
    val selected: Boolean,
)

data class DetailSeriesUi(
    val index: Int,
    val name: String,
    val url: String,
    val selected: Boolean,
)

data class DetailAltSourceUi(
    val vodId: String,
    val sourceKey: String,
    val sourceName: String,
    val title: String,
    val note: String,
    val pic: String,
    val rawVideo: Movie.Video,
)

data class DetailUiState(
    val vodId: String = "",
    val sourceKey: String = "",
    val sourceName: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val title: String = "",
    val pic: String = "",
    val year: String = "",
    val area: String = "",
    val lang: String = "",
    val type: String = "",
    val actor: String = "",
    val director: String = "",
    val description: String = "",
    val isCollected: Boolean = false,
    val isReverse: Boolean = false,
    val flags: List<DetailFlagUi> = emptyList(),
    val selectedFlag: String = "",
    val seriesGroups: List<String> = emptyList(),
    val selectedGroupIndex: Int = 0,
    val seriesList: List<DetailSeriesUi> = emptyList(),
    val selectedSeriesIndex: Int = 0,
    val currentPlayUrl: String = "",
    val playRequestVersion: Int = 0,
    val isSearchingAltSources: Boolean = false,
    val altSources: List<DetailAltSourceUi> = emptyList(),
) {
    val visibleSeries: List<DetailSeriesUi>
        get() {
            if (seriesList.isEmpty()) return emptyList()
            if (seriesGroups.isEmpty()) return seriesList
            val start = (selectedGroupIndex * MobileDetailBridge.GROUP_SIZE).coerceIn(0, seriesList.size)
            val end = ((selectedGroupIndex + 1) * MobileDetailBridge.GROUP_SIZE).coerceIn(start, seriesList.size)
            return seriesList.subList(start, end)
        }
}

class MobileDetailBridge(private val context: Context) {

    companion object {
        const val GROUP_SIZE = 20
        private const val ALT_SEARCH_THREADS = 6
        private const val ALT_SEARCH_TIMEOUT_SECONDS = 12L

        private val fallbackCandidatesCache = ConcurrentHashMap<String, List<Movie.Video>>()

        fun registerFallbackCandidates(title: String, candidates: List<Movie.Video>) {
            val key = title.trim()
            if (key.isNotEmpty() && candidates.isNotEmpty()) {
                fallbackCandidatesCache[key] = candidates
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val sourceViewModel = SourceViewModel()

    private var currentVodInfo: VodInfo? = null
    private var currentVideo: Movie.Video? = null
    private var requestedVodId: String = ""
    private var requestedSourceKey: String = ""
    private var requestedTitle: String = ""
    private var requestedPic: String = ""

    private var fallbackQueue: ArrayDeque<Movie.Video> = ArrayDeque()
    private val triedKeys = HashSet<String>()
    private var isUsingFallback = false

    @Volatile
    private var isDetailRequestPending = false

    private val altTokenSeq = AtomicInteger(0)

    @Volatile
    private var currentAltToken: String = ""
    private val pendingAltKeys = ConcurrentHashMap.newKeySet<String>()
    private var altExecutor: java.util.concurrent.ExecutorService? = null
    private var altScheduler: ScheduledExecutorService? = null

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private val detailObserver = Observer<AbsXml?> { absXml ->
        handleDetailResult(absXml)
    }

    private val actionObserver = Observer<JSONObject?> { json ->
        val msg = json?.optString("msg").orEmpty()
        if (msg.isNotBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    init {
        mainHandler.post {
            sourceViewModel.detailResult.observeForever(detailObserver)
            sourceViewModel.actionResult.observeForever(actionObserver)
        }
        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this)
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onRefreshEvent(event: RefreshEvent) {
        when (event.type) {
            RefreshEvent.TYPE_SEARCH_RESULT -> handleAltSearchResult(event.obj as? AbsXml)
        }
    }

    fun load(vodId: String, sourceKey: String, title: String, pic: String) {
        requestedVodId = vodId
        requestedSourceKey = sourceKey
        requestedTitle = title
        requestedPic = pic
        fallbackQueue.clear()
        triedKeys.clear()
        isUsingFallback = false

        val cachedCandidates = fallbackCandidatesCache[title.trim()].orEmpty()
        cachedCandidates.forEach { candidate ->
            val key = "${candidate.sourceKey.orEmpty()}|${candidate.id.orEmpty()}"
            if (key != "$sourceKey|$vodId") {
                fallbackQueue.addLast(candidate)
            }
        }

        val sourceName = runCatching { ApiConfig.get().getSource(sourceKey)?.name }.getOrNull()
            .orEmpty().ifBlank { sourceKey }
        val isCollected = runCatching { RoomDataManger.isVodCollect(sourceKey, vodId) }.getOrDefault(false)

        _state.value = DetailUiState(
            vodId = vodId,
            sourceKey = sourceKey,
            sourceName = sourceName,
            isLoading = true,
            title = title,
            pic = pic,
            isCollected = isCollected,
        )

        ensureConfigLoaded {
            requestDetailInternal(sourceKey, vodId, fallback = false)
        }
    }

    fun retry() {
        load(requestedVodId, requestedSourceKey, requestedTitle, requestedPic)
    }

    private fun requestDetailInternal(sourceKey: String, vodId: String, fallback: Boolean) {
        if (vodId.isBlank() || ApiConfig.get().getSource(sourceKey) == null) {
            if (!tryNextFallback()) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "当前站源不可用或缺少影片 ID",
                    )
                }
            }
            return
        }
        triedKeys.add("$sourceKey|$vodId")
        requestedSourceKey = sourceKey
        requestedVodId = vodId
        isUsingFallback = fallback
        val sourceName = runCatching { ApiConfig.get().getSource(sourceKey)?.name }.getOrNull()
            .orEmpty().ifBlank { sourceKey }
        val isCollected = runCatching { RoomDataManger.isVodCollect(sourceKey, vodId) }.getOrDefault(false)
        _state.update {
            it.copy(
                vodId = vodId,
                sourceKey = sourceKey,
                sourceName = sourceName,
                isLoading = true,
                errorMessage = null,
                isCollected = isCollected,
            )
        }
        isDetailRequestPending = true
        ioExecutor.execute {
            runCatching {
                sourceViewModel.getDetail(sourceKey, vodId, fallback)
            }.onFailure { th ->
                mainHandler.post {
                    if (!isDetailRequestPending) return@post
                    isDetailRequestPending = false
                    if (!tryNextFallback()) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = th.message ?: "加载详情失败",
                            )
                        }
                    }
                }
            }
        }
    }

    private fun handleDetailResult(absXml: AbsXml?) {
        if (!isDetailRequestPending) return
        val resultKey = absXml?.sourceKey.orEmpty()
        if (resultKey.isNotBlank() && resultKey != requestedSourceKey) return
        isDetailRequestPending = false
        val video = absXml?.movie?.videoList?.firstOrNull()
        if (video == null) {
            if (!tryNextFallback()) {
                val msg = absXml?.msg?.takeIf { it.isNotBlank() } ?: "未获取到影片详情"
                _state.update { it.copy(isLoading = false, errorMessage = msg) }
            }
            return
        }

        val info = VodInfo().apply {
            setVideo(video)
            sourceKey = requestedSourceKey
        }
        if (info.seriesMap.isNullOrEmpty()) {
            if (!tryNextFallback()) {
                currentVideo = video
                currentVodInfo = info
                publishVodState(video, info, emptyListError = "暂无可播放的选集")
            }
            return
        }

        val historyInfo = runCatching { RoomDataManger.getVodInfo(requestedSourceKey, info.id) }.getOrNull()
        if (historyInfo != null) {
            info.playFlag = historyInfo.playFlag
            info.playIndex = historyInfo.playIndex
            info.playNote = historyInfo.playNote
            info.reverseSort = historyInfo.reverseSort
            if (!historyInfo.playerCfg.isNullOrBlank()) {
                info.playerCfg = historyInfo.playerCfg
            }
            if (info.reverseSort) {
                info.reverse()
            }
        }
        if (info.playFlag.isNullOrBlank() || !info.seriesMap.containsKey(info.playFlag)) {
            info.playFlag = info.seriesMap.keys.firstOrNull()
        }
        val series = info.seriesMap[info.playFlag].orEmpty()
        info.playIndex = info.playIndex.coerceIn(0, (series.size - 1).coerceAtLeast(0))

        currentVideo = video
        currentVodInfo = info
        publishVodState(video, info, emptyListError = null)
    }

    private fun tryNextFallback(): Boolean {
        while (fallbackQueue.isNotEmpty()) {
            val next = fallbackQueue.removeFirst()
            val key = next.sourceKey.orEmpty()
            val id = next.id.orEmpty()
            if (key.isNotBlank() && id.isNotBlank() && !triedKeys.contains("$key|$id")) {
                if (ApiConfig.get().getSource(key) != null) {
                    requestDetailInternal(key, id, fallback = true)
                    return true
                }
            }
        }
        return false
    }

    private fun publishVodState(
        video: Movie.Video,
        info: VodInfo,
        emptyListError: String?,
        triggerPlay: Boolean = true,
    ) {
        val flagName = info.playFlag.orEmpty()
        val series = info.seriesMap?.get(flagName).orEmpty()
        val safeIndex = if (series.isEmpty()) 0 else info.playIndex.coerceIn(0, series.lastIndex)
        info.playIndex = safeIndex

        val flags = info.seriesFlags.orEmpty().map {
            DetailFlagUi(name = it.name.orEmpty(), selected = it.name == flagName)
        }
        val mappedSeries = series.mapIndexed { idx, s ->
            DetailSeriesUi(
                index = idx,
                name = s.name.orEmpty().ifBlank { "第${idx + 1}集" },
                url = s.url.orEmpty(),
                selected = idx == safeIndex,
            )
        }
        val groups = if (mappedSeries.size > GROUP_SIZE) {
            val count = (mappedSeries.size + GROUP_SIZE - 1) / GROUP_SIZE
            (0 until count).map { g ->
                val start = g * GROUP_SIZE + 1
                val end = minOf((g + 1) * GROUP_SIZE, mappedSeries.size)
                "$start-$end"
            }
        } else {
            emptyList()
        }
        val groupIdx = if (groups.isEmpty()) 0 else (safeIndex / GROUP_SIZE).coerceIn(0, groups.lastIndex)
        val playUrl = series.getOrNull(safeIndex)?.url.orEmpty()
        val sourceName = runCatching { ApiConfig.get().getSource(requestedSourceKey)?.name }.getOrNull()
            .orEmpty().ifBlank { requestedSourceKey }
        val isCollected = runCatching { RoomDataManger.isVodCollect(requestedSourceKey, info.id) }.getOrDefault(false)

        _state.update {
            it.copy(
                vodId = info.id.orEmpty(),
                sourceKey = requestedSourceKey,
                sourceName = sourceName,
                isLoading = false,
                errorMessage = emptyListError,
                title = video.name.orEmpty().ifBlank { requestedTitle },
                pic = video.pic.orEmpty().ifBlank { requestedPic },
                year = if (video.year > 0) video.year.toString() else "",
                area = video.area.orEmpty(),
                lang = video.lang.orEmpty(),
                type = video.type.orEmpty(),
                actor = cleanHtml(video.actor),
                director = cleanHtml(video.director),
                description = cleanHtml(video.des),
                isCollected = isCollected,
                isReverse = info.reverseSort,
                flags = flags,
                selectedFlag = flagName,
                seriesGroups = groups,
                selectedGroupIndex = groupIdx,
                seriesList = mappedSeries,
                selectedSeriesIndex = safeIndex,
                currentPlayUrl = playUrl,
                playRequestVersion = it.playRequestVersion + if (triggerPlay && emptyListError == null && mappedSeries.isNotEmpty()) 1 else 0,
            )
        }
    }

    fun selectFlag(flagName: String) {
        val info = currentVodInfo ?: return
        val video = currentVideo ?: return
        if (info.playFlag == flagName || !info.seriesMap.containsKey(flagName)) return
        info.playFlag = flagName
        val series = info.seriesMap[flagName].orEmpty()
        info.playIndex = info.playIndex.coerceIn(0, (series.size - 1).coerceAtLeast(0))
        publishVodState(video, info, emptyListError = null)
    }

    fun selectGroup(groupIndex: Int) {
        _state.update { state ->
            val max = (state.seriesGroups.size - 1).coerceAtLeast(0)
            state.copy(selectedGroupIndex = groupIndex.coerceIn(0, max))
        }
    }

    fun selectSeries(index: Int, autoPlayFull: Boolean = false) {
        val info = currentVodInfo ?: return
        val video = currentVideo ?: return
        val flagName = info.playFlag ?: return
        val series = info.seriesMap?.get(flagName).orEmpty()
        if (index !in series.indices) return
        info.playIndex = index
        val selected = series[index]
        info.playNote = selected.name.orEmpty()
        publishVodState(video, info, emptyListError = null)
        if (autoPlayFull) {
            openFullScreenPlayer()
        }
    }

    fun toggleReverseSort() {
        val info = currentVodInfo ?: return
        val video = currentVideo ?: return
        info.reverseSort = !info.reverseSort
        info.reverse()
        val series = info.seriesMap?.get(info.playFlag).orEmpty()
        if (series.isNotEmpty()) {
            info.playIndex = (series.size - 1 - info.playIndex).coerceIn(0, series.lastIndex)
        }
        publishVodState(video, info, emptyListError = null, triggerPlay = false)
    }

    fun toggleCollect() {
        val info = currentVodInfo ?: return
        val key = requestedSourceKey
        if (key.isBlank() || info.id.isNullOrBlank()) return
        val collected = RoomDataManger.isVodCollect(key, info.id)
        if (collected) {
            RoomDataManger.deleteVodCollect(key, info)
            Toast.makeText(context, "已取消收藏", Toast.LENGTH_SHORT).show()
        } else {
            RoomDataManger.insertVodCollect(key, info)
            Toast.makeText(context, "已加入收藏", Toast.LENGTH_SHORT).show()
        }
        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HISTORY_REFRESH))
        _state.update { it.copy(isCollected = !collected) }
    }

    fun openFullScreenPlayer() {
        val info = currentVodInfo ?: return
        val flagName = info.playFlag
        val seriesList = if (!flagName.isNullOrBlank()) info.seriesMap?.get(flagName) else null
        if (seriesList.isNullOrEmpty()) {
            Toast.makeText(context, "暂无可播放的剧集", Toast.LENGTH_SHORT).show()
            return
        }
        info.playIndex = info.playIndex.coerceIn(0, seriesList.lastIndex)
        info.playNote = seriesList[info.playIndex].name.orEmpty()
        runCatching {
            RoomDataManger.insertVodRecord(requestedSourceKey, info)
            EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HISTORY_REFRESH))
        }
        App.getInstance().vodInfo = info
        val intent = Intent(context, DetailActivity::class.java).apply {
            putExtras(
                Bundle().apply {
                    putString("id", info.id)
                    putString("sourceKey", requestedSourceKey)
                    putString("title", info.name)
                    putString("picture", info.pic)
                    putBoolean(DetailActivity.EXTRA_DIRECT_FULL_PLAY, true)
                },
            )
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }

    fun startAltSourceSearch() {
        val title = _state.value.title.trim()
        if (title.isEmpty()) return
        stopAltSearch()

        val allSources = runCatching { ApiConfig.get().sourceBeanList }
            .getOrDefault(emptyList())
            .filter { it != null && it.isSearchable && it.isChangeable && it.key != requestedSourceKey }
        if (allSources.isEmpty()) {
            _state.update { it.copy(isSearchingAltSources = false, altSources = emptyList()) }
            return
        }

        val token = "alt_${altTokenSeq.incrementAndGet()}"
        currentAltToken = token
        pendingAltKeys.clear()
        allSources.forEach { pendingAltKeys.add(it.key.orEmpty()) }

        _state.update { it.copy(isSearchingAltSources = true, altSources = emptyList()) }

        val exec = Executors.newFixedThreadPool(ALT_SEARCH_THREADS)
        val sched = Executors.newSingleThreadScheduledExecutor()
        altExecutor = exec
        altScheduler = sched

        allSources.forEach { bean ->
            val key = bean.key.orEmpty()
            sched.schedule({
                if (currentAltToken == token && pendingAltKeys.remove(key)) {
                    finishAltSearchIfDone()
                }
            }, ALT_SEARCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)

            runCatching {
                exec.execute {
                    if (currentAltToken != token) return@execute
                    runCatching {
                        sourceViewModel.getSearch(key, title, token)
                    }.onFailure {
                        if (currentAltToken == token && pendingAltKeys.remove(key)) {
                            finishAltSearchIfDone()
                        }
                    }
                }
            }.onFailure {
                if (currentAltToken == token && pendingAltKeys.remove(key)) {
                    finishAltSearchIfDone()
                }
            }
        }
    }

    private fun handleAltSearchResult(absXml: AbsXml?) {
        val token = absXml?.searchToken.orEmpty()
        if (token.isEmpty() || token != currentAltToken) return
        val sourceKey = absXml?.sourceKey.orEmpty()
        if (!pendingAltKeys.remove(sourceKey)) return

        val rawList = absXml?.movie?.videoList
        val targetTitle = _state.value.title.trim()
        val matched = if (!rawList.isNullOrEmpty()) {
            val sorted = runCatching { SearchHelper.sortSearchResults(rawList, targetTitle) }.getOrDefault(rawList)
            sorted.mapNotNull { video ->
                if (video == null || video.id.isNullOrBlank()) return@mapNotNull null
                val itemSourceKey = video.sourceKey.orEmpty().ifBlank { sourceKey }
                val sourceName = runCatching { ApiConfig.get().getSource(itemSourceKey)?.name }
                    .getOrNull().orEmpty().ifBlank { itemSourceKey }
                DetailAltSourceUi(
                    vodId = video.id.orEmpty(),
                    sourceKey = itemSourceKey,
                    sourceName = sourceName,
                    title = video.name.orEmpty(),
                    note = video.note.orEmpty(),
                    pic = video.pic.orEmpty(),
                    rawVideo = video,
                )
            }
        } else {
            emptyList()
        }

        _state.update { current ->
            val merged = if (matched.isNotEmpty()) current.altSources + matched else current.altSources
            current.copy(
                altSources = merged,
                isSearchingAltSources = pendingAltKeys.isNotEmpty(),
            )
        }
    }

    private fun finishAltSearchIfDone() {
        _state.update { it.copy(isSearchingAltSources = pendingAltKeys.isNotEmpty()) }
    }

    fun switchToAltSource(alt: DetailAltSourceUi) {
        stopAltSearch()
        requestDetailInternal(alt.sourceKey, alt.vodId, fallback = false)
    }

    fun stopAltSearch() {
        currentAltToken = ""
        pendingAltKeys.clear()
        runCatching { OkGo.getInstance().cancelTag("search") }
        runCatching { altExecutor?.shutdownNow() }
        altExecutor = null
        runCatching { altScheduler?.shutdownNow() }
        altScheduler = null
        _state.update { it.copy(isSearchingAltSources = false) }
    }

    fun preparePlayBundle(): Bundle? {
        val info = currentVodInfo ?: return null
        val flagName = info.playFlag
        val seriesList = if (!flagName.isNullOrBlank()) info.seriesMap?.get(flagName) else null
        if (seriesList.isNullOrEmpty()) return null
        info.playIndex = info.playIndex.coerceIn(0, seriesList.lastIndex)
        info.playNote = seriesList[info.playIndex].name.orEmpty()
        runCatching {
            RoomDataManger.insertVodRecord(requestedSourceKey, info)
            EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HISTORY_REFRESH))
        }
        App.getInstance().vodInfo = info
        return Bundle().apply {
            putString("sourceKey", requestedSourceKey)
        }
    }

    fun getPlayTarget(): Pair<VodInfo, String>? {
        val info = currentVodInfo ?: return null
        val flagName = info.playFlag
        val seriesList = if (!flagName.isNullOrBlank()) info.seriesMap?.get(flagName) else null
        if (seriesList.isNullOrEmpty()) return null
        info.playIndex = info.playIndex.coerceIn(0, seriesList.lastIndex)
        info.playNote = seriesList[info.playIndex].name.orEmpty()
        runCatching {
            RoomDataManger.insertVodRecord(requestedSourceKey, info)
            EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HISTORY_REFRESH))
        }
        return info to requestedSourceKey
    }

    private fun ensureConfigLoaded(onReady: () -> Unit) {
        val loadedSources = runCatching { ApiConfig.get().sourceBeanList }.getOrDefault(emptyList())
        val apiUrl = Hawk.get(HawkConfig.API_URL, "")
        if (loadedSources.isEmpty() && apiUrl.isNotBlank()) {
            ApiConfig.get().loadConfig(true, object : ApiConfig.LoadConfigCallback {
                override fun success() {
                    val spider = runCatching { ApiConfig.get().spider }.getOrDefault("")
                    if (!spider.isNullOrBlank()) {
                        ApiConfig.get().loadJar(true, spider, object : ApiConfig.LoadConfigCallback {
                            override fun success() { mainHandler.post(onReady) }
                            override fun notice(msg: String) = Unit
                            override fun error(msg: String) { mainHandler.post(onReady) }
                        })
                    } else {
                        mainHandler.post(onReady)
                    }
                }

                override fun notice(msg: String) = Unit
                override fun error(msg: String) { mainHandler.post(onReady) }
            }, context as? Activity)
            return
        }
        onReady()
    }

    private fun cleanHtml(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching {
            Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString().trim()
        }.getOrDefault(raw.trim())
    }

    fun reset() {
        isDetailRequestPending = false
        stopAltSearch()
        isUsingFallback = false
        fallbackQueue.clear()
        triedKeys.clear()
        currentVodInfo = null
        currentVideo = null
        _state.value = DetailUiState()
    }

    fun dispose() {
        stopAltSearch()
        mainHandler.post {
            sourceViewModel.detailResult.removeObserver(detailObserver)
            sourceViewModel.actionResult.removeObserver(actionObserver)
        }
        if (EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().unregister(this)
        }
        runCatching { ioExecutor.shutdownNow() }
    }
}

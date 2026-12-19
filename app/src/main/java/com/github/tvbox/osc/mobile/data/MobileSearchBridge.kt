package com.github.tvbox.osc.mobile.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.lifecycle.Observer
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.bean.AbsXml
import com.github.tvbox.osc.bean.Movie
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.ui.activity.DetailActivity
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.HistoryHelper
import com.github.tvbox.osc.util.SearchHelper
import com.github.tvbox.osc.viewmodel.SourceViewModel
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.lzy.okgo.OkGo
import com.lzy.okgo.callback.AbsCallback
import com.lzy.okgo.model.Response
import com.orhanobut.hawk.Hawk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class SearchSourceUi(
    val key: String,
    val name: String,
    val checked: Boolean,
)

data class SearchResultItemUi(
    val vodId: String,
    val sourceKey: String,
    val sourceName: String,
    val name: String,
    val pic: String,
    val note: String,
    val type: String,
    val isFolder: Boolean = false,
    val rawVideo: Movie.Video,
)

data class SearchSourceCountUi(
    val sourceKey: String,
    val sourceName: String,
    val count: Int,
)

data class SearchUiState(
    val query: String = "",
    val hasSearched: Boolean = false,
    val isSearching: Boolean = false,
    val completedSites: Int = 0,
    val totalSites: Int = 0,
    val history: List<String> = emptyList(),
    val hotWords: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val hotWordsLoading: Boolean = false,
    val sources: List<SearchSourceUi> = emptyList(),
    val results: List<SearchResultItemUi> = emptyList(),
    val selectedSourceFilter: String = "",
    val folderDepth: Int = 0,
    val isFolderLoading: Boolean = false,
    val statusMessage: String? = null,
) {
    val sourceCounts: List<SearchSourceCountUi>
        get() = results
            .groupBy { it.sourceKey }
            .map { (key, items) ->
                SearchSourceCountUi(
                    sourceKey = key,
                    sourceName = items.firstOrNull()?.sourceName.orEmpty().ifBlank { key },
                    count = items.size,
                )
            }

    val filteredResults: List<SearchResultItemUi>
        get() = if (selectedSourceFilter.isBlank()) {
            results
        } else {
            results.filter { it.sourceKey == selectedSourceFilter }
        }
}

class MobileSearchBridge(private val context: Context) {

    private companion object {
        const val HOT_SEARCH_URL =
            "https://movie.douban.com/j/search_subjects?type=tv&tag=%E7%83%AD%E9%97%A8&sort=recommend&page_limit=20&page_start=0"
        const val SUGGESTION_URL =
            "https://tv.aiseet.atianqi.com/i-tvbin/qtv_video/search/get_search_smart_box"
        const val SEARCH_THREAD_COUNT = 6
        const val SEARCH_SITE_TIMEOUT_SECONDS = 15L
        val DEFAULT_HOT_WORDS = listOf(
            "斗罗大陆",
            "凡人修仙传",
            "庆余年",
            "长相思",
            "莲花楼",
            "狂飙",
            "繁花",
            "仙逆",
            "完美世界",
            "狐妖小红娘",
        )
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sourceViewModel = SourceViewModel()
    private val searchTokenSeq = AtomicInteger(0)
    private val pendingSourceKeys = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var currentSearchToken: String = ""

    @Volatile
    private var searchExecutor: java.util.concurrent.ExecutorService? = null

    @Volatile
    private var timeoutExecutor: ScheduledExecutorService? = null

    @Volatile
    private var isFolderLoadingFlag: Boolean = false

    private data class FolderSnapshot(
        val results: List<SearchResultItemUi>,
        val selectedSourceFilter: String,
    )

    private val folderStack = ArrayList<FolderSnapshot>()
    private val listObserver = Observer<AbsXml?> { absXml ->
        handleFolderListLoaded(absXml)
    }

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        mainHandler.post {
            sourceViewModel.listResult.observeForever(listObserver)
        }
        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this)
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onRefreshEvent(event: RefreshEvent) {
        if (event.type == RefreshEvent.TYPE_SEARCH_RESULT) {
            handleSearchResult(event.obj as? AbsXml)
        }
    }

    fun initialize() {
        refreshHistoryAndPrefs()
        ensureConfigLoaded {
            refreshSources()
        }
        if (_state.value.hotWords.isEmpty()) {
            loadHotWords()
        }
    }

    fun refreshHistoryAndPrefs() {
        val history = runCatching {
            Hawk.get(HawkConfig.SEARCH_HISTORY, ArrayList<String>())
        }.getOrDefault(ArrayList()).filter { it.isNotBlank() }
        _state.update {
            it.copy(
                history = history,
            )
        }
    }

    fun refreshSources() {
        val allSources = runCatching { ApiConfig.get().sourceBeanList }
            .getOrDefault(emptyList())
            .filter { it != null && it.isSearchable }
        val checkedMap = SearchHelper.getSourcesForSearch()
        val uiSources = allSources.map { bean ->
            SearchSourceUi(
                key = bean.key.orEmpty(),
                name = bean.name.orEmpty().ifBlank { bean.key.orEmpty() },
                checked = checkedMap == null || checkedMap.containsKey(bean.key),
            )
        }
        _state.update { it.copy(sources = uiSources) }
    }

    fun updateCheckedSources(checkedKeys: Set<String>) {
        val sources = _state.value.sources
        val checkedMap = HashMap<String, String>()
        sources.forEach { source ->
            if (checkedKeys.contains(source.key)) {
                checkedMap[source.key] = "1"
            }
        }
        val isAll = sources.isNotEmpty() && checkedMap.size == sources.size
        SearchHelper.putCheckedSources(checkedMap, isAll)
        _state.update { current ->
            current.copy(
                sources = current.sources.map { it.copy(checked = checkedKeys.contains(it.key)) },
            )
        }
    }

    fun clearHistory() {
        HistoryHelper.clearSearchHistory()
        _state.update { it.copy(history = emptyList()) }
    }

    fun loadHotWords() {
        _state.update { it.copy(hotWordsLoading = true) }
        OkGo.get<String>(HOT_SEARCH_URL)
            .tag("mobile_hot_search")
            .headers("User-Agent", "Mozilla/5.0")
            .execute(object : AbsCallback<String>() {
                override fun convertResponse(response: okhttp3.Response): String {
                    return response.body()?.string().orEmpty()
                }

                override fun onSuccess(response: Response<String>) {
                    val words = runCatching {
                        val root = JsonParser.parseString(response.body()).asJsonObject
                        val subjects = root.getAsJsonArray("subjects")
                        val list = ArrayList<String>()
                        subjects?.forEach { element ->
                            val obj: JsonObject = element.asJsonObject
                            if (obj.has("title")) {
                                val title = obj.get("title").asString.trim()
                                if (title.isNotEmpty() && !list.contains(title)) {
                                    list.add(title)
                                }
                            }
                        }
                        list
                    }.getOrDefault(emptyList())
                    _state.update {
                        it.copy(
                            hotWords = if (words.isNotEmpty()) words else DEFAULT_HOT_WORDS,
                            hotWordsLoading = false,
                        )
                    }
                }

                override fun onError(response: Response<String>) {
                    _state.update {
                        it.copy(
                            hotWords = if (it.hotWords.isNotEmpty()) it.hotWords else DEFAULT_HOT_WORDS,
                            hotWordsLoading = false,
                        )
                    }
                }
            })
    }

    fun clearSuggestions() {
        runCatching { OkGo.getInstance().cancelTag("mobile_search_suggest") }
        _state.update { it.copy(suggestions = emptyList()) }
    }

    fun loadSuggestions(rawKey: String) {
        val key = rawKey.trim()
        if (key.isEmpty()) {
            clearSuggestions()
            return
        }
        runCatching { OkGo.getInstance().cancelTag("mobile_search_suggest") }
        OkGo.get<String>(SUGGESTION_URL)
            .tag("mobile_search_suggest")
            .params("format", "json")
            .params("page_num", 0)
            .params("page_size", 20)
            .params("key", key)
            .execute(object : AbsCallback<String>() {
                override fun convertResponse(response: okhttp3.Response): String {
                    return response.body()?.string().orEmpty()
                }

                override fun onSuccess(response: Response<String>) {
                    val list = runCatching {
                        val root = JsonParser.parseString(response.body()).asJsonObject
                        val groupDataArr = root
                            .getAsJsonObject("data")
                            .getAsJsonObject("search_data")
                            .getAsJsonArray("vecGroupData")
                            .get(0).asJsonObject
                            .getAsJsonArray("group_data")
                        val items = ArrayList<String>()
                        groupDataArr.forEach { element ->
                            val keywordTxt = element.asJsonObject
                                .getAsJsonObject("dtReportInfo")
                                .getAsJsonObject("reportData")
                                .get("keyword_txt")
                                .asString
                                .trim()
                            if (keywordTxt.isNotEmpty() && !items.contains(keywordTxt)) {
                                items.add(keywordTxt)
                            }
                        }
                        items
                    }.getOrDefault(emptyList())
                    _state.update { it.copy(suggestions = list) }
                }

                override fun onError(response: Response<String>) {
                    _state.update { it.copy(suggestions = emptyList()) }
                }
            })
    }

    fun search(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return
        }
        HistoryHelper.setSearchHistory(query)
        refreshHistoryAndPrefs()
        ensureConfigLoaded {
            refreshSources()
            startSearchInternal(query)
        }
    }

    private fun startSearchInternal(query: String) {
        stopExecutorsOnly()

        val allSources = runCatching { ApiConfig.get().sourceBeanList }
            .getOrDefault(emptyList())
            .filter { it != null && it.isSearchable }
            .toMutableList()
        val homeSource = runCatching { ApiConfig.get().homeSourceBean }.getOrNull()
        if (homeSource != null && allSources.remove(homeSource)) {
            allSources.add(0, homeSource)
        }

        val checkedMap = SearchHelper.getSourcesForSearch()
        val targetSources = allSources.filter { bean ->
            checkedMap == null || checkedMap.containsKey(bean.key)
        }

        val token = searchTokenSeq.incrementAndGet().toString()
        currentSearchToken = token
        pendingSourceKeys.clear()
        folderStack.clear()
        isFolderLoadingFlag = false

        if (targetSources.isEmpty()) {
            _state.update {
                it.copy(
                    query = query,
                    hasSearched = true,
                    isSearching = false,
                    completedSites = 0,
                    totalSites = 0,
                    results = emptyList(),
                    selectedSourceFilter = "",
                    folderDepth = 0,
                    isFolderLoading = false,
                    statusMessage = "没有指定搜索源",
                )
            }
            return
        }

        targetSources.forEach { bean ->
            pendingSourceKeys.add(bean.key.orEmpty())
        }

        _state.update {
            it.copy(
                query = query,
                hasSearched = true,
                isSearching = true,
                completedSites = 0,
                totalSites = targetSources.size,
                results = emptyList(),
                selectedSourceFilter = "",
                folderDepth = 0,
                isFolderLoading = false,
                statusMessage = null,
            )
        }

        val exec = Executors.newFixedThreadPool(SEARCH_THREAD_COUNT)
        val scheduler = Executors.newSingleThreadScheduledExecutor()
        searchExecutor = exec
        timeoutExecutor = scheduler

        targetSources.forEach { bean ->
            val key = bean.key.orEmpty()
            scheduler.schedule({
                if (currentSearchToken == token && pendingSourceKeys.remove(key)) {
                    updateProgressAndFinishIfDone()
                }
            }, SEARCH_SITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)

            runCatching {
                exec.execute {
                    if (currentSearchToken != token) {
                        return@execute
                    }
                    runCatching {
                        sourceViewModel.getSearch(key, query, token)
                    }.onFailure {
                        if (currentSearchToken == token && pendingSourceKeys.remove(key)) {
                            updateProgressAndFinishIfDone()
                        }
                    }
                }
            }.onFailure {
                if (currentSearchToken == token && pendingSourceKeys.remove(key)) {
                    updateProgressAndFinishIfDone()
                }
            }
        }
    }

    private fun handleSearchResult(absXml: AbsXml?) {
        val token = absXml?.searchToken.orEmpty()
        if (token.isEmpty() || token != currentSearchToken) {
            return
        }
        val sourceKey = absXml?.sourceKey.orEmpty()
        if (!pendingSourceKeys.remove(sourceKey)) {
            return
        }
        val rawList = absXml?.movie?.videoList
        val currentQuery = _state.value.query
        val mapped = if (!rawList.isNullOrEmpty()) {
            val sorted = runCatching {
                SearchHelper.sortSearchResults(rawList, currentQuery)
            }.getOrDefault(rawList)
            sorted.mapNotNull { video ->
                if (video == null) return@mapNotNull null
                val itemSourceKey = video.sourceKey.orEmpty().ifBlank { sourceKey }
                val sourceName = runCatching {
                    ApiConfig.get().getSource(itemSourceKey)?.name
                }.getOrNull().orEmpty().ifBlank { itemSourceKey }
                if (video.sourceKey.isNullOrBlank()) {
                    video.sourceKey = itemSourceKey
                }
                SearchResultItemUi(
                    vodId = video.id.orEmpty(),
                    sourceKey = itemSourceKey,
                    sourceName = sourceName,
                    name = video.name.orEmpty(),
                    pic = video.pic.orEmpty(),
                    note = video.note.orEmpty(),
                    type = video.type.orEmpty(),
                    isFolder = video.tag == "folder",
                    rawVideo = video,
                )
            }
        } else {
            emptyList()
        }

        _state.update { current ->
            val newResults = if (mapped.isNotEmpty()) current.results + mapped else current.results
            val completed = (current.totalSites - pendingSourceKeys.size).coerceIn(0, current.totalSites)
            val done = pendingSourceKeys.isEmpty()
            current.copy(
                results = newResults,
                completedSites = completed,
                isSearching = !done,
                statusMessage = if (done && newResults.isEmpty()) "未搜索到相关内容" else null,
            )
        }
    }

    private fun updateProgressAndFinishIfDone() {
        _state.update { current ->
            val completed = (current.totalSites - pendingSourceKeys.size).coerceIn(0, current.totalSites)
            val done = pendingSourceKeys.isEmpty()
            current.copy(
                completedSites = completed,
                isSearching = !done,
                statusMessage = if (done && current.results.isEmpty()) "未搜索到相关内容" else current.statusMessage,
            )
        }
    }

    fun selectSourceFilter(sourceKey: String) {
        _state.update { it.copy(selectedSourceFilter = sourceKey) }
    }

    fun cancelSearch(clearResults: Boolean = true) {
        currentSearchToken = ""
        pendingSourceKeys.clear()
        isFolderLoadingFlag = false
        stopExecutorsOnly()
        if (clearResults) {
            folderStack.clear()
            _state.update {
                it.copy(
                    hasSearched = false,
                    isSearching = false,
                    completedSites = 0,
                    totalSites = 0,
                    results = emptyList(),
                    selectedSourceFilter = "",
                    folderDepth = 0,
                    isFolderLoading = false,
                    statusMessage = null,
                )
            }
        } else {
            _state.update { it.copy(isSearching = false, isFolderLoading = false) }
        }
    }

    private fun stopExecutorsOnly() {
        runCatching { OkGo.getInstance().cancelTag("search") }
        runCatching { searchExecutor?.shutdownNow() }
        searchExecutor = null
        runCatching { timeoutExecutor?.shutdownNow() }
        timeoutExecutor = null
    }

    fun openResult(
        item: SearchResultItemUi,
        onOpenDetail: ((String, String, String, String) -> Unit)? = null,
    ) {
        if (item.isFolder) {
            openFolder(item)
            return
        }
        ensureConfigLoaded {
            val hasSource = runCatching { ApiConfig.get().getSource(item.sourceKey) != null }
                .getOrDefault(false)
            if (!hasSource || item.vodId.isBlank()) {
                Toast.makeText(context, "当前源不可用或缺少影片信息", Toast.LENGTH_SHORT).show()
                return@ensureConfigLoaded
            }
            if (onOpenDetail != null) {
                val targetTitle = item.name.trim()
                if (targetTitle.isNotEmpty()) {
                    val candidates = _state.value.results
                        .asSequence()
                        .filter { it.vodId.isNotBlank() && it.name.trim() == targetTitle }
                        .distinctBy { "${it.sourceKey}|${it.vodId}" }
                        .take(20)
                        .map { it.rawVideo }
                        .toList()
                    MobileDetailBridge.registerFallbackCandidates(targetTitle, candidates)
                }
                onOpenDetail(item.vodId, item.sourceKey, item.name, item.pic)
                return@ensureConfigLoaded
            }
            val bundle = Bundle().apply {
                putString("id", item.vodId)
                putString("sourceKey", item.sourceKey)
                putString("title", item.name)
                putDetailFallbackCandidates(this, item)
            }
            val intent = Intent(context, DetailActivity::class.java).apply {
                putExtras(bundle)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }
    }

    private fun openFolder(item: SearchResultItemUi) {
        ensureConfigLoaded {
            cancelSearch(clearResults = false)
            val snapshot = FolderSnapshot(
                results = _state.value.results,
                selectedSourceFilter = _state.value.selectedSourceFilter,
            )
            folderStack.add(snapshot)
            isFolderLoadingFlag = true
            _state.update {
                it.copy(
                    isFolderLoading = true,
                    folderDepth = folderStack.size,
                    statusMessage = null,
                )
            }
            sourceViewModel.getList(item.sourceKey, item.vodId)
        }
    }

    private fun handleFolderListLoaded(absXml: AbsXml?) {
        if (!isFolderLoadingFlag) return
        isFolderLoadingFlag = false
        val videos = absXml?.movie?.videoList
        if (videos.isNullOrEmpty()) {
            _state.update {
                it.copy(
                    results = emptyList(),
                    selectedSourceFilter = "",
                    isFolderLoading = false,
                    statusMessage = "该文件夹暂无内容",
                )
            }
            return
        }
        val mapped = videos.mapNotNull { video ->
            if (video == null) return@mapNotNull null
            val itemSourceKey = video.sourceKey.orEmpty()
            val sourceName = runCatching {
                ApiConfig.get().getSource(itemSourceKey)?.name
            }.getOrNull().orEmpty().ifBlank { itemSourceKey }
            SearchResultItemUi(
                vodId = video.id.orEmpty(),
                sourceKey = itemSourceKey,
                sourceName = sourceName,
                name = video.name.orEmpty(),
                pic = video.pic.orEmpty(),
                note = video.note.orEmpty(),
                type = video.type.orEmpty(),
                isFolder = video.tag == "folder",
                rawVideo = video,
            )
        }
        _state.update {
            it.copy(
                results = mapped,
                selectedSourceFilter = "",
                isFolderLoading = false,
                statusMessage = null,
            )
        }
    }

    fun navigateFolderUp(): Boolean {
        if (folderStack.isEmpty()) return false
        isFolderLoadingFlag = false
        val prev = folderStack.removeAt(folderStack.lastIndex)
        _state.update {
            it.copy(
                results = prev.results,
                selectedSourceFilter = prev.selectedSourceFilter,
                folderDepth = folderStack.size,
                isFolderLoading = false,
                statusMessage = null,
            )
        }
        return true
    }

    private fun putDetailFallbackCandidates(bundle: Bundle, selected: SearchResultItemUi) {
        val targetTitle = selected.name.trim()
        if (targetTitle.isEmpty()) return
        val candidates = ArrayList<Movie.Video>()
        val keys = HashSet<String>()
        for (item in _state.value.results) {
            if (item.vodId.isBlank() || item.name.trim() != targetTitle) continue
            val dedupKey = "${item.sourceKey}|${item.vodId}"
            if (keys.add(dedupKey)) {
                candidates.add(item.rawVideo)
                if (candidates.size >= 20) break
            }
        }
        if (candidates.isNotEmpty()) {
            bundle.putSerializable(DetailActivity.EXTRA_DETAIL_FALLBACK_CANDIDATES, candidates)
        }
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
                            override fun success() {
                                mainHandler.post(onReady)
                            }

                            override fun notice(msg: String) = Unit
                            override fun error(msg: String) {
                                mainHandler.post(onReady)
                            }
                        })
                    } else {
                        mainHandler.post(onReady)
                    }
                }

                override fun notice(msg: String) = Unit
                override fun error(msg: String) {
                    mainHandler.post(onReady)
                }
            }, context as? Activity)
            return
        }
        onReady()
    }

    fun dispose() {
        cancelSearch(clearResults = false)
        mainHandler.post {
            sourceViewModel.listResult.removeObserver(listObserver)
        }
        runCatching { OkGo.getInstance().cancelTag("mobile_hot_search") }
        runCatching { OkGo.getInstance().cancelTag("mobile_search_suggest") }
        if (EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().unregister(this)
        }
    }
}

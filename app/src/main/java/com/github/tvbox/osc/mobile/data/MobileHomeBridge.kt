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
import com.github.tvbox.osc.bean.AbsSortXml
import com.github.tvbox.osc.bean.AbsXml
import com.github.tvbox.osc.bean.Movie
import com.github.tvbox.osc.bean.MovieSort
import com.github.tvbox.osc.cache.RoomDataManger
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.mobile.MobileMainActivity
import com.github.tvbox.osc.ui.activity.DetailActivity
import com.github.tvbox.osc.ui.activity.LivePlayActivity
import com.github.tvbox.osc.util.DefaultConfig
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.UA
import com.github.tvbox.osc.viewmodel.SourceViewModel
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.lzy.okgo.OkGo
import com.orhanobut.hawk.Hawk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

data class HomeFilterOptionUi(
    val name: String,
    val value: String,
)

data class HomeFilterGroupUi(
    val key: String,
    val name: String,
    val options: List<HomeFilterOptionUi>,
)

data class HomeCategoryUi(
    val id: String,
    val name: String,
    val filters: List<HomeFilterGroupUi>,
    val filterSelect: Map<String, String>,
    val rawSortData: MovieSort.SortData,
) {
    val activeFilterCount: Int
        get() = filterSelect.values.count { it.isNotBlank() }
}

data class HomeVodItemUi(
    val vodId: String,
    val sourceKey: String,
    val name: String,
    val pic: String,
    val note: String,
    val type: String,
    val rawVideo: Movie.Video,
)

data class HomeCategoryPageState(
    val items: List<HomeVodItemUi> = emptyList(),
    val page: Int = 1,
    val pageCount: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loaded: Boolean = false,
    val errorMessage: String? = null,
) {
    val canLoadMore: Boolean
        get() = loaded && !isLoading && !isLoadingMore && page < pageCount
}

data class HomeSourceOptionUi(
    val key: String,
    val name: String,
)

data class HomeUiState(
    val sourceKey: String = "",
    val sourceName: String = "",
    val availableSources: List<HomeSourceOptionUi> = emptyList(),
    val isConfigured: Boolean = false,
    val isLoadingSort: Boolean = false,
    val sortError: String? = null,
    val categories: List<HomeCategoryUi> = emptyList(),
    val selectedCategoryId: String = "",
    val categoryStates: Map<String, HomeCategoryPageState> = emptyMap(),
) {
    val selectedCategoryIndex: Int
        get() = categories.indexOfFirst { it.id == selectedCategoryId }.coerceAtLeast(0)

    val selectedCategory: HomeCategoryUi?
        get() = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
}

class MobileHomeBridge(private val context: Context) {

    private companion object {
        const val HOME_RECOMMEND_ID = "my0"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val sourceViewModel = SourceViewModel()

    @Volatile
    private var loadingSourceKey: String? = null

    @Volatile
    private var activeListCategoryId: String? = null

    @Volatile
    private var activeListPage: Int = 1

    @Volatile
    private var hasAutoLaunchedLive = false

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val sortObserver = Observer<AbsSortXml?> { sortXml ->
        if (sortXml == null || sortXml.sourceKey.isNullOrBlank()) {
            return@Observer
        }
        val expectedKey = loadingSourceKey
        if (expectedKey != null && sortXml.sourceKey != expectedKey) {
            return@Observer
        }
        handleSortLoaded(sortXml)
    }

    private val listObserver = Observer<AbsXml?> { absXml ->
        if (absXml == null) {
            val catId = activeListCategoryId ?: return@Observer
            _state.update { state ->
                val prev = state.categoryStates[catId] ?: return@update state
                if (!prev.isLoading && !prev.isLoadingMore) return@update state
                state.copy(
                    categoryStates = state.categoryStates + (
                        catId to prev.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = prev.errorMessage ?: "加载失败",
                        )
                    ),
                )
            }
            return@Observer
        }
        handleListLoaded(absXml)
    }

    init {
        mainHandler.post {
            sourceViewModel.sortResult.observeForever(sortObserver)
            sourceViewModel.listResult.observeForever(listObserver)
        }
        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this)
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onRefreshEvent(event: RefreshEvent) {
        when (event.type) {
            RefreshEvent.TYPE_HOME_SOURCE_CHANGE,
            RefreshEvent.TYPE_API_URL_CHANGE,
            -> ensureLoaded(forceRefresh = true)
            RefreshEvent.TYPE_HISTORY_REFRESH -> {
                if (Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC) == 2 &&
                    _state.value.categories.any { it.id == HOME_RECOMMEND_ID }
                ) {
                    loadHistoryRecommendations()
                }
            }
            RefreshEvent.TYPE_PUSH_URL -> {
                val pushId = event.obj as? String
                if (!pushId.isNullOrBlank() &&
                    runCatching { ApiConfig.get().getSource("push_agent") != null }.getOrDefault(false)
                ) {
                    val intent = Intent(context, DetailActivity::class.java).apply {
                        putExtra("id", pushId)
                        putExtra("sourceKey", "push_agent")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    context.startActivity(intent)
                }
            }
        }
    }

    fun ensureLoaded(forceRefresh: Boolean = false) {
        val apiUrl = Hawk.get(HawkConfig.API_URL, "")
        if (apiUrl.isBlank()) {
            _state.update {
                HomeUiState(
                    isConfigured = false,
                    isLoadingSort = false,
                )
            }
            return
        }

        val currentHome = runCatching { ApiConfig.get().homeSourceBean }.getOrNull()
        val loadedSources = runCatching { ApiConfig.get().sourceBeanList }.getOrDefault(emptyList())
        if (loadedSources.isEmpty() || currentHome == null) {
            _state.update { it.copy(isConfigured = true, isLoadingSort = true, sortError = null) }
            ApiConfig.get().loadConfig(true, object : ApiConfig.LoadConfigCallback {
                override fun success() {
                    val spider = runCatching { ApiConfig.get().spider }.getOrDefault("")
                    if (!spider.isNullOrBlank()) {
                        ApiConfig.get().loadJar(true, spider, object : ApiConfig.LoadConfigCallback {
                            override fun success() {
                                mainHandler.post {
                                    maybeAutoLaunchLive()
                                    loadHomeSort()
                                }
                            }

                            override fun notice(msg: String) = Unit
                            override fun error(msg: String) {
                                mainHandler.post {
                                    maybeAutoLaunchLive()
                                    loadHomeSort()
                                }
                            }
                        })
                    } else {
                        mainHandler.post {
                            maybeAutoLaunchLive()
                            loadHomeSort()
                        }
                    }
                }

                override fun notice(msg: String) = Unit
                override fun error(msg: String) {
                    mainHandler.post {
                        _state.update {
                            it.copy(
                                isConfigured = true,
                                isLoadingSort = false,
                                sortError = msg.ifBlank { "配置加载失败" },
                            )
                        }
                    }
                }
            }, context as? Activity)
            return
        }

        val currentState = _state.value
        if (!forceRefresh &&
            currentState.sourceKey == currentHome.key &&
            currentState.categories.isNotEmpty()
        ) {
            return
        }
        maybeAutoLaunchLive()
        loadHomeSort()
    }

    private fun maybeAutoLaunchLive() {
        if (hasAutoLaunchedLive) return
        hasAutoLaunchedLive = true
        if (Hawk.get(HawkConfig.DEFAULT_LOAD_LIVE, false)) {
            val intent = Intent(context, LivePlayActivity::class.java).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }
    }

    private fun loadHomeSort() {
        val homeSource = runCatching { ApiConfig.get().homeSourceBean }.getOrNull()
        if (homeSource == null || homeSource.key.isNullOrBlank()) {
            _state.update {
                it.copy(
                    isConfigured = Hawk.get(HawkConfig.API_URL, "").isNotBlank(),
                    isLoadingSort = false,
                    sortError = "未找到可用主页源",
                )
            }
            return
        }
        loadingSourceKey = homeSource.key
        _state.update {
            it.copy(
                sourceKey = homeSource.key.orEmpty(),
                sourceName = homeSource.name.orEmpty().ifBlank { homeSource.key.orEmpty() },
                isConfigured = true,
                isLoadingSort = true,
                sortError = null,
            )
        }
        ioExecutor.execute {
            runCatching {
                sourceViewModel.getSort(homeSource.key)
            }.onFailure { th ->
                mainHandler.post {
                    _state.update {
                        it.copy(
                            isLoadingSort = false,
                            sortError = th.message ?: "分类加载失败",
                        )
                    }
                }
            }
        }
    }

    private fun handleSortLoaded(absXml: AbsSortXml) {
        val homeSource = runCatching { ApiConfig.get().homeSourceBean }.getOrNull()
        val sourceKey = absXml.sourceKey ?: homeSource?.key.orEmpty()
        val rawList = absXml.classes?.sortList ?: ArrayList()
        val adjusted = runCatching {
            DefaultConfig.adjustSort(sourceKey, rawList, true)
        }.getOrDefault(rawList)

        val rawCategories = adjusted.mapNotNull { sortData ->
            if (sortData == null || sortData.id.isNullOrBlank()) return@mapNotNull null
            val filterGroups = sortData.filters.orEmpty().mapNotNull { filter ->
                if (filter == null || filter.key.isNullOrBlank()) return@mapNotNull null
                val options = filter.values?.entries?.map { (label, value) ->
                    HomeFilterOptionUi(name = label, value = value)
                }.orEmpty()
                HomeFilterGroupUi(
                    key = filter.key.orEmpty(),
                    name = filter.name.orEmpty().ifBlank { filter.key.orEmpty() },
                    options = options,
                )
            }
            HomeCategoryUi(
                id = sortData.id.orEmpty(),
                name = sortData.name.orEmpty().ifBlank { sortData.id.orEmpty() },
                filters = filterGroups,
                filterSelect = sortData.filterSelect?.toMap() ?: emptyMap(),
                rawSortData = sortData,
            )
        }

        val homeRecMode = Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC)
        val recRawVideos = absXml.videoList ?: absXml.list?.videoList ?: emptyList()
        val recItems = mapVideos(recRawVideos, sourceKey)
        val hasOtherCategories = rawCategories.any { it.id != HOME_RECOMMEND_ID }
        val shouldHideRecommendTab = homeRecMode == 1 && recItems.isEmpty() && hasOtherCategories
        val categories = if (shouldHideRecommendTab) {
            rawCategories.filter { it.id != HOME_RECOMMEND_ID }
        } else {
            rawCategories
        }
        val hasRecommendTab = categories.any { it.id == HOME_RECOMMEND_ID }
        val initialCategoryStates = if (hasRecommendTab) {
            val initialRecState = when (homeRecMode) {
                1 -> HomeCategoryPageState(
                    items = recItems,
                    page = 1,
                    pageCount = 1,
                    loaded = true,
                )
                else -> HomeCategoryPageState(
                    isLoading = true,
                    page = 1,
                    pageCount = 1,
                    loaded = false,
                )
            }
            mapOf(HOME_RECOMMEND_ID to initialRecState)
        } else {
            emptyMap()
        }

        val firstCategoryId = categories.firstOrNull()?.id.orEmpty()
        val availableSources = runCatching { ApiConfig.get().switchSourceBeanList }
            .getOrDefault(emptyList())
            .map { bean ->
                HomeSourceOptionUi(
                    key = bean.key.orEmpty(),
                    name = bean.name.orEmpty().ifBlank { bean.key.orEmpty() },
                )
            }
        loadingSourceKey = null
        _state.update {
            it.copy(
                sourceKey = sourceKey,
                sourceName = homeSource?.name.orEmpty().ifBlank { sourceKey },
                availableSources = availableSources,
                isConfigured = true,
                isLoadingSort = false,
                sortError = null,
                categories = categories,
                selectedCategoryId = firstCategoryId,
                categoryStates = initialCategoryStates,
            )
        }

        if (hasRecommendTab) {
            when (homeRecMode) {
                0 -> loadDoubanRecommendations()
                2 -> loadHistoryRecommendations()
            }
        }
        if (firstCategoryId.isNotEmpty() && firstCategoryId != HOME_RECOMMEND_ID) {
            loadCategoryPage(firstCategoryId, page = 1)
        }
    }

    private fun loadDoubanRecommendations() {
        ioExecutor.execute {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DATE)
            val today = String.format(Locale.US, "%d%d%d", year, month, day)
            val cachedDay = Hawk.get("home_hot_day", "")
            val cachedJson = if (cachedDay == today) Hawk.get("home_hot", "") else ""

            val items = if (cachedJson.isNotBlank()) {
                parseDoubanHots(cachedJson)
            } else {
                emptyList()
            }
            if (items.isNotEmpty()) {
                updateRecommendState(items, error = null)
                return@execute
            }

            runCatching {
                val url = "https://movie.douban.com/j/new_search_subjects?sort=U&range=0,10&tags=&playable=1&start=0&year_range=$year,$year"
                val response = OkGo.get<String>(url)
                    .headers("User-Agent", UA.randomOne())
                    .execute()
                val body = response.body()?.string().orEmpty()
                if (body.isNotBlank()) {
                    Hawk.put("home_hot_day", today)
                    Hawk.put("home_hot", body)
                }
                parseDoubanHots(body)
            }.onSuccess { parsed ->
                updateRecommendState(parsed, error = if (parsed.isEmpty()) "暂无推荐内容" else null)
            }.onFailure { th ->
                updateRecommendState(emptyList(), error = th.message ?: "豆瓣热播加载失败")
            }
        }
    }

    private fun parseDoubanHots(json: String): List<HomeVodItemUi> = runCatching {
        val infoJson = Gson().fromJson(json, JsonObject::class.java) ?: return emptyList()
        val array = infoJson.getAsJsonArray("data") ?: return emptyList()
        val limit = minOf(array.size(), 25)
        val result = ArrayList<HomeVodItemUi>(limit)
        for (i in 0 until limit) {
            val obj = array.get(i).asJsonObject
            val title = obj.get("title")?.asString.orEmpty()
            val rawRate = obj.get("rate")?.asString.orEmpty()
            val note = if (rawRate.isNotEmpty()) "$rawRate 分" else ""
            val cover = obj.get("cover")?.asString.orEmpty()
            val pic = if (cover.isNotBlank()) {
                "$cover@User-Agent=${UA.randomOne()}@Referer=https://www.douban.com/"
            } else {
                ""
            }
            val rawVideo = Movie.Video().apply {
                id = "msearch:$title"
                name = title
                this.note = note
                this.pic = pic
            }
            result.add(
                HomeVodItemUi(
                    vodId = rawVideo.id,
                    sourceKey = "",
                    name = title,
                    pic = pic,
                    note = note,
                    type = "",
                    rawVideo = rawVideo,
                ),
            )
        }
        result
    }.getOrDefault(emptyList())

    private fun loadHistoryRecommendations() {
        ioExecutor.execute {
            val records = runCatching { RoomDataManger.getAllVodRecord(20) }.getOrDefault(emptyList())
            val mapped = records.map { vodInfo ->
                val note = if (!vodInfo.playNote.isNullOrBlank()) {
                    "上次看到${vodInfo.playNote}"
                } else {
                    vodInfo.note.orEmpty()
                }
                val rawVideo = Movie.Video().apply {
                    id = vodInfo.id.orEmpty()
                    sourceKey = vodInfo.sourceKey.orEmpty()
                    name = vodInfo.name.orEmpty()
                    pic = vodInfo.pic.orEmpty()
                    this.note = note
                }
                HomeVodItemUi(
                    vodId = rawVideo.id,
                    sourceKey = rawVideo.sourceKey,
                    name = rawVideo.name,
                    pic = rawVideo.pic,
                    note = note,
                    type = "",
                    rawVideo = rawVideo,
                )
            }
            updateRecommendState(mapped, error = null)
        }
    }

    private fun updateRecommendState(items: List<HomeVodItemUi>, error: String?) {
        mainHandler.post {
            _state.update { state ->
                if (state.categories.none { it.id == HOME_RECOMMEND_ID }) {
                    return@update state
                }
                state.copy(
                    categoryStates = state.categoryStates + (
                        HOME_RECOMMEND_ID to HomeCategoryPageState(
                            items = items,
                            page = 1,
                            pageCount = 1,
                            isLoading = false,
                            isLoadingMore = false,
                            loaded = true,
                            errorMessage = error,
                        )
                    ),
                )
            }
        }
    }

    fun refreshAvailableSources() {
        val sources = runCatching { ApiConfig.get().switchSourceBeanList }
            .getOrDefault(emptyList())
            .map { bean ->
                HomeSourceOptionUi(
                    key = bean.key.orEmpty(),
                    name = bean.name.orEmpty().ifBlank { bean.key.orEmpty() },
                )
            }
        _state.update { it.copy(availableSources = sources) }
    }

    fun switchHomeSource(sourceKey: String) {
        val sites = runCatching { ApiConfig.get().switchSourceBeanList }.getOrDefault(emptyList())
        val matched = sites.firstOrNull { it.key == sourceKey } ?: return
        ApiConfig.get().setSourceBean(matched)
        Hawk.put(HawkConfig.HOME_API, matched.key.orEmpty())
        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HOME_SOURCE_CHANGE))
    }

    fun selectCategory(categoryId: String) {
        if (categoryId.isBlank()) return
        _state.update { it.copy(selectedCategoryId = categoryId) }
        val existing = _state.value.categoryStates[categoryId]
        if (existing == null || (!existing.loaded && !existing.isLoading)) {
            loadCategoryPage(categoryId, page = 1)
        }
    }

    fun refreshCurrentCategory() {
        val currentId = _state.value.selectedCategory?.id.orEmpty()
        if (currentId.isEmpty() || currentId == HOME_RECOMMEND_ID) {
            ensureLoaded(forceRefresh = true)
            return
        }
        loadCategoryPage(currentId, page = 1)
    }

    fun loadMoreCurrentCategory() {
        val currentId = _state.value.selectedCategory?.id.orEmpty()
        if (currentId.isEmpty() || currentId == HOME_RECOMMEND_ID) return
        val pageState = _state.value.categoryStates[currentId] ?: return
        if (!pageState.canLoadMore) return
        loadCategoryPage(currentId, page = pageState.page + 1)
    }

    fun applyFilters(categoryId: String, selectedFilters: Map<String, String>) {
        val category = _state.value.categories.firstOrNull { it.id == categoryId } ?: return
        val cleaned = selectedFilters.filterValues { it.isNotBlank() }
        category.rawSortData.filterSelect = HashMap(cleaned)
        _state.update { state ->
            state.copy(
                categories = state.categories.map {
                    if (it.id == categoryId) it.copy(filterSelect = cleaned) else it
                },
            )
        }
        loadCategoryPage(categoryId, page = 1)
    }

    private fun loadCategoryPage(categoryId: String, page: Int) {
        if (categoryId == HOME_RECOMMEND_ID) {
            ensureLoaded(forceRefresh = true)
            return
        }
        val category = _state.value.categories.firstOrNull { it.id == categoryId } ?: return
        activeListCategoryId = categoryId
        activeListPage = page
        _state.update { state ->
            val currentPageState = state.categoryStates[categoryId] ?: HomeCategoryPageState()
            val updated = if (page <= 1) {
                currentPageState.copy(isLoading = true, isLoadingMore = false, errorMessage = null)
            } else {
                currentPageState.copy(isLoadingMore = true, errorMessage = null)
            }
            state.copy(categoryStates = state.categoryStates + (categoryId to updated))
        }
        ioExecutor.execute {
            runCatching {
                sourceViewModel.getList(category.rawSortData, page)
            }.onFailure { th ->
                mainHandler.post {
                    _state.update { state ->
                        val currentPageState = state.categoryStates[categoryId] ?: HomeCategoryPageState()
                        state.copy(
                            categoryStates = state.categoryStates + (
                                categoryId to currentPageState.copy(
                                    isLoading = false,
                                    isLoadingMore = false,
                                    errorMessage = th.message ?: "加载失败",
                                )
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun handleListLoaded(absXml: AbsXml) {
        val catId = activeListCategoryId ?: return
        val reqPage = activeListPage
        val currentState = _state.value
        val sourceKey = absXml.sourceKey.orEmpty().ifBlank { currentState.sourceKey }
        val rawVideos = absXml.movie?.videoList ?: emptyList()
        val mapped = mapVideos(rawVideos, sourceKey)
        val totalPages = (absXml.movie?.pagecount ?: 1).coerceAtLeast(reqPage)

        _state.update { state ->
            val prev = state.categoryStates[catId] ?: HomeCategoryPageState()
            val merged = if (reqPage <= 1) {
                mapped
            } else {
                val seen = prev.items.mapTo(HashSet()) { "${it.sourceKey}|${it.vodId}" }
                prev.items + mapped.filter { seen.add("${it.sourceKey}|${it.vodId}") }
            }
            val next = prev.copy(
                items = merged,
                page = reqPage,
                pageCount = totalPages,
                isLoading = false,
                isLoadingMore = false,
                loaded = true,
                errorMessage = null,
            )
            state.copy(categoryStates = state.categoryStates + (catId to next))
        }
    }

    private fun mapVideos(videos: List<Movie.Video>, fallbackSourceKey: String): List<HomeVodItemUi> {
        return videos.mapNotNull { video ->
            val itemSourceKey = video.sourceKey.orEmpty().ifBlank { fallbackSourceKey }
            if (video.sourceKey.isNullOrBlank()) {
                video.sourceKey = itemSourceKey
            }
            HomeVodItemUi(
                vodId = video.id.orEmpty(),
                sourceKey = itemSourceKey,
                name = video.name.orEmpty(),
                pic = video.pic.orEmpty(),
                note = video.note.orEmpty(),
                type = video.type.orEmpty(),
                rawVideo = video,
            )
        }
    }

    fun openDetail(
        item: HomeVodItemUi,
        onOpenSearch: ((String) -> Unit)? = null,
        onOpenDetail: ((String, String, String, String) -> Unit)? = null,
    ) {
        if (item.vodId.isBlank() || item.vodId.startsWith("msearch:")) {
            if (item.name.isNotBlank()) {
                if (onOpenSearch != null) {
                    onOpenSearch(item.name)
                } else {
                    context.startActivity(MobileMainActivity.createSearchIntent(context, item.name))
                }
                return
            }
        }
        val hasSource = runCatching { ApiConfig.get().getSource(item.sourceKey) != null }
            .getOrDefault(false)
        if (!hasSource || item.vodId.isBlank()) {
            Toast.makeText(context, "当前源不可用或缺少影片信息", Toast.LENGTH_SHORT).show()
            return
        }
        if (onOpenDetail != null) {
            onOpenDetail(item.vodId, item.sourceKey, item.name, item.pic)
            return
        }
        val intent = Intent(context, DetailActivity::class.java).apply {
            putExtras(
                Bundle().apply {
                    putString("id", item.vodId)
                    putString("sourceKey", item.sourceKey)
                    putString("title", item.name)
                },
            )
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }

    fun dispose() {
        mainHandler.post {
            sourceViewModel.sortResult.removeObserver(sortObserver)
            sourceViewModel.listResult.removeObserver(listObserver)
        }
        if (EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().unregister(this)
        }
        runCatching { ioExecutor.shutdownNow() }
    }
}

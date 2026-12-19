package com.github.tvbox.osc.mobile.domain

/**
 * User-owned TVBox source configuration. This is deliberately independent from Compose and from
 * TVBoxOS's global Hawk/ApiConfig objects so adapters can be tested and replaced later.
 */
data class TvBoxConfig(
    val vodUrl: String = "",
    val liveUrl: String = "",
    /** TVBoxOS's independent EPG_URL override; blank means use the loaded live group's EPG. */
    val epgUrl: String = "",
    /** TVBoxOS HOME_REC: 0=Douban, 1=source recommendation, 2=watch history. */
    val homeRecommendationMode: Int = HOME_RECOMMENDATION_SOURCE,
    /** TVBoxOS HOME_SOURCE: the key of the site used by the homepage and category rail. */
    val homeSourceKey: String = "",
) {
    fun normalized(): TvBoxConfig = copy(
        vodUrl = vodUrl.trim(),
        liveUrl = liveUrl.trim(),
        epgUrl = epgUrl.trim(),
        homeSourceKey = homeSourceKey.trim(),
        homeRecommendationMode = homeRecommendationMode.coerceIn(
            HOME_RECOMMENDATION_DOUBAN,
            HOME_RECOMMENDATION_HISTORY,
        ),
    )

    companion object {
        const val HOME_RECOMMENDATION_DOUBAN = 0
        const val HOME_RECOMMENDATION_SOURCE = 1
        const val HOME_RECOMMENDATION_HISTORY = 2
    }
}

interface TvBoxConfigRepository {
    fun load(): TvBoxConfig

    fun save(config: TvBoxConfig): TvBoxConfig

    /** Replaces the user-visible address history when restoring an app backup. */
    fun replaceHistory(entries: List<TvBoxConfigHistoryEntry>) = Unit

    /** Most-recent-first VOD/live/EPG URL triples that the user can restore from Settings. */
    fun history(): List<TvBoxConfigHistoryEntry> = emptyList()

    /** Replaces the independent EPG address history when restoring an app backup. */
    fun replaceEpgHistory(entries: List<String>) = Unit

    /** Most-recent-first EPG addresses, matching TVBox-Box's EPG_HISTORY list. */
    fun epgHistory(): List<String> = emptyList()

    /** Replaces the independent VOD API address history. */
    fun replaceVodHistory(entries: List<String>) = Unit

    /** Most-recent-first VOD API addresses, matching TVBox-Box's API_HISTORY list. */
    fun vodHistory(): List<String> = emptyList()

    /** Replaces the independent Live address history. */
    fun replaceLiveHistory(entries: List<String>) = Unit

    /** Most-recent-first Live addresses, matching TVBox-Box's LIVE_HISTORY list. */
    fun liveHistory(): List<String> = emptyList()
}

data class TvBoxConfigHistoryEntry(
    val vodUrl: String,
    val liveUrl: String = "",
    val epgUrl: String = "",
)

/** The source definitions loaded from a TVBox-compatible JSON document. */
data class TvBoxConfigDocument(
    val sites: List<TvBoxSource> = emptyList(),
    val parses: List<TvBoxParseRule> = emptyList(),
    val ijkCodecs: List<TvBoxIjkCodec> = emptyList(),
    /** TVBoxOS config-level custom DNS-over-HTTPS providers. */
    val doh: List<TvBoxDoh> = emptyList(),
    /** TVBoxOS config-level per-host HTTP/SOCKS proxy rules. */
    val proxy: List<TvBoxProxyRule> = emptyList(),
    /** TVBoxOS `rules`: host-scoped media URL/filter patterns and fallback WebView scripts. */
    val webRules: List<TvBoxWebRule> = emptyList(),
    val lives: List<TvBoxLiveGroup> = emptyList(),
    /** TVBoxOS `livePlayHeaders`: headers inherited by every configured live group. */
    val livePlayHeaders: Map<String, String> = emptyMap(),
    val spider: String = "",
    /** TVBoxOS config-level jarCache switch; upstream defaults this to true. */
    val jarCacheEnabled: Boolean = true,
    val wallpaper: String = "",
    /** TVBoxOS config-level danmaku search/feed endpoint. */
    val danmaku: String = "",
    val flags: List<String> = emptyList(),
    val hosts: List<String> = emptyList(),
    val ads: List<String> = emptyList(),
    val skippedSiteCount: Int = 0,
) {
    val isUsable: Boolean
        get() = sites.isNotEmpty() || parses.isNotEmpty() || lives.isNotEmpty()

    fun source(key: String? = null): TvBoxSource? =
        if (key.isNullOrBlank()) {
            // TVBoxOS never picks a `hide=1` source as the implicit home source, while an
            // explicit source key must still be allowed for detail/search fallback and tests.
            sites.firstOrNull { !it.hidden } ?: sites.firstOrNull()
        } else {
            sites.firstOrNull { it.key == key }
        }
}

/** A user-provided RFC 8484 resolver from the TVBoxOS `doh` array. */
data class TvBoxDoh(
    val name: String,
    val url: String,
    val ips: List<String> = emptyList(),
)

/** A TVBoxOS `proxy` entry. Hosts are matched by substring or regular expression. */
data class TvBoxProxyRule(
    val name: String = "",
    val hosts: List<String> = emptyList(),
    val urls: List<String> = emptyList(),
)

data class TvBoxSource(
    val key: String,
    val name: String,
    val api: String,
    val type: Int,
    val searchable: Boolean = true,
    val quickSearch: Boolean = true,
    val changeable: Boolean = true,
    /** TVBox `hide=1`: keep the source usable by explicit key, but omit it from source pickers. */
    val hidden: Boolean = false,
    val filterable: Boolean = true,
    val playerUrl: String = "",
    val ext: String = "",
    val jar: String = "",
    val playerType: Int = -1,
    val categories: List<String> = emptyList(),
    val timeoutSeconds: Int = 0,
    val clickSelector: String = "",
    val style: String = "",
)

data class TvBoxParseRule(
    val name: String,
    val url: String,
    val type: Int = 0,
    val ext: String = "",
)

data class TvBoxWebRule(
    val hosts: List<String> = emptyList(),
    val videoPatterns: List<String> = emptyList(),
    val filterPatterns: List<String> = emptyList(),
    val scripts: List<String> = emptyList(),
    val adPatterns: List<String> = emptyList(),
)

data class TvBoxLiveGroup(
    val name: String,
    val url: String = "",
    val api: String = "",
    val type: String = "0",
    val ext: String = "",
    val jar: String = "",
    val epg: String = "",
    val logo: String = "",
    val playerType: Int = -1,
    val timeoutSeconds: Int = 0,
    val headers: Map<String, String> = emptyMap(),
)

sealed interface TvBoxConfigLoadState {
    data object Empty : TvBoxConfigLoadState

    data object Loading : TvBoxConfigLoadState

    data class Loaded(val document: TvBoxConfigDocument) : TvBoxConfigLoadState

    data class Error(val message: String) : TvBoxConfigLoadState
}

/** IJK codec groups from Box configuration; order is significant. */
data class TvBoxIjkCodec(val name: String, val options: List<TvBoxIjkOption>)
data class TvBoxIjkOption(val category: Int, val name: String, val value: String)


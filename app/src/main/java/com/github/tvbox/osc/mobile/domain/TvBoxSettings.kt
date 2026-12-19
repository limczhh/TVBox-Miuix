package com.github.tvbox.osc.mobile.domain

/** Typed user preferences mirrored from TVBoxOS's HawkConfig keys. */
data class TvBoxSettings(
    val nextEntryIndex: Int = 0,
    val aggregateSearchEnabled: Boolean = true,
    /** Used when [searchSourceSelectionConfigured] is true; an empty set then means none. */
    val searchSourceKeys: Set<String> = emptySet(),
    val searchSourceSelectionConfigured: Boolean = false,
    val playerIndex: Int = 1,
    /** TVBox BACKGROUND_PLAY_TYPE: 0=off, 1=background service, 2=picture-in-picture. */
    val backgroundPlayType: Int = BACKGROUND_PLAY_OFF,
    val ijkDecoderIndex: Int = 1,
    val ijkCodecName: String = "",
    val adRemovalEnabled: Boolean = true,
    val danmuEnabled: Boolean = true,
    val danmuApi: String = "",
    val scaleIndex: Int = 0,
    val previewEnabled: Boolean = true,
    val renderIndex: Int = 0,
    val autoSwitchLineEnabled: Boolean = true,
    /** Box LIVE_CONNECT_TIMEOUT: 0=off, 1..6=5..30 seconds. */
    val liveTimeoutIndex: Int = 2,
    val liveCrossGroup: Boolean = false,
    val liveChannelReverse: Boolean = false,
    val dnsIndex: Int = 0,
    /** 0=system WebView, 1=XWalk compatibility choice (falls back until runtime is bundled). */
    val webViewIndex: Int = 0,
    val historyMergeEnabled: Boolean = true,
    val historyRecordIndex: Int = 0,
    val ijkCacheEnabled: Boolean = false,
) {
    fun normalized(): TvBoxSettings = copy(
        nextEntryIndex = nextEntryIndex.coerceIn(0, 1),
        playerIndex = playerIndex.coerceIn(0, 5),
        backgroundPlayType = backgroundPlayType.coerceIn(
            BACKGROUND_PLAY_OFF,
            BACKGROUND_PLAY_PICTURE_IN_PICTURE,
        ),
        ijkDecoderIndex = ijkDecoderIndex.coerceIn(0, 1),
        ijkCodecName = ijkCodecName.trim(),
        scaleIndex = scaleIndex.coerceIn(0, 5),
        renderIndex = renderIndex.coerceIn(0, 1),
        liveTimeoutIndex = liveTimeoutIndex.coerceIn(0, 6),
        // Six built-in choices are followed by any config-provided `doh` entries. Keep a
        // generous persisted range so importing a config does not discard a selected provider;
        // OkHttp clamps against the currently loaded list at runtime.
        dnsIndex = dnsIndex.coerceIn(0, 64),
        webViewIndex = webViewIndex.coerceIn(0, 1),
        historyRecordIndex = historyRecordIndex.coerceIn(0, 2),
        danmuApi = danmuApi.trim(),
        searchSourceKeys = searchSourceKeys.map(String::trim).filter(String::isNotEmpty).toSet(),
    )

    companion object {
        const val BACKGROUND_PLAY_OFF = 0
        const val BACKGROUND_PLAY_SERVICE = 1
        const val BACKGROUND_PLAY_PICTURE_IN_PICTURE = 2
    }
}

interface TvBoxSettingsRepository {
    fun load(): TvBoxSettings

    fun save(settings: TvBoxSettings): TvBoxSettings
}


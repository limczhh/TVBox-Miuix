package com.github.tvbox.osc.mobile.data

import com.github.tvbox.osc.mobile.domain.TvBoxConfig
import com.github.tvbox.osc.mobile.domain.TvBoxConfigRepository
import com.github.tvbox.osc.mobile.domain.TvBoxSettings
import com.github.tvbox.osc.mobile.domain.TvBoxSettingsRepository
import com.github.tvbox.osc.util.HawkConfig
import com.orhanobut.hawk.Hawk

/**
 * Bridges SettingsPage / MobileRoot to TVBoxOS's existing Hawk storage without coupling
 * Compose UI components to HawkConfig directly.
 */
class HawkTvBoxSettingsRepository : TvBoxSettingsRepository {
    override fun load(): TvBoxSettings {
        val playType = Hawk.get(HawkConfig.PLAY_TYPE, 2)
        val playerIndex = when (playType) {
            1 -> 0
            2 -> 1
            10 -> 3
            else -> 1
        }
        return TvBoxSettings(
            nextEntryIndex = if (Hawk.get(HawkConfig.DEFAULT_LOAD_LIVE, false)) 1 else 0,
            playerIndex = playerIndex,
            ijkDecoderIndex = Hawk.get(HawkConfig.IJK_CODEC, "软解码").let { codec ->
                if (codec == "硬解码") 1 else 0
            },
            ijkCodecName = Hawk.get(HawkConfig.IJK_CODEC, ""),
            adRemovalEnabled = Hawk.get(HawkConfig.M3U8_PURIFY, true),
            danmuEnabled = Hawk.get(HawkConfig.DANMU_OPEN, true),
            danmuApi = Hawk.get(HawkConfig.DANMU_API, ""),
            scaleIndex = Hawk.get(HawkConfig.PLAY_SCALE, 0),
            previewEnabled = Hawk.get(HawkConfig.SHOW_PREVIEW, true),
            renderIndex = Hawk.get(HawkConfig.PLAY_RENDER, 0),
            autoSwitchLineEnabled = Hawk.get(HawkConfig.AUTO_SWITCH_LINE, true),
            liveTimeoutIndex = Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 2),
            liveCrossGroup = Hawk.get(HawkConfig.LIVE_CROSS_GROUP, false),
            liveChannelReverse = Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false),
            webViewIndex = if (Hawk.get(HawkConfig.PARSE_WEBVIEW, true)) 0 else 1,
            historyMergeEnabled = Hawk.get(HawkConfig.HISTORY_MERGE, true),
            historyRecordIndex = when (Hawk.get(HawkConfig.HISTORY_NUM, 0)) {
                1 -> 1
                2 -> 2
                else -> 0
            },
            ijkCacheEnabled = Hawk.get(HawkConfig.IJK_CACHE_PLAY, false),
        ).normalized()
    }

    override fun save(settings: TvBoxSettings): TvBoxSettings {
        val normalized = settings.normalized()
        Hawk.put(HawkConfig.DEFAULT_LOAD_LIVE, normalized.nextEntryIndex == 1)
        val playType = when (normalized.playerIndex) {
            0 -> 1
            1 -> 2
            3 -> 10
            else -> 2
        }
        Hawk.put(HawkConfig.PLAY_TYPE, playType)
        if (normalized.ijkCodecName.isNotEmpty()) {
            Hawk.put(HawkConfig.IJK_CODEC, normalized.ijkCodecName)
        }
        Hawk.put(HawkConfig.M3U8_PURIFY, normalized.adRemovalEnabled)
        Hawk.put(HawkConfig.DANMU_OPEN, normalized.danmuEnabled)
        Hawk.put(HawkConfig.DANMU_API, normalized.danmuApi)
        Hawk.put(HawkConfig.PLAY_SCALE, normalized.scaleIndex)
        Hawk.put(HawkConfig.SHOW_PREVIEW, normalized.previewEnabled)
        Hawk.put(HawkConfig.PLAY_RENDER, normalized.renderIndex)
        Hawk.put(HawkConfig.AUTO_SWITCH_LINE, normalized.autoSwitchLineEnabled)
        Hawk.put(HawkConfig.LIVE_CONNECT_TIMEOUT, normalized.liveTimeoutIndex)
        Hawk.put(HawkConfig.LIVE_CROSS_GROUP, normalized.liveCrossGroup)
        Hawk.put(HawkConfig.LIVE_CHANNEL_REVERSE, normalized.liveChannelReverse)
        Hawk.put(HawkConfig.PARSE_WEBVIEW, normalized.webViewIndex == 0)
        Hawk.put(HawkConfig.HISTORY_MERGE, normalized.historyMergeEnabled)
        Hawk.put(HawkConfig.HISTORY_NUM, normalized.historyRecordIndex)
        Hawk.put(HawkConfig.IJK_CACHE_PLAY, normalized.ijkCacheEnabled)
        return normalized
    }
}

class HawkTvBoxConfigRepository : TvBoxConfigRepository {
    override fun load(): TvBoxConfig = TvBoxConfig(
        vodUrl = Hawk.get(HawkConfig.API_URL, ""),
        liveUrl = Hawk.get(HawkConfig.LIVE_API_URL, ""),
        epgUrl = Hawk.get(HawkConfig.EPG_URL, ""),
        homeRecommendationMode = Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC),
        homeSourceKey = Hawk.get(HawkConfig.HOME_API, ""),
    ).normalized()

    override fun save(config: TvBoxConfig): TvBoxConfig {
        val normalized = config.normalized()
        Hawk.put(HawkConfig.API_URL, normalized.vodUrl)
        Hawk.put(HawkConfig.LIVE_API_URL, normalized.liveUrl)
        Hawk.put(HawkConfig.EPG_URL, normalized.epgUrl)
        Hawk.put(HawkConfig.HOME_REC, normalized.homeRecommendationMode)
        Hawk.put(HawkConfig.HOME_API, normalized.homeSourceKey)
        return normalized
    }

    override fun vodHistory(): List<String> =
        Hawk.get<List<String>>(HawkConfig.API_HISTORY, emptyList()).orEmpty()

    override fun replaceVodHistory(entries: List<String>) {
        Hawk.put(HawkConfig.API_HISTORY, entries)
    }

    override fun liveHistory(): List<String> =
        Hawk.get<List<String>>(HawkConfig.LIVE_API_HISTORY, emptyList()).orEmpty()

    override fun replaceLiveHistory(entries: List<String>) {
        Hawk.put(HawkConfig.LIVE_API_HISTORY, entries)
    }

    override fun epgHistory(): List<String> =
        Hawk.get<List<String>>(HawkConfig.EPG_HISTORY, emptyList()).orEmpty()

    override fun replaceEpgHistory(entries: List<String>) {
        Hawk.put(HawkConfig.EPG_HISTORY, entries)
    }
}

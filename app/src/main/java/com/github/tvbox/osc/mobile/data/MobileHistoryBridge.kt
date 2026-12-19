package com.github.tvbox.osc.mobile.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.bean.VodInfo
import com.github.tvbox.osc.cache.RoomDataManger
import com.github.tvbox.osc.mobile.MobileMainActivity
import com.github.tvbox.osc.ui.activity.DetailActivity
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.HistoryHelper
import com.orhanobut.hawk.Hawk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HistoryItemUi(
    val key: String,
    val vodId: String,
    val sourceKey: String,
    val sourceName: String,
    val name: String,
    val pic: String,
    val playNote: String,
    val fallbackNote: String,
    val rawVodInfo: VodInfo,
)

class MobileHistoryBridge(private val context: Context) {

    suspend fun loadHistory(): List<HistoryItemUi> = withContext(Dispatchers.IO) {
        val limit = HistoryHelper.getHisNum(Hawk.get(HawkConfig.HISTORY_NUM, 0))
        val records: List<VodInfo> = runCatching { RoomDataManger.getAllVodRecord(limit) }
            .getOrDefault(emptyList())
        records.mapIndexed { index, vodInfo ->
            val sourceKey = vodInfo.sourceKey.orEmpty()
            val vodId = vodInfo.id.orEmpty()
            val sourceName = runCatching {
                ApiConfig.get().getSource(sourceKey)?.name
            }.getOrNull().orEmpty().ifBlank { sourceKey }
            HistoryItemUi(
                key = "$sourceKey\u0000$vodId\u0000$index",
                vodId = vodId,
                sourceKey = sourceKey,
                sourceName = sourceName,
                name = vodInfo.name.orEmpty(),
                pic = vodInfo.pic.orEmpty(),
                playNote = vodInfo.playNote.orEmpty(),
                fallbackNote = vodInfo.note.orEmpty(),
                rawVodInfo = vodInfo,
            )
        }
    }

    suspend fun deleteHistoryItems(items: List<HistoryItemUi>) = withContext(Dispatchers.IO) {
        items.forEach { item ->
            runCatching { RoomDataManger.deleteVodRecord(item.sourceKey, item.rawVodInfo) }
        }
    }

    fun openHistoryItem(
        item: HistoryItemUi,
        onOpenSearch: ((String) -> Unit)? = null,
        onOpenDetail: ((String, String, String, String) -> Unit)? = null,
    ) {
        val loadedSources = runCatching { ApiConfig.get().sourceBeanList }.getOrDefault(emptyList())
        val apiUrl = Hawk.get(HawkConfig.API_URL, "")
        if (loadedSources.isEmpty() && apiUrl.isNotBlank()) {
            val mainHandler = Handler(Looper.getMainLooper())
            ApiConfig.get().loadConfig(true, object : ApiConfig.LoadConfigCallback {
                override fun success() {
                    val spider = runCatching { ApiConfig.get().spider }.getOrDefault("")
                    if (!spider.isNullOrBlank()) {
                        ApiConfig.get().loadJar(true, spider, object : ApiConfig.LoadConfigCallback {
                            override fun success() {
                                mainHandler.post { launchHistoryTarget(item, onOpenSearch, onOpenDetail) }
                            }

                            override fun notice(msg: String) = Unit
                            override fun error(msg: String) {
                                mainHandler.post { launchHistoryTarget(item, onOpenSearch, onOpenDetail) }
                            }
                        })
                    } else {
                        mainHandler.post { launchHistoryTarget(item, onOpenSearch, onOpenDetail) }
                    }
                }

                override fun notice(msg: String) = Unit
                override fun error(msg: String) {
                    mainHandler.post { launchHistoryTarget(item, onOpenSearch, onOpenDetail) }
                }
            }, context as? Activity)
            return
        }
        launchHistoryTarget(item, onOpenSearch, onOpenDetail)
    }

    private fun launchHistoryTarget(
        item: HistoryItemUi,
        onOpenSearch: ((String) -> Unit)? = null,
        onOpenDetail: ((String, String, String, String) -> Unit)? = null,
    ) {
        val hasSource = runCatching { ApiConfig.get().getSource(item.sourceKey) != null }
            .getOrDefault(false)
        if (hasSource && item.vodId.isNotBlank()) {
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
                        putString("picture", item.pic)
                    },
                )
            }
            context.startActivity(intent)
        } else {
            if (!hasSource) {
                Toast.makeText(context, "原站源不在当前配置中，已转为搜索", Toast.LENGTH_SHORT).show()
            }
            if (onOpenSearch != null) {
                onOpenSearch(item.name)
            } else {
                context.startActivity(MobileMainActivity.createSearchIntent(context, item.name))
            }
        }
    }
}

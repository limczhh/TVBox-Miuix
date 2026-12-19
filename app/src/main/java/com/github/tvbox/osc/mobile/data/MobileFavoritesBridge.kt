package com.github.tvbox.osc.mobile.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.cache.RoomDataManger
import com.github.tvbox.osc.cache.VodCollect
import com.github.tvbox.osc.mobile.MobileMainActivity
import com.github.tvbox.osc.ui.activity.DetailActivity
import com.github.tvbox.osc.util.HawkConfig
import com.orhanobut.hawk.Hawk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FavoriteItemUi(
    val id: Int,
    val vodId: String,
    val sourceKey: String,
    val sourceName: String,
    val name: String,
    val pic: String,
    val updateTime: Long,
)

class MobileFavoritesBridge(private val context: Context) {

    suspend fun loadFavorites(): List<FavoriteItemUi> = withContext(Dispatchers.IO) {
        val records: List<VodCollect> = runCatching { RoomDataManger.getAllVodCollect() }
            .getOrDefault(emptyList())
        records.map { record ->
            val sourceName = runCatching {
                ApiConfig.get().getSource(record.sourceKey)?.name
            }.getOrNull().orEmpty().ifBlank { record.sourceKey }
            FavoriteItemUi(
                id = record.id,
                vodId = record.vodId.orEmpty(),
                sourceKey = record.sourceKey.orEmpty(),
                sourceName = sourceName,
                name = record.name.orEmpty(),
                pic = record.pic.orEmpty(),
                updateTime = record.updateTime,
            )
        }
    }

    suspend fun deleteFavorites(ids: Set<Int>) = withContext(Dispatchers.IO) {
        ids.forEach { id ->
            runCatching { RoomDataManger.deleteVodCollect(id) }
        }
    }

    fun openFavorite(
        item: FavoriteItemUi,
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
                                mainHandler.post { launchFavoriteTarget(item, onOpenSearch, onOpenDetail) }
                            }

                            override fun notice(msg: String) = Unit
                            override fun error(msg: String) {
                                mainHandler.post { launchFavoriteTarget(item, onOpenSearch, onOpenDetail) }
                            }
                        })
                    } else {
                        mainHandler.post { launchFavoriteTarget(item, onOpenSearch, onOpenDetail) }
                    }
                }

                override fun notice(msg: String) = Unit
                override fun error(msg: String) {
                    mainHandler.post { launchFavoriteTarget(item, onOpenSearch, onOpenDetail) }
                }
            }, context as? Activity)
            return
        }
        launchFavoriteTarget(item, onOpenSearch, onOpenDetail)
    }

    private fun launchFavoriteTarget(
        item: FavoriteItemUi,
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
                        putBoolean("collect", true)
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

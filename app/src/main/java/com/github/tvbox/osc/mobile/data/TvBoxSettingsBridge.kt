package com.github.tvbox.osc.mobile.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.api.DanmakuApi
import com.github.tvbox.osc.base.App
import com.github.tvbox.osc.bean.IJKCode
import com.github.tvbox.osc.bean.SourceBean
import com.github.tvbox.osc.data.AppDataManager
import com.github.tvbox.osc.event.RefreshEvent
import com.github.tvbox.osc.server.ControlManager
import com.github.tvbox.osc.util.DanmuHelper
import com.github.tvbox.osc.util.FileUtils
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.HistoryHelper
import com.github.tvbox.osc.util.OkGoHelper
import com.github.tvbox.osc.util.PlayerHelper
import com.github.tvbox.osc.viewmodel.SourceViewModel
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import com.lzy.okgo.OkGo
import com.lzy.okgo.callback.FileCallback
import com.lzy.okgo.model.Response
import com.orhanobut.hawk.Hawk
import org.greenrobot.eventbus.EventBus
import org.json.JSONObject
import tv.danmaku.ijk.media.player.IjkMediaPlayer
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TvBoxSettingsUiState(
    val debugOpen: Boolean = false,
    val apiUrl: String = "",
    val liveUrl: String = "",
    val apiHistory: List<String> = emptyList(),
    val liveApiHistory: List<String> = emptyList(),
    val showApiLine: Boolean = false,
    val apiLines: List<ApiLineOption> = emptyList(),
    val selectedApiLineUrl: String = "",
    val selectedApiLineName: String = "",
    val homeSourceName: String = "",
    val homeSourceKey: String = "",
    val homeSources: List<SourceOption> = emptyList(),
    val defaultLoadLive: Boolean = false,
    val homeRecIndex: Int = 1,
    val playerOptions: List<PlayerOption> = emptyList(),
    val selectedPlayerIndex: Int = 0,
    val ijkCodecOptions: List<String> = listOf("软解码", "硬解码"),
    val selectedIjkCodecIndex: Int = 0,
    val m3u8Purify: Boolean = false,
    val danmuOpen: Boolean = false,
    val danmuApiCustom: String = "",
    val danmuApiHint: String = "",
    val danmuApiSummary: String = "默认",
    val scaleOptions: List<String> = emptyList(),
    val selectedScaleIndex: Int = 0,
    val showPreview: Boolean = true,
    val renderOptions: List<String> = emptyList(),
    val selectedRenderIndex: Int = 0,
    val autoSwitchLine: Boolean = true,
    val dnsOptions: List<String> = emptyList(),
    val selectedDnsIndex: Int = 0,
    val parseWebViewSystem: Boolean = true,
    val historyMerge: Boolean = false,
    val historyNumOptions: List<String> = emptyList(),
    val selectedHistoryNumIndex: Int = 0,
    val ijkCachePlay: Boolean = false,
    val controlAddress: String = "",
)

data class ApiLineOption(val raw: String, val name: String, val url: String)
data class SourceOption(val key: String, val name: String)
data class PlayerOption(val type: Int, val name: String)

/**
 * Decoupled bridge between Miuix SettingsPage/Dialogs and TVBoxOS legacy singletons.
 */
class TvBoxSettingsBridge(private val context: Context) {

    fun loadState(): TvBoxSettingsUiState {
        val currentApi = Hawk.get(HawkConfig.API_URL, "")
        val currentLive = Hawk.get(HawkConfig.LIVE_API_URL, currentApi)
        val rawHistory = Hawk.get(HawkConfig.API_HISTORY, ArrayList<String>())
        val rawLiveHistory = Hawk.get(HawkConfig.LIVE_API_HISTORY, ArrayList<String>())
        val rawLines = Hawk.get(HawkConfig.API_LINE_LIST, ArrayList<String>())
        val showLine = HistoryHelper.isApiLineUrl(currentApi) && rawLines.isNotEmpty()
        val lineOptions = rawLines.map { line ->
            ApiLineOption(
                raw = line,
                name = HistoryHelper.getApiLineName(line),
                url = HistoryHelper.getApiLineUrl(line),
            )
        }
        val selectedLineName = lineOptions.firstOrNull { it.url == currentApi }?.name.orEmpty()

        val switchSources: List<SourceBean> = runCatching {
            ApiConfig.get().switchSourceBeanList
        }.getOrDefault(emptyList())
        val homeSourceBean = runCatching { ApiConfig.get().homeSourceBean }.getOrNull()

        val playerTypes = PlayerHelper.getExistPlayerTypes()
        val currentPlayType = Hawk.get(HawkConfig.PLAY_TYPE, 2)
        val playerOptions = playerTypes.map { type ->
            PlayerOption(type = type, name = PlayerHelper.getPlayerName(type))
        }
        val selectedPlayerIndex = playerTypes.indexOf(currentPlayType).let { idx ->
            if (idx >= 0) idx else 0
        }

        val ijkCodes: List<IJKCode> = runCatching { ApiConfig.get().ijkCodes }.getOrNull().orEmpty()
        val ijkNames = if (ijkCodes.isNotEmpty()) ijkCodes.map { it.name } else listOf("软解码", "硬解码")
        val selectedCodecName = Hawk.get(HawkConfig.IJK_CODEC, "硬解码")
        val selectedIjkIndex = ijkNames.indexOf(selectedCodecName).let { idx ->
            if (idx >= 0) idx else 0
        }

        val scaleOptions = (0..5).map { PlayerHelper.getScaleName(it) }
        val renderOptions = (0..1).map { PlayerHelper.getRenderName(it) }
        val dnsOptions = OkGoHelper.dnsHttpsList.toList()
        val selectedDnsIndex = Hawk.get(HawkConfig.DOH_URL, 0)
            .coerceIn(0, (dnsOptions.size - 1).coerceAtLeast(0))
        val historyNumOptions = (0..2).map { HistoryHelper.getHistoryNumName(it) }
        val controlAddress = runCatching { ControlManager.get().getAddress(false) }.getOrDefault("")

        return TvBoxSettingsUiState(
            debugOpen = Hawk.get(HawkConfig.DEBUG_OPEN, false),
            apiUrl = currentApi,
            liveUrl = currentLive,
            apiHistory = rawHistory.toList(),
            liveApiHistory = rawLiveHistory.toList(),
            showApiLine = showLine,
            apiLines = lineOptions,
            selectedApiLineUrl = currentApi,
            selectedApiLineName = selectedLineName,
            homeSourceName = homeSourceBean?.name.orEmpty(),
            homeSourceKey = homeSourceBean?.key.orEmpty(),
            homeSources = switchSources.map { SourceOption(key = it.key, name = it.name) },
            defaultLoadLive = Hawk.get(HawkConfig.DEFAULT_LOAD_LIVE, false),
            homeRecIndex = Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC).coerceIn(0, 2),
            playerOptions = playerOptions,
            selectedPlayerIndex = selectedPlayerIndex,
            ijkCodecOptions = ijkNames,
            selectedIjkCodecIndex = selectedIjkIndex,
            m3u8Purify = Hawk.get(HawkConfig.M3U8_PURIFY, false),
            danmuOpen = DanmuHelper.isOpen(),
            danmuApiCustom = Hawk.get(HawkConfig.DANMU_API, ""),
            danmuApiHint = DanmakuApi.getDisplayApiUrl(),
            danmuApiSummary = resolveDanmuSummary(),
            scaleOptions = scaleOptions,
            selectedScaleIndex = Hawk.get(HawkConfig.PLAY_SCALE, 0).coerceIn(0, 5),
            showPreview = Hawk.get(HawkConfig.SHOW_PREVIEW, true),
            renderOptions = renderOptions,
            selectedRenderIndex = Hawk.get(HawkConfig.PLAY_RENDER, 0).coerceIn(0, 1),
            autoSwitchLine = Hawk.get(HawkConfig.AUTO_SWITCH_LINE, true),
            dnsOptions = dnsOptions,
            selectedDnsIndex = selectedDnsIndex,
            parseWebViewSystem = Hawk.get(HawkConfig.PARSE_WEBVIEW, true),
            historyMerge = Hawk.get(HawkConfig.HISTORY_MERGE, false),
            historyNumOptions = historyNumOptions,
            selectedHistoryNumIndex = Hawk.get(HawkConfig.HISTORY_NUM, 0).coerceIn(0, 2),
            ijkCachePlay = Hawk.get(HawkConfig.IJK_CACHE_PLAY, false),
            controlAddress = controlAddress,
        )
    }

    private fun resolveDanmuSummary(): String {
        if (DanmakuApi.isUseDefault()) return "默认"
        val custom = Hawk.get(HawkConfig.DANMU_API, "")
        if (custom.isNotEmpty()) return "自定义"
        val configDanmaku = runCatching { ApiConfig.get().danmaku }.getOrDefault("")
        return if (configDanmaku.isNullOrEmpty()) "默认" else "接口"
    }

    fun toggleDebugOpen(): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.DEBUG_OPEN, !Hawk.get(HawkConfig.DEBUG_OPEN, false))
        return loadState()
    }

    fun saveApiConfig(vodUrl: String, liveUrl: String, onLoaded: (TvBoxSettingsUiState) -> Unit = {}): TvBoxSettingsUiState {
        val newApi = vodUrl.trim()
        var newLive = liveUrl.trim()
        val oldApi = Hawk.get(HawkConfig.API_URL, "")
        if (newApi.isNotEmpty()) {
            HistoryHelper.setApiHistory(newApi)
            if (newApi != oldApi) {
                newLive = newApi
            }
        }
        Hawk.put(HawkConfig.API_URL, newApi)
        if (!HistoryHelper.isApiLineHistory(newApi)) {
            HistoryHelper.clearApiLineList()
        }
        if (newLive.isNotEmpty()) {
            HistoryHelper.setLiveApiHistory(newLive)
        }
        Hawk.put(HawkConfig.LIVE_API_URL, newLive)
        if (newApi.isNotEmpty()) {
            runCatching { SourceViewModel.clearRuntimeCache() }
            reloadApiConfig(useCache = false, onFinished = onLoaded)
        }
        return loadState()
    }

    fun reloadApiConfig(useCache: Boolean, onFinished: (TvBoxSettingsUiState) -> Unit) {
        val currentApi = Hawk.get(HawkConfig.API_URL, "")
        if (currentApi.isBlank()) {
            onFinished(loadState())
            return
        }
        val mainHandler = Handler(Looper.getMainLooper())
        val activity = context as? Activity
        val callback = object : ApiConfig.LoadConfigCallback {
            override fun success() {
                mainHandler.post {
                    Toast.makeText(context, "配置加载成功", Toast.LENGTH_SHORT).show()
                    onFinished(loadState())
                }
            }

            override fun notice(msg: String) {
                mainHandler.post {
                    if (msg.isNotBlank()) {
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            override fun error(msg: String) {
                mainHandler.post {
                    if (msg != "-1" && msg.isNotBlank()) {
                        Toast.makeText(context, "配置加载失败: $msg", Toast.LENGTH_SHORT).show()
                    }
                    onFinished(loadState())
                }
            }
        }
        ApiConfig.get().loadConfig(useCache, callback, activity)
    }

    fun selectApiHistory(value: String, onLoaded: (TvBoxSettingsUiState) -> Unit = {}): TvBoxSettingsUiState {
        val oldApi = Hawk.get(HawkConfig.API_URL, "")
        if (!HistoryHelper.isApiLineHistory(value)) {
            HistoryHelper.clearApiLineList()
        }
        Hawk.put(HawkConfig.API_URL, value)
        Hawk.put(HawkConfig.LIVE_API_URL, value)
        HistoryHelper.setLiveApiHistory(value)
        if (oldApi != value) {
            runCatching { SourceViewModel.clearRuntimeCache() }
        }
        reloadApiConfig(useCache = false, onFinished = onLoaded)
        return loadState()
    }

    fun deleteApiHistory(value: String): TvBoxSettingsUiState {
        val list = ArrayList(Hawk.get(HawkConfig.API_HISTORY, ArrayList<String>()))
        list.remove(value)
        Hawk.put(HawkConfig.API_HISTORY, list)
        return loadState()
    }

    fun selectLiveApiHistory(value: String): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.LIVE_API_URL, value)
        return loadState()
    }

    fun deleteLiveApiHistory(value: String): TvBoxSettingsUiState {
        val list = ArrayList(Hawk.get(HawkConfig.LIVE_API_HISTORY, ArrayList<String>()))
        list.remove(value)
        Hawk.put(HawkConfig.LIVE_API_HISTORY, list)
        return loadState()
    }

    fun selectApiLine(url: String, onLoaded: (TvBoxSettingsUiState) -> Unit = {}): TvBoxSettingsUiState {
        if (url.isBlank()) return loadState()
        val oldApi = Hawk.get(HawkConfig.API_URL, "")
        Hawk.put(HawkConfig.API_URL, url)
        Hawk.put(HawkConfig.LIVE_API_URL, url)
        HistoryHelper.setLiveApiHistory(url)
        if (oldApi != url) {
            runCatching { SourceViewModel.clearRuntimeCache() }
        }
        reloadApiConfig(useCache = false, onFinished = onLoaded)
        return loadState()
    }

    fun selectHomeSource(key: String): TvBoxSettingsUiState {
        val sites = runCatching { ApiConfig.get().switchSourceBeanList }.getOrDefault(emptyList())
        val matched = sites.firstOrNull { it.key == key } ?: return loadState()
        ApiConfig.get().setSourceBean(matched)
        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HOME_SOURCE_CHANGE))
        return loadState()
    }

    fun setDefaultLoadLive(live: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.DEFAULT_LOAD_LIVE, live)
        return loadState()
    }

    fun setHomeRec(index: Int): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.HOME_REC, index.coerceIn(0, 2))
        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HOME_SOURCE_CHANGE))
        return loadState()
    }

    fun setPlayerByIndex(index: Int): TvBoxSettingsUiState {
        val types = PlayerHelper.getExistPlayerTypes()
        val type = types.getOrNull(index) ?: return loadState()
        Hawk.put(HawkConfig.PLAY_TYPE, type)
        PlayerHelper.init()
        return loadState()
    }

    fun setIjkCodecByIndex(index: Int): TvBoxSettingsUiState {
        val codes = runCatching { ApiConfig.get().ijkCodes }.getOrNull().orEmpty()
        if (codes.isNotEmpty() && index in codes.indices) {
            codes[index].selected(true)
        } else {
            val fallback = if (index == 1) "硬解码" else "软解码"
            Hawk.put(HawkConfig.IJK_CODEC, fallback)
        }
        return loadState()
    }

    fun setM3u8Purify(enabled: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.M3U8_PURIFY, enabled)
        return loadState()
    }

    fun setDanmuOpen(enabled: Boolean): TvBoxSettingsUiState {
        DanmuHelper.setOpen(enabled)
        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, enabled))
        return loadState()
    }

    fun saveDanmuApi(api: String): TvBoxSettingsUiState {
        DanmakuApi.setCustomApi(api.trim())
        return loadState()
    }

    fun resetDanmuApiDefault(): TvBoxSettingsUiState {
        DanmakuApi.setUseDefault(true)
        return loadState()
    }

    fun setPlayScale(index: Int): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.PLAY_SCALE, index.coerceIn(0, 5))
        return loadState()
    }

    fun setShowPreview(enabled: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.SHOW_PREVIEW, enabled)
        return loadState()
    }

    fun setPlayRender(index: Int): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.PLAY_RENDER, index.coerceIn(0, 1))
        PlayerHelper.init()
        return loadState()
    }

    fun setAutoSwitchLine(enabled: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.AUTO_SWITCH_LINE, enabled)
        return loadState()
    }

    fun setDnsIndex(index: Int): TvBoxSettingsUiState {
        val pos = index.coerceIn(0, (OkGoHelper.dnsHttpsList.size - 1).coerceAtLeast(0))
        Hawk.put(HawkConfig.DOH_URL, pos)
        OkGoHelper.reloadDns()
        runCatching { IjkMediaPlayer.toggleDotPort(pos > 0) }
        return loadState()
    }

    fun setParseWebView(useSystem: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.PARSE_WEBVIEW, useSystem)
        if (!useSystem) {
            Toast.makeText(
                context,
                "注意: XWalkView只适用于部分低Android版本，Android5.0以上推荐使用系统自带",
                Toast.LENGTH_LONG,
            ).show()
        }
        return loadState()
    }

    fun setHistoryMerge(enabled: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.HISTORY_MERGE, enabled)
        return loadState()
    }

    fun setHistoryNum(index: Int): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.HISTORY_NUM, index.coerceIn(0, 2))
        return loadState()
    }

    fun downloadWallpaper(onUpdated: () -> Unit = {}) {
        val wpUrl = runCatching { ApiConfig.get().wallpaper }.getOrDefault("")
        if (wpUrl.isNullOrEmpty()) {
            Toast.makeText(context, "当前配置未提供壁纸地址", Toast.LENGTH_SHORT).show()
            return
        }
        OkGo.get<File>(wpUrl).execute(object : FileCallback(context.filesDir.absolutePath, "wp") {
            override fun onSuccess(response: Response<File>) {
                Toast.makeText(context, "壁纸已更新", Toast.LENGTH_SHORT).show()
                onUpdated()
            }

            override fun onError(response: Response<File>) {
                Toast.makeText(context, "壁纸下载失败", Toast.LENGTH_SHORT).show()
            }
        })
    }

    fun resetWallpaper(onUpdated: () -> Unit = {}) {
        val wp = File(context.filesDir, "wp")
        if (wp.exists()) wp.delete()
        Toast.makeText(context, "壁纸已重置", Toast.LENGTH_SHORT).show()
        onUpdated()
    }

    fun setIjkCachePlay(enabled: Boolean): TvBoxSettingsUiState {
        Hawk.put(HawkConfig.IJK_CACHE_PLAY, enabled)
        return loadState()
    }

    fun clearCache(onFinished: () -> Unit) {
        Thread {
            try {
                ApiConfig.get().clearSpiderCache()
                val cacheDir = File(FileUtils.getCachePath())
                if (cacheDir.exists()) FileUtils.cleanDirectory(cacheDir)
                FileUtils.clearSpiderCacheFiles()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(context, "缓存已清空", Toast.LENGTH_SHORT).show()
                    onFinished()
                }
            }
        }.start()
    }

    fun hasStoragePermission(): Boolean =
        XXPermissions.isGranted(context, Permission.Group.STORAGE)

    fun requestStoragePermission(onGranted: () -> Unit = {}) {
        if (XXPermissions.isGranted(context, Permission.Group.STORAGE)) {
            Toast.makeText(context, "已获得存储权限", Toast.LENGTH_SHORT).show()
            onGranted()
            return
        }
        val activity = context as? Activity ?: return
        XXPermissions.with(activity)
            .permission(Permission.Group.STORAGE)
            .request(object : OnPermissionCallback {
                override fun onGranted(permissions: List<String>, all: Boolean) {
                    if (all) {
                        Toast.makeText(context, "已获得存储权限", Toast.LENGTH_SHORT).show()
                        onGranted()
                    }
                }

                override fun onDenied(permissions: List<String>, never: Boolean) {
                    if (never) {
                        Toast.makeText(context, "获取存储权限失败,请在系统设置中开启", Toast.LENGTH_SHORT).show()
                        XXPermissions.startPermissionActivity(activity, permissions)
                    } else {
                        Toast.makeText(context, "获取存储权限失败", Toast.LENGTH_SHORT).show()
                    }
                }
            })
    }

    fun listBackups(): List<String> {
        val result = ArrayList<String>()
        runCatching {
            val root = Environment.getExternalStorageDirectory().absolutePath
            val dir = File("$root/tvbox_backup/")
            if (!dir.exists()) return emptyList()
            val files = dir.listFiles() ?: return emptyList()
            files.sortWith { o1, o2 ->
                when {
                    o1.isDirectory && o2.isFile -> -1
                    o1.isFile && o2.isDirectory -> 1
                    else -> o2.name.compareTo(o1.name)
                }
            }
            for (f in files) {
                if (result.size > 10) {
                    FileUtils.recursiveDelete(f)
                    continue
                }
                if (f.isDirectory) {
                    result.add(f.name)
                }
            }
        }
        return result
    }

    fun createBackup(): List<String> {
        runCatching {
            val root = Environment.getExternalStorageDirectory().absolutePath
            val baseDir = File("$root/tvbox_backup/")
            if (!baseDir.exists()) baseDir.mkdirs()
            val stamp = SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.getDefault()).format(Date())
            val backupDir = File(baseDir, stamp)
            backupDir.mkdirs()
            val dbFile = File(backupDir, "sqlite")
            if (AppDataManager.backup(dbFile)) {
                val jsonObject = JSONObject()
                val hawkPrefs = App.getInstance().getSharedPreferences("Hawk2", Context.MODE_PRIVATE)
                for (key in hawkPrefs.all.keys) {
                    jsonObject.put(key, hawkPrefs.getString(key, ""))
                }
                val keyPrefs = App.getInstance().getSharedPreferences("crypto.KEY_256", Context.MODE_PRIVATE)
                for (key in keyPrefs.all.keys) {
                    jsonObject.put(key, keyPrefs.getString(key, ""))
                }
                if (!FileUtils.writeSimple(jsonObject.toString().toByteArray(Charsets.UTF_8), File(backupDir, "hawk"))) {
                    backupDir.delete()
                    Toast.makeText(context, "备份Hawk失败!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "备份成功!", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "DB文件不存在!", Toast.LENGTH_SHORT).show()
                backupDir.delete()
            }
        }.onFailure {
            Toast.makeText(context, "备份失败!", Toast.LENGTH_SHORT).show()
        }
        return listBackups()
    }

    fun deleteBackup(dirName: String): List<String> {
        runCatching {
            val root = Environment.getExternalStorageDirectory().absolutePath
            FileUtils.recursiveDelete(File("$root/tvbox_backup/$dirName"))
            Toast.makeText(context, "删除成功!", Toast.LENGTH_SHORT).show()
        }
        return listBackups()
    }

    fun restoreBackup(dirName: String) {
        runCatching {
            val root = Environment.getExternalStorageDirectory().absolutePath
            val backupDir = File("$root/tvbox_backup/$dirName")
            if (!backupDir.exists()) return
            val dbFile = File(backupDir, "sqlite")
            if (!AppDataManager.restore(dbFile)) {
                Toast.makeText(context, "DB文件恢复失败!", Toast.LENGTH_SHORT).show()
                return
            }
            val data = FileUtils.readSimple(File(backupDir, "hawk"))
            if (data == null) {
                Toast.makeText(context, "Hawk恢复失败!", Toast.LENGTH_SHORT).show()
                return
            }
            val jsonObject = JSONObject(String(data, Charsets.UTF_8))
            val hawkEditor = App.getInstance().getSharedPreferences("Hawk2", Context.MODE_PRIVATE).edit()
            val keyEditor = App.getInstance().getSharedPreferences("crypto.KEY_256", Context.MODE_PRIVATE).edit()
            val it = jsonObject.keys()
            while (it.hasNext()) {
                val key = it.next()
                val value = jsonObject.getString(key)
                if (key == "cipher_key") {
                    keyEditor.putString(key, value)
                } else {
                    hawkEditor.putString(key, value)
                }
            }
            hawkEditor.commit()
            keyEditor.commit()
            Toast.makeText(context, "恢复成功,即将自动重启应用!", Toast.LENGTH_SHORT).show()
            Handler(Looper.getMainLooper()).postDelayed({
                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    context.startActivity(intent)
                    System.exit(0)
                }
            }, 2500)
        }.onFailure {
            Toast.makeText(context, "恢复失败!", Toast.LENGTH_SHORT).show()
        }
    }

    fun uriToLocalClanApi(uri: Uri): String? {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val copied = copyUriToLocalConfig(uri) ?: return null
        val root = Environment.getExternalStorageDirectory().absolutePath
        return if (copied.startsWith(root)) {
            "clan://localhost/" + copied.substring(root.length).replaceFirst("^/+".toRegex(), "")
        } else {
            "file://$copied"
        }
    }

    private fun copyUriToLocalConfig(uri: Uri): String? {
        return runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val dir = File(FileUtils.getExternalCachePath(), "config")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, queryDisplayName(uri))
            input.use { src ->
                FileOutputStream(file).use { dst ->
                    src.copyTo(dst)
                }
            }
            file.absolutePath
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String {
        var name = "local_config.json"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        }
        return name
    }
}

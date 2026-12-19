package com.github.tvbox.osc.mobile

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.tvbox.osc.mobile.design.TvBoxTheme
import com.github.tvbox.osc.mobile.ui.MobileRoot
import com.github.tvbox.osc.server.ControlManager
import com.github.tvbox.osc.util.AppManager
import me.jessyan.autosize.internal.CancelAdapt

/**
 * Entry Activity for the mobile Miuix Compose shell.
 *
 * Implements [CancelAdapt] so TVBoxOS's legacy 1280x720 AutoSize density scaling does not distort
 * Compose phone layouts.
 */
class MobileMainActivity : ComponentActivity(), CancelAdapt {

    companion object {
        const val EXTRA_SEARCH_QUERY = "mobile_search_query"

        @JvmStatic
        fun createSearchIntent(context: Context, query: String): Intent =
            Intent(context, MobileMainActivity::class.java).apply {
                putExtra(EXTRA_SEARCH_QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
    }

    private var pendingSearchQuery by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppManager.getInstance().addActivity(this)
        ControlManager.get().startServer()
        handleIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        setContent {
            TvBoxTheme {
                MobileRoot(
                    pendingSearchQuery = pendingSearchQuery,
                    onConsumePendingSearchQuery = { pendingSearchQuery = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val query = intent?.getStringExtra(EXTRA_SEARCH_QUERY)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: intent?.getStringExtra("title")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        if (query != null) {
            pendingSearchQuery = query
        }
    }

    override fun onDestroy() {
        AppManager.getInstance().finishActivity(this)
        ControlManager.get().stopServer()
        super.onDestroy()
    }
}

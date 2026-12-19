package com.github.tvbox.osc.mobile.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/**
 * Coordinates pager gestures, bottom-bar selection, and programmatic page changes.
 *
 * The pager itself remains the source of gesture physics. This scheduler owns the selected
 * destination and cancels an obsolete navigation animation before starting a new one, matching the
 * Miuix example's MainPagerState contract without coupling the shell to a particular screen.
 */
@Stable
class TvBoxPageScheduler(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navigationJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (pagerState.pageCount == 0) return
        val target = targetIndex.coerceIn(0, pagerState.pageCount - 1)
        if (target == selectedPage && pagerState.currentPage == target) return

        navigationJob?.cancel()
        selectedPage = target
        isNavigating = true
        navigationJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(target)
            } finally {
                if (navigationJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != target) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
fun rememberTvBoxPageScheduler(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): TvBoxPageScheduler = remember(pagerState, coroutineScope) {
    TvBoxPageScheduler(pagerState, coroutineScope)
}


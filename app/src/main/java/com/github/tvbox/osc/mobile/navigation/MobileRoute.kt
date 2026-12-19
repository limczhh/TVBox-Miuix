package com.github.tvbox.osc.mobile.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface MobileRoute : NavKey {
    @Serializable
    data object Main : MobileRoute

    @Serializable
    data object Settings : MobileRoute

    @Serializable
    data object Favorites : MobileRoute

    @Serializable
    data object History : MobileRoute

    @Serializable
    data class Search(val initialQuery: String = "") : MobileRoute

    @Serializable
    data class Detail(
        val vodId: String,
        val sourceKey: String,
        val title: String = "",
        val pic: String = "",
    ) : MobileRoute
}

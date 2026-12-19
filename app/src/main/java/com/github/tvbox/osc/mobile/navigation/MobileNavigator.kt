package com.github.tvbox.osc.mobile.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.rememberNavController

class MobileNavigator internal constructor(
    private val controller: NavController,
) {
    val backStack get() = controller.backStack
    val currentRoute: MobileRoute
        get() = backStack.lastOrNull() as? MobileRoute ?: MobileRoute.Main

    fun pop(): Boolean = controller.pop()

    fun push(route: MobileRoute) {
        if (route !in backStack) {
            controller.push(route)
        }
    }
}

@Composable
fun rememberMobileNavigator(): MobileNavigator {
    val controller = rememberNavController<MobileRoute>(MobileRoute.Main)
    return remember(controller) { MobileNavigator(controller) }
}

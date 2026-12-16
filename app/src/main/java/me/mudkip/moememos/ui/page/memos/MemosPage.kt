package me.mudkip.moememos.ui.page.memos

import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.rememberDrawerState
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.launch
import me.mudkip.moememos.ui.component.SideDrawer

@Composable
fun MemosPage() {
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val memosNavController = rememberNavController()
    // flomo 5.7.0 真机抽屉实测宽 1096px @3.5x = 313.1dp = 屏宽 377dp 的 83%。
    // 布局里虽然写 320dp，实际按屏宽 83% 收窄留出右侧遮罩。
    val drawerWidth = (LocalConfiguration.current.screenWidthDp * 0.83f).dp

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch {
            drawerState.close()
        }
    }

    if (windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)) {
        PermanentNavigationDrawer(
            drawerContent = {
                // flomo 的抽屉是固定 320dp（view_main_drawer 的 layout_width），
                // M3 默认 360dp 会比原版宽一圈。
                PermanentDrawerSheet(
                    modifier = Modifier.width(drawerWidth),
                    // color/bg_drawer = #FAFAFA，比页面底 #F5F5F5 略亮一档
                    drawerContainerColor = DrawerBackground,
                ) {
                    SideDrawer(
                        memosNavController = memosNavController,
                    )
                }
            }
        ) {
            MemosNavigation(
                navController = memosNavController
            )
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(drawerWidth),
                    drawerContainerColor = DrawerBackground,
                ) {
                    SideDrawer(
                        memosNavController = memosNavController,
                        drawerState = drawerState
                    )
                }
            }
        ) {
            MemosNavigation(
                drawerState = drawerState,
                navController = memosNavController
            )
        }
    }
}

/** `color/bg_drawer` = #FAFAFA。 */
private val DrawerBackground = androidx.compose.ui.graphics.Color(0xFFFAFAFA)

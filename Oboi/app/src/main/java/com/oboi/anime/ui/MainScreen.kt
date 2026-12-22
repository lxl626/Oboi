package com.oboi.anime.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.data.AppStore
import com.oboi.anime.ui.components.DividerLine
import com.oboi.anime.ui.theme.OboiColors

private data class TabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
)

@Composable
fun MainScreen(
    onSearch: () -> Unit,
    onDetail: (AnimeItem) -> Unit,
    onRules: () -> Unit,
    onSettings: () -> Unit,
    onChangelog: () -> Unit,
) {
    val onboarded by AppStore.onboarded.collectAsState()
    if (!onboarded) {
        WelcomeScreen(onConfirm = { AppStore.setOnboarded() })
        return
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        TabItem("首页", Icons.Filled.Home, Icons.Outlined.Home),
        TabItem("时间表", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
        TabItem("追番", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
        TabItem("我的", Icons.Filled.Person, Icons.Outlined.Person),
    )

    Scaffold(
        containerColor = OboiColors.Bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                DividerLine()
                NavigationBar(
                    containerColor = OboiColors.Bg,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEachIndexed { index, item ->
                        val selected = tab == index
                        NavigationBarItem(
                            selected = selected,
                            onClick = { tab = index },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(22.dp),
                                )
                            },
                            label = { Text(item.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = OboiColors.Orange,
                                selectedTextColor = OboiColors.OrangeDeep,
                                indicatorColor = OboiColors.OrangeSoft,
                                unselectedIconColor = OboiColors.TextHint,
                                unselectedTextColor = OboiColors.TextHint,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(220)) { dir * it / 8 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { -dir * it / 8 } + fadeOut(tween(180)))
                },
                label = "tabContent",
            ) { current ->
                when (current) {
                    0 -> HomeScreen(onSearch = onSearch, onDetail = onDetail)
                    1 -> ScheduleScreen(onDetail = onDetail)
                    2 -> LibraryScreen(onDetail = onDetail)
                    else -> MeScreen(
                        onRules = onRules,
                        onSettings = onSettings,
                        onChangelog = onChangelog,
                    )
                }
            }
        }
    }
}

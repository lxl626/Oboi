package com.oboi.anime

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.oboi.anime.data.AppStore
import com.oboi.anime.ui.ChangelogScreen
import com.oboi.anime.ui.DetailScreen
import com.oboi.anime.ui.MainScreen
import com.oboi.anime.ui.RulesScreen
import com.oboi.anime.ui.SearchScreen
import com.oboi.anime.ui.SettingsScreen
import com.oboi.anime.ui.theme.OboiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppStore.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            OboiTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "main") {
                    composable("main") {
                        MainScreen(
                            onSearch = { navController.navigate("search") },
                            onDetail = { navController.navigate("detail/${it.id}") },
                            onRules = { navController.navigate("rules") },
                            onSettings = { navController.navigate("settings") },
                            onChangelog = { navController.navigate("changelog") },
                        )
                    }
                    composable("search") {
                        SearchScreen(
                            onBack = { navController.popBackStack() },
                            onDetail = { navController.navigate("detail/${it.id}") },
                        )
                    }
                    composable(
                        "detail/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { entry ->
                        val id = entry.arguments?.getInt("id") ?: 0
                        DetailScreen(
                            subjectId = id,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable("rules") {
                        RulesScreen(onBack = { navController.popBackStack() })
                    }
                    composable("settings") {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onChangelog = { navController.navigate("changelog") },
                            onRules = { navController.navigate("rules") },
                        )
                    }
                    composable("changelog") {
                        ChangelogScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}

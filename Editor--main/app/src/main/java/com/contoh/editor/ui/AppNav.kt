package com.contoh.editor.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.contoh.editor.ui.editor.EditorScreen
import com.contoh.editor.ui.export.ExportScreen
import com.contoh.editor.ui.home.HomeScreen

@Composable
fun AppNav(modifier: Modifier = Modifier) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home", modifier = modifier) {
        composable("home") {
            HomeScreen(onOpenProject = { nav.navigate("editor/$it") })
        }
        composable("editor/{projectId}", listOf(navArgument("projectId") { type = NavType.StringType })) {
            val id = it.arguments!!.getString("projectId")!!
            EditorScreen(id, onBack = { nav.popBackStack() }, onExport = { nav.navigate("export/$id") })
        }
        composable("export/{projectId}", listOf(navArgument("projectId") { type = NavType.StringType })) {
            val id = it.arguments!!.getString("projectId")!!
            ExportScreen(id, onBack = { nav.popBackStack() }, onDone = { nav.popBackStack("home", false) })
        }
    }
}

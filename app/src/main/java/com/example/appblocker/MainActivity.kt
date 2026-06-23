package com.example.appblocker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.appblocker.ui.apps.AppPickerScreen
import com.example.appblocker.ui.apps.PickerMode
import com.example.appblocker.ui.home.HomeScreen
import com.example.appblocker.ui.schedule.ScheduleEditScreen
import com.example.appblocker.ui.schedule.ScheduleListScreen
import com.example.appblocker.ui.theme.AppBlockerTheme
import com.example.appblocker.ui.usage.UsageScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppBlockerTheme {
                AppBlockerNavHost()
            }
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val PICK = "pick"
    const val ARG_MODE = "mode"
    const val SCHEDULES = "schedules"
    const val SCHEDULE_EDIT = "schedule_edit"
    const val ARG_ID = "id"
    const val USAGE = "usage"
    fun pick(mode: PickerMode) = "$PICK/${mode.name}"
}

@Composable
private fun AppBlockerNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onEditBlocked = { navController.navigate(Routes.pick(PickerMode.BLOCK)) },
                onEditAllowed = { navController.navigate(Routes.pick(PickerMode.FOCUS)) },
                onOpenSchedules = { navController.navigate(Routes.SCHEDULES) },
                onOpenUsage = { navController.navigate(Routes.USAGE) },
            )
        }
        composable(
            route = "${Routes.PICK}/{${Routes.ARG_MODE}}",
            arguments = listOf(navArgument(Routes.ARG_MODE) { type = NavType.StringType }),
        ) { entry ->
            val mode = runCatching {
                PickerMode.valueOf(entry.arguments?.getString(Routes.ARG_MODE).orEmpty())
            }.getOrDefault(PickerMode.BLOCK)
            AppPickerScreen(mode = mode, onBack = { navController.popBackStack() })
        }
        composable(Routes.SCHEDULES) {
            ScheduleListScreen(
                onBack = { navController.popBackStack() },
                onAdd = { navController.navigate(Routes.SCHEDULE_EDIT) },
                onEdit = { id -> navController.navigate("${Routes.SCHEDULE_EDIT}?${Routes.ARG_ID}=$id") },
            )
        }
        composable(
            route = "${Routes.SCHEDULE_EDIT}?${Routes.ARG_ID}={${Routes.ARG_ID}}",
            arguments = listOf(navArgument(Routes.ARG_ID) {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }),
        ) { entry ->
            ScheduleEditScreen(
                scheduleId = entry.arguments?.getString(Routes.ARG_ID),
                onDone = { navController.popBackStack() },
            )
        }
        composable(Routes.USAGE) {
            UsageScreen(onBack = { navController.popBackStack() })
        }
    }
}

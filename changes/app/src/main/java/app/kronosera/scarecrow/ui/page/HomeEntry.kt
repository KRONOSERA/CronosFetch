// Modifications Copyright (c) 2026 KRONOSERA
// 2026-11-22: Connect the new About page and retire the former sponsorship navigation.

package app.kronosera.scarecrow.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import app.kronosera.scarecrow.ui.common.LocalWindowWidthState
import app.kronosera.scarecrow.ui.common.Route
import app.kronosera.scarecrow.ui.common.animatedComposable
import app.kronosera.scarecrow.ui.common.animatedComposableVariant
import app.kronosera.scarecrow.ui.common.arg
import app.kronosera.scarecrow.ui.common.id
import app.kronosera.scarecrow.ui.common.slideInVerticallyComposable
import app.kronosera.scarecrow.ui.page.command.TaskListPage
import app.kronosera.scarecrow.ui.page.command.TaskLogPage
import app.kronosera.scarecrow.ui.page.download.DownloadPage
import app.kronosera.scarecrow.ui.page.download.DownloadViewModel
import app.kronosera.scarecrow.ui.page.download.FormatPage
import app.kronosera.scarecrow.ui.page.download.PlaylistSelectionPage
import app.kronosera.scarecrow.ui.page.settings.SettingsPage
import app.kronosera.scarecrow.ui.page.settings.about.AboutPage
import app.kronosera.scarecrow.ui.page.settings.appearance.AppearancePreferences
import app.kronosera.scarecrow.ui.page.settings.appearance.DarkThemePreferences
import app.kronosera.scarecrow.ui.page.settings.appearance.LanguagePage
import app.kronosera.scarecrow.ui.page.settings.command.TemplateEditPage
import app.kronosera.scarecrow.ui.page.settings.command.TemplateListPage
import app.kronosera.scarecrow.ui.page.settings.directory.DownloadDirectoryPreferences
import app.kronosera.scarecrow.ui.page.settings.format.DownloadFormatPreferences
import app.kronosera.scarecrow.ui.page.settings.format.SubtitlePreference
import app.kronosera.scarecrow.ui.page.settings.general.GeneralDownloadPreferences
import app.kronosera.scarecrow.ui.page.settings.interaction.InteractionPreferencePage
import app.kronosera.scarecrow.ui.page.settings.network.NetworkPreferences
import app.kronosera.scarecrow.ui.page.videolist.VideoListPage
import app.kronosera.scarecrow.util.PreferenceUtil.getInt

private const val TAG = "HomeEntry"

@Composable
fun HomeEntry(
    downloadViewModel: DownloadViewModel,
    isUrlShared: Boolean
) {
    val navController = rememberNavController()
    val onNavigateBack: () -> Unit = {
        with(navController) {
            if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                popBackStack()
            }
        }
    }

    if (isUrlShared) {
        if (navController.currentDestination?.route != Route.HOME) {
            navController.popBackStack(route = Route.HOME, inclusive = false, saveState = true)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        NavHost(
            modifier = Modifier
                .fillMaxWidth(
                    when (LocalWindowWidthState.current) {
                        WindowWidthSizeClass.Compact -> 1f
                        WindowWidthSizeClass.Expanded -> 0.5f
                        else -> 0.8f
                    }
                )
                .align(Alignment.Center),
            navController = navController,
            startDestination = Route.HOME
        ) {
            animatedComposable(Route.HOME) {
                DownloadPage(
                    navigateToDownloads = { navController.navigate(Route.TRANSFERS) },
                    navigateToSettings = {
                        navController.navigate(Route.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    navigateToPlaylistPage = { navController.navigate(Route.PLAYLIST) },
                    navigateToFormatPage = { navController.navigate(Route.FORMAT_SELECTION) },
                    onNavigateToTaskList = { navController.navigate(Route.TASK_LIST) },
                    downloadViewModel = downloadViewModel
                )
            }
            animatedComposable(Route.TRANSFERS) {
                app.kronosera.scarecrow.ui.page.download.TransfersPage(onNavigateBack) { navController.navigate(Route.DOWNLOADS) }
            }
            animatedComposable(Route.DOWNLOADS) { VideoListPage { onNavigateBack() } }
            animatedComposableVariant(Route.TASK_LIST) {
                TaskListPage(
                    onNavigateBack = onNavigateBack,
                    onNavigateToDetail = { navController.navigate(Route.TASK_LOG id it) }
                )
            }
            slideInVerticallyComposable(
                Route.TASK_LOG arg Route.TASK_HASHCODE,
                arguments = listOf(navArgument(Route.TASK_HASHCODE) { type = NavType.IntType })
            ) {
                TaskLogPage(
                    onNavigateBack = onNavigateBack,
                    taskHashCode = it.arguments?.getInt(Route.TASK_HASHCODE) ?: -1
                )
            }

//            animatedComposable(Route.DOWNLOAD_QUEUE) { DownloadQueuePage { onNavigateBack() } }
            slideInVerticallyComposable(Route.PLAYLIST) { PlaylistSelectionPage { onNavigateBack() } }
            slideInVerticallyComposable(Route.FORMAT_SELECTION) { FormatPage(downloadViewModel) { onNavigateBack() } }
            settingsGraph(
                onNavigateBack = onNavigateBack,
                onNavigateTo = { route ->
                    navController.navigate(route = route) {
                        launchSingleTop = true
                    }
                }
            )

        }

        WelcomeDialog {
            navController.navigate(Route.SETTINGS)
        }


    }
}

fun NavGraphBuilder.settingsGraph(
    onNavigateBack: () -> Unit,
    onNavigateTo: (route: String) -> Unit
) {
    navigation(startDestination = Route.SETTINGS_PAGE, route = Route.SETTINGS) {
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences(onNavigateBack)
        }
        animatedComposable(Route.SETTINGS_PAGE) {
            SettingsPage(
                onNavigateBack = onNavigateBack,
                onNavigateTo = onNavigateTo
            )
        }
        animatedComposable(Route.GENERAL_DOWNLOAD_PREFERENCES) {
            GeneralDownloadPreferences(
                onNavigateBack = { onNavigateBack() },
            ) { onNavigateTo(Route.TEMPLATE) }
        }
        animatedComposable(Route.DOWNLOAD_FORMAT) {
            DownloadFormatPreferences(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.SUBTITLE_PREFERENCES)
            }
        }
        animatedComposable(Route.SUBTITLE_PREFERENCES) { SubtitlePreference { onNavigateBack() } }
        animatedComposable("podcasts") { app.kronosera.scarecrow.podcasts.PodcastPage(onNavigateBack) }
        animatedComposable(Route.ABOUT) { AboutPage(onNavigateBack) }
        animatedComposable(Route.APPEARANCE) {
            AppearancePreferences(
                onNavigateBack = onNavigateBack,
                onNavigateTo = onNavigateTo
            )
        }
        animatedComposable(Route.INTERACTION) { InteractionPreferencePage(onBack = onNavigateBack) }
        animatedComposable(Route.LANGUAGES) { LanguagePage { onNavigateBack() } }
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences { onNavigateBack() }
        }
        animatedComposable(Route.TEMPLATE) {
            TemplateListPage(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.TEMPLATE_EDIT id it)
            }
        }
        animatedComposable(
            Route.TEMPLATE_EDIT arg Route.TEMPLATE_ID,
            arguments = listOf(navArgument(Route.TEMPLATE_ID) { type = NavType.IntType })
        ) {
            TemplateEditPage(onNavigateBack, it.arguments?.getInt(Route.TEMPLATE_ID) ?: -1)
        }
        animatedComposable(Route.DARK_THEME) { DarkThemePreferences { onNavigateBack() } }
        animatedComposable(Route.NETWORK_PREFERENCES) {
            NetworkPreferences(onNavigateBack = onNavigateBack)
        }
    }
}


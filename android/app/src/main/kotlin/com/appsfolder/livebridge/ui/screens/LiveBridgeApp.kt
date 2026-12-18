package com.appsfolder.livebridge.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.data.LiveBridgeUiState
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.ui.oneui.OneUi
import com.appsfolder.livebridge.ui.oneui.OneUiAdaptiveNavRail
import com.appsfolder.livebridge.ui.oneui.OneUiFloatingBottomBar
import com.appsfolder.livebridge.ui.oneui.OneUiNavIconAnimation
import com.appsfolder.livebridge.ui.oneui.OneUiNavItem
import com.appsfolder.livebridge.ui.oneui.OneUiNavTransitions
import com.appsfolder.livebridge.ui.oneui.OneUiToastHost
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object Routes {
    const val MAIN = "main"
    const val RULES_DICTIONARY = "rules/dictionary"
    const val RULES_DICTIONARY_EDITOR = "rules/dictionary/editor"
    const val RULES_PROGRESS = "rules/progress"
    const val RULES_OTP = "rules/otp"
    const val RULES_SMART = "rules/smart"
    const val RULES_NETWORK = "rules/network"
    const val RULES_MISC = "rules/misc"
    const val RULES_PER_APP = "rules/per_app"
    const val RULES_BYPASS = "rules/bypass"
    const val SETTINGS_UPDATE = "settings/update"
    const val SETTINGS_EXPERIMENTAL = "settings/experimental"
    const val SETTINGS_BRAND = "settings/brand"
    const val SETTINGS_PERMISSIONS = "settings/permissions"
    const val SETTINGS_APP_CONFIG = "settings/app_config"
    const val SETTINGS_TEXT_FILTERS = "settings/text_filters"
    const val SETTINGS_SOURCE_CHANNELS = "settings/source_channels"
    const val SETTINGS_BACKUP = "settings/backup"
}

@Composable
fun LiveBridgeApp(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.toasts.collect { event ->
            activeToast = event.message
            delay(2_200L)
            if (activeToast == event.message) {
                activeToast = null
            }
        }
    }

    val openUrl: (String) -> Unit = remember(context, state.strings.linkOpenFailed) {
        { url ->
            val opened = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (!opened) {
                viewModel.showToast(state.strings.linkOpenFailed)
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(OneUi.colors.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.MAIN,
            enterTransition = OneUiNavTransitions.enter,
            exitTransition = OneUiNavTransitions.exit,
            popEnterTransition = OneUiNavTransitions.popEnter,
            popExitTransition = OneUiNavTransitions.popExit,
        ) {
            composable(Routes.MAIN) {
                MainShellScreen(
                    state = state,
                    viewModel = viewModel,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    onNavigate = { route -> navController.navigate(route) },
                    onOpenUrl = openUrl
                )
            }
            composable(Routes.RULES_DICTIONARY) {
                RulesDictionaryScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenWordEditor = { navController.navigate(Routes.RULES_DICTIONARY_EDITOR) }
                )
            }
            composable(Routes.RULES_DICTIONARY_EDITOR) {
                DictionaryWordEditorScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.RULES_PROGRESS) {
                RulesProgressScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.RULES_OTP) {
                RulesOtpCodesScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.RULES_SMART) {
                RulesSmartConversionScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.RULES_NETWORK) {
                RulesNetworkConnectionsScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.RULES_MISC) {
                RulesMiscellaneousScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.RULES_PER_APP) {
                RulesPerAppBehaviorScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.RULES_BYPASS) {
                RulesBypassScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_UPDATE) {
                SettingsUpdateScreen(state, viewModel, onBack = { navController.popBackStack() }, onOpenUrl = openUrl)
            }
            composable(Routes.SETTINGS_EXPERIMENTAL) {
                SettingsExperimentalScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_BRAND) {
                SettingsBrandSpecificScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_PERMISSIONS) {
                SettingsPermissionsScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_APP_CONFIG) {
                SettingsAppConfigScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenTextFilters = { navController.navigate(Routes.SETTINGS_TEXT_FILTERS) },
                    onOpenSourceChannels = { navController.navigate(Routes.SETTINGS_SOURCE_CHANNELS) }
                )
            }
            composable(Routes.SETTINGS_TEXT_FILTERS) {
                SettingsTextFiltersScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_SOURCE_CHANNELS) {
                SettingsSourceChannelsScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS_BACKUP) {
                SettingsBackupRestoreScreen(state, viewModel, onBack = { navController.popBackStack() })
            }
        }

        OneUiToastHost(
            message = activeToast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp)
        )

        if (!state.isLoading && !state.liveNotificationsGuideSeen) {
            LiveNotificationsSetupGuideSheet(
                strings = state.strings,
                onOpenDeveloperOptions = { viewModel.openDeveloperOptionsSettings() },
                onDismiss = { viewModel.markLiveNotificationsGuideSeen() }
            )
        }
    }
}

@Composable
private fun MainShellScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val s = state.strings
    val scope = rememberCoroutineScope()
    val homeListState = rememberLazyListState()
    val rulesListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val hazeState = remember { HazeState() }

    val navItems = listOf(
        OneUiNavItem(
            label = s.navHome,
            icon = painterResource(R.drawable.oui_custom_home),
            animation = OneUiNavIconAnimation.HOME_POP
        ),
        OneUiNavItem(
            label = s.navRules,
            icon = painterResource(R.drawable.oui_ic_note_task_shortcut_keyguard),
            animation = OneUiNavIconAnimation.RULES_WRITE
        ),
        OneUiNavItem(
            label = s.navSettings,
            icon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
            animation = OneUiNavIconAnimation.SETTINGS_ROTATE
        )
    )

    val handleTabTap: (Int) -> Unit = { index ->
        if (index == selectedTab) {
            scope.launch {
                when (index) {
                    0 -> homeListState.animateScrollToItem(0)
                    1 -> rulesListState.animateScrollToItem(0)
                    2 -> settingsListState.animateScrollToItem(0)
                }
            }
        } else {
            onSelectTab(index)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val isExpanded = maxWidth >= 840.dp

        Row(Modifier.fillMaxSize()) {
            if (isWide) {
                OneUiAdaptiveNavRail(
                    items = navItems,
                    selectedIndex = selectedTab,
                    onSelect = handleTabTap,
                    compactRail = !isExpanded
                )
            }
            Box(Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> HomeTabScreen(
                        state = state,
                        viewModel = viewModel,
                        listState = homeListState,
                        hazeState = hazeState,
                        reserveBottomBarSpace = !isWide,
                        onOpenUrl = onOpenUrl,
                        onOpenPermissions = { onNavigate(Routes.SETTINGS_PERMISSIONS) },
                        onOpenUpdater = { onNavigate(Routes.SETTINGS_UPDATE) }
                    )
                    1 -> RulesTabScreen(
                        state = state,
                        listState = rulesListState,
                        hazeState = hazeState,
                        reserveBottomBarSpace = !isWide,
                        onNavigate = onNavigate
                    )
                    else -> SettingsTabScreen(
                        state = state,
                        listState = settingsListState,
                        hazeState = hazeState,
                        reserveBottomBarSpace = !isWide,
                        onNavigate = onNavigate
                    )
                }

                if (!isWide) {
                    OneUiFloatingBottomBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = handleTabTap,
                        hazeState = hazeState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = com.appsfolder.livebridge.ui.oneui.OneUiDimens.BottomNavOffset)
                    )
                }
            }
        }
    }
}

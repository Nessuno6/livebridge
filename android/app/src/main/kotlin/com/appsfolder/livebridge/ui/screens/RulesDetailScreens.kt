package com.appsfolder.livebridge.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.data.AppStrings
import com.appsfolder.livebridge.data.ConversionPackageMode
import com.appsfolder.livebridge.data.InstalledAppInfo
import com.appsfolder.livebridge.data.LiveBridgeConstants
import com.appsfolder.livebridge.data.LiveBridgeUiState
import com.appsfolder.livebridge.data.LiveBridgeViewModel
import com.appsfolder.livebridge.data.PresentationOverrideUi
import com.appsfolder.livebridge.data.parseWordListLines
import com.appsfolder.livebridge.ui.oneui.OneUi
import com.appsfolder.livebridge.ui.oneui.OneUiAction
import com.appsfolder.livebridge.ui.oneui.OneUiAppAvatar
import com.appsfolder.livebridge.ui.oneui.OneUiBottomSheet
import com.appsfolder.livebridge.ui.oneui.OneUiCapsuleButton
import com.appsfolder.livebridge.ui.oneui.OneUiCardGroup
import com.appsfolder.livebridge.ui.oneui.OneUiCheckIndicator
import com.appsfolder.livebridge.ui.oneui.OneUiDetailScaffold
import com.appsfolder.livebridge.ui.oneui.OneUiExpandableSearchPill
import com.appsfolder.livebridge.ui.oneui.OneUiListRow
import com.appsfolder.livebridge.ui.oneui.OneUiLoadingIndicator
import com.appsfolder.livebridge.ui.oneui.OneUiRadioIndicator
import com.appsfolder.livebridge.ui.oneui.OneUiSectionLabel
import com.appsfolder.livebridge.ui.oneui.OneUiSlider
import com.appsfolder.livebridge.ui.oneui.OneUiSwitch
import com.appsfolder.livebridge.ui.oneui.OneUiTextButton
import com.appsfolder.livebridge.ui.oneui.oneUiCardItems
import com.appsfolder.livebridge.ui.oneui.oneUiGlass
import com.appsfolder.livebridge.ui.oneui.rememberAfterPushTransition
import java.util.Locale
import kotlin.math.roundToInt

private fun filterAndSortApps(
    apps: List<InstalledAppInfo>,
    selectedPackages: Set<String>,
    showSystem: Boolean,
    query: String
): List<InstalledAppInfo> {
    val q = query.trim().lowercase()
    return apps.filter { app ->
        val pkgLower = app.packageName.lowercase()
        val isSelected = pkgLower in selectedPackages
        val passesSystem = showSystem || !app.isSystem || isSelected
        val passesQuery = q.isEmpty() ||
            app.label.lowercase().contains(q) ||
            pkgLower.contains(q)
        passesSystem && passesQuery
    }.sortedWith(
        compareByDescending<InstalledAppInfo> { it.packageName.lowercase() in selectedPackages }
            .thenBy { it.label.lowercase() }
    )
}

private fun LazyListScope.conversionModeSection(
    mode: ConversionPackageMode,
    strings: AppStrings,
    enabled: Boolean = true,
    onSelect: (ConversionPackageMode) -> Unit
) {
    item(key = "conversion-mode-label") {
        OneUiSectionLabel(strings.conversionModeTitle)
    }
    item(key = "conversion-mode-card") {
        OneUiCardGroup(Modifier.alpha(if (enabled) 1f else 0.4f)) {
            OneUiListRow(
                title = strings.allAppsTitle,
                summary = strings.allAppsDescription,
                enabled = enabled,
                trailing = { OneUiRadioIndicator(mode == ConversionPackageMode.ALL) },
                onClick = { onSelect(ConversionPackageMode.ALL) }
            )
            OneUiListRow(
                title = strings.onlySelectedTitle,
                summary = strings.onlySelectedDescription,
                enabled = enabled,
                trailing = { OneUiRadioIndicator(mode == ConversionPackageMode.INCLUDE) },
                onClick = { onSelect(ConversionPackageMode.INCLUDE) }
            )
            OneUiListRow(
                title = strings.excludeSelectedTitle,
                summary = strings.excludeSelectedDescription,
                enabled = enabled,
                showDivider = false,
                trailing = { OneUiRadioIndicator(mode == ConversionPackageMode.EXCLUDE) },
                onClick = { onSelect(ConversionPackageMode.EXCLUDE) }
            )
        }
    }
}

private fun LazyListScope.installedAppsToggleSection(
    state: LiveBridgeUiState,
    selectedPackages: Set<String>,
    visibleApps: List<InstalledAppInfo>,
    isReady: Boolean,
    showSystemApps: Boolean,
    enabled: Boolean = true,
    onToggleShowSystem: () -> Unit,
    onTogglePackage: (String, Boolean) -> Unit
) {
    val s = state.strings
    item(key = "apps-section-header") {
        val c = OneUi.colors
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.selectedAppsTitle,
                style = OneUi.type.sectionLabel,
                color = c.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            OneUiTextButton(
                text = if (showSystemApps) s.hideSystem else s.showSystem,
                onClick = onToggleShowSystem
            )
        }
    }

    if (!isReady) {
        item(key = "apps-loading") {
            val c = OneUi.colors
            OneUiCardGroup {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OneUiLoadingIndicator(size = 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(s.loadingApps, style = OneUi.type.body, color = c.onSurfaceVariant)
                }
            }
        }
    } else if (visibleApps.isEmpty()) {
        item(key = "apps-empty") {
            val c = OneUi.colors
            OneUiCardGroup {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.installedApps.isEmpty()) s.appsLoadFailed else s.searchNoResults,
                        style = OneUi.type.body,
                        color = c.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        oneUiCardItems(
            items = visibleApps,
            key = { _, app -> "app-toggle-${app.packageName}" },
            alpha = if (enabled) 1f else 0.4f
        ) { _, app, isLast ->
            val pkgLower = app.packageName.lowercase()
            val checked = pkgLower in selectedPackages
            OneUiListRow(
                title = app.label,
                summary = app.packageName,
                enabled = enabled,
                leadingSlot = {
                    OneUiAppAvatar(app = app, fallbackLabel = app.label, size = 36.dp)
                },
                trailing = {
                    OneUiSwitch(
                        checked = checked,
                        enabled = enabled,
                        onCheckedChange = { onTogglePackage(app.packageName, it) }
                    )
                },
                showDivider = !isLast,
                onClick = { onTogglePackage(app.packageName, !checked) }
            )
        }
    }
}

@Composable
fun RulesDictionaryScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit,
    onOpenWordEditor: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var showLanguagesSheet by remember { mutableStateOf(false) }

    OneUiDetailScaffold(title = s.dictionaryTitle, onBack = onBack) {
        item(key = "dict-languages") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.dictionaryLanguagesTitle,
                    summary = s.dictionaryLanguagesSubtitle,
                    value = state.dictionaryEnabledLanguages.sorted().joinToString(", ").uppercase(),
                    leadingIcon = painterResource(R.drawable.oui_custom_translate),
                    showDivider = false,
                    onClick = { showLanguagesSheet = true }
                )
            }
        }
        item(key = "dict-actions") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.dictionaryUpdateAction,
                    summary = s.dictionaryUpdateDescription,
                    enabled = !state.isUpdatingDictionaries,
                    trailing = {
                        if (state.isUpdatingDictionaries) {
                            OneUiLoadingIndicator(size = 22.dp)
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.oui_custom_download),
                                contentDescription = null,
                                tint = c.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    },
                    onClick = { viewModel.updateRemoteDictionaries() }
                )
                OneUiListRow(
                    title = s.dictionaryEditorTitle,
                    summary = s.dictionaryEditorDescription,
                    showDivider = false,
                    trailing = {
                        Icon(
                            painter = painterResource(R.drawable.oui_tw_ic_ab_edit_mtrl),
                            contentDescription = null,
                            tint = c.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = onOpenWordEditor
                )
            }
        }
    }

    if (showLanguagesSheet) {
        var draft by remember(state.dictionaryEnabledLanguages) {
            mutableStateOf(state.dictionaryEnabledLanguages)
        }
        OneUiBottomSheet(onDismiss = { showLanguagesSheet = false }) {
            Text(s.dictionaryLanguagesTitle, style = OneUi.type.sectionHeader, color = c.onSurface)
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup(containerColor = c.background) {
                LiveBridgeConstants.DICTIONARY_LANGUAGES.forEachIndexed { idx, opt ->
                    val checked = opt.id in draft
                    OneUiListRow(
                        title = opt.label,
                        trailing = { OneUiCheckIndicator(checked) },
                        showDivider = idx != LiveBridgeConstants.DICTIONARY_LANGUAGES.lastIndex,
                        onClick = {
                            val next = if (checked) draft - opt.id else draft + opt.id
                            draft = next
                            viewModel.setDictionaryEnabledLanguages(next)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DictionaryWordEditorScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    val fieldTexts = remember(state.dictionaryWordAdditions) {
        mutableStateMapOf<String, String>().apply {
            LiveBridgeConstants.DICTIONARY_WORD_FIELDS.forEach { key ->
                this[key] = state.dictionaryWordAdditions[key].orEmpty().joinToString("\n")
            }
        }
    }

    OneUiDetailScaffold(
        title = s.dictionaryEditorTitle,
        onBack = onBack,
        avoidKeyboard = true,
        floatingBottomReservedHeight = 84.dp,
        floatingBottom = { hazeState ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                OneUiCapsuleButton(
                    text = s.save,
                    accentFilled = true,
                    modifier = Modifier.oneUiGlass(hazeState, CircleShape),
                    onClick = {
                        val mapped = LiveBridgeConstants.DICTIONARY_WORD_FIELDS.associateWith { key ->
                            parseWordListLines(fieldTexts[key].orEmpty())
                        }
                        viewModel.saveDictionaryWordAdditions(mapped)
                    }
                )
            }
        }
    ) {
        item(key = "word-editor-help") {
            Text(
                text = s.wordEditorHelp,
                style = OneUi.type.body,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        LiveBridgeConstants.DICTIONARY_WORD_FIELDS.forEach { key ->
            item(key = "word-field-$key") {
                MultilineEditorCard(
                    label = s.dictionaryWordField(key),
                    value = fieldTexts[key].orEmpty(),
                    onValueChange = { fieldTexts[key] = it }
                )
            }
        }
        item(key = "word-editor-clear") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.editorClear,
                    showDivider = false,
                    onClick = {
                        LiveBridgeConstants.DICTIONARY_WORD_FIELDS.forEach { key ->
                            fieldTexts[key] = ""
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun MultilineEditorCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    minLines: Int = 3,
    maxLength: Int? = null,
) {
    val c = OneUi.colors
    OneUiSectionLabel(label)
    OneUiCardGroup {
        BasicTextField(
            value = value,
            onValueChange = { next ->
                onValueChange(if (maxLength != null) next.take(maxLength) else next)
            },
            textStyle = OneUi.type.body.copy(color = c.onSurface),
            cursorBrush = SolidColor(c.accent),
            minLines = minLines,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )
    }
}

@Composable
fun RulesProgressScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val afterTransition = rememberAfterPushTransition()
    LaunchedEffect(afterTransition) {
        if (afterTransition) viewModel.ensureInstalledAppsLoaded()
    }
    val appsReady = afterTransition && state.hasLoadedInstalledApps && !state.isAppsLoading
    val visibleApps = remember(appsReady, state.installedApps, state.progressPackages, showSystem, query) {
        if (!appsReady) emptyList() else filterAndSortApps(state.installedApps, state.progressPackages, showSystem, query)
    }

    OneUiDetailScaffold(
        title = s.progressTitle,
        onBack = onBack,
        avoidKeyboard = true,
        floatingBottomReservedHeight = if (!appsReady) 0.dp else 74.dp,
        floatingBottom = if (!appsReady) null else { haze ->
            OneUiExpandableSearchPill(
                query = query,
                onQueryChange = { query = it },
                expanded = searchExpanded,
                onOpen = { searchExpanded = true },
                onClose = {
                    query = ""
                    searchExpanded = false
                },
                placeholder = s.searchAppsPlaceholder,
                hazeState = haze
            )
        }
    ) {
        item(key = "progress-toggles") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.nativeProgressTitle,
                    summary = s.nativeProgressDescription,
                    trailing = {
                        OneUiSwitch(state.nativeProgressEnabled, viewModel::setNativeProgressEnabled)
                    },
                    onClick = { viewModel.setNativeProgressEnabled(!state.nativeProgressEnabled) }
                )
                OneUiListRow(
                    title = s.textProgressTitle,
                    summary = s.textProgressDescription,
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(state.textProgressEnabled, viewModel::setTextProgressEnabled)
                    },
                    onClick = { viewModel.setTextProgressEnabled(!state.textProgressEnabled) }
                )
            }
        }
        conversionModeSection(state.progressMode, s, onSelect = viewModel::setProgressMode)
        installedAppsToggleSection(
            state = state,
            selectedPackages = state.progressPackages,
            visibleApps = visibleApps,
            isReady = appsReady,
            showSystemApps = showSystem,
            onToggleShowSystem = { showSystem = !showSystem },
            onTogglePackage = viewModel::toggleProgressPackage
        )
    }
}

@Composable
fun RulesOtpCodesScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val afterTransition = rememberAfterPushTransition()
    LaunchedEffect(afterTransition) {
        if (afterTransition) viewModel.ensureInstalledAppsLoaded()
    }
    val appsReady = afterTransition && state.hasLoadedInstalledApps && !state.isAppsLoading
    val visibleApps = remember(appsReady, state.installedApps, state.otpPackages, showSystem, query) {
        if (!appsReady) emptyList() else filterAndSortApps(state.installedApps, state.otpPackages, showSystem, query)
    }

    OneUiDetailScaffold(
        title = s.otpCodesTitle,
        onBack = onBack,
        avoidKeyboard = true,
        floatingBottomReservedHeight = if (!state.otpEnabled || !appsReady) 0.dp else 74.dp,
        floatingBottom = if (!state.otpEnabled || !appsReady) null else { haze ->
            OneUiExpandableSearchPill(
                query = query,
                onQueryChange = { query = it },
                expanded = searchExpanded,
                onOpen = { searchExpanded = true },
                onClose = {
                    query = ""
                    searchExpanded = false
                },
                placeholder = s.searchAppsPlaceholder,
                hazeState = haze
            )
        }
    ) {
        item(key = "otp-toggles") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.otpCodesTitle,
                    summary = s.otpCodesDescription,
                    trailing = { OneUiSwitch(state.otpEnabled, viewModel::setOtpEnabled) },
                    onClick = { viewModel.setOtpEnabled(!state.otpEnabled) }
                )
                OneUiListRow(
                    title = s.autoCopyCodeTitle,
                    summary = s.autoCopyCodeDescription,
                    enabled = state.otpEnabled,
                    trailing = {
                        OneUiSwitch(
                            checked = state.otpAutoCopyEnabled,
                            enabled = state.otpEnabled,
                            onCheckedChange = viewModel::setOtpAutoCopyEnabled
                        )
                    },
                    onClick = { viewModel.setOtpAutoCopyEnabled(!state.otpAutoCopyEnabled) }
                )
                OneUiListRow(
                    title = s.removeOriginalMessageTitle + s.experimentalSuffix,
                    summary = s.removeOriginalMessageDescription,
                    enabled = state.otpEnabled,
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = state.otpRemoveOriginalEnabled,
                            enabled = state.otpEnabled,
                            onCheckedChange = viewModel::setOtpRemoveOriginalEnabled
                        )
                    },
                    onClick = { viewModel.setOtpRemoveOriginalEnabled(!state.otpRemoveOriginalEnabled) }
                )
            }
        }
        item(key = "otp-auto-clear") {
            val c = OneUi.colors
            var clearSecFloat by remember(state.otpAutoClearSeconds) {
                mutableFloatStateOf(state.otpAutoClearSeconds.toFloat())
            }
            val snappedSec = ((clearSecFloat / 5f).toInt() * 5).coerceIn(0, 60)
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup(Modifier.alpha(if (state.otpEnabled) 1f else 0.4f)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.otpAutoClearTitle, style = OneUi.type.listPrimary, color = c.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text(s.otpAutoClearDescription, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (snappedSec <= 0) s.otpAutoClearOff else "${snappedSec}s",
                            style = OneUi.type.button,
                            color = c.accent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OneUiSlider(
                        value = clearSecFloat,
                        valueRange = 0f..60f,
                        enabled = state.otpEnabled,
                        onValueChange = { clearSecFloat = it },
                        onValueChangeFinished = { viewModel.setOtpAutoClearSeconds(snappedSec) }
                    )
                }
            }
        }
        conversionModeSection(state.otpMode, s, enabled = state.otpEnabled, onSelect = viewModel::setOtpMode)
        installedAppsToggleSection(
            state = state,
            selectedPackages = state.otpPackages,
            visibleApps = visibleApps,
            isReady = appsReady,
            showSystemApps = showSystem,
            enabled = state.otpEnabled,
            onToggleShowSystem = { showSystem = !showSystem },
            onTogglePackage = viewModel::toggleOtpPackage
        )
    }
}

@Composable
fun RulesSmartConversionScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val afterTransition = rememberAfterPushTransition()
    LaunchedEffect(afterTransition) {
        if (afterTransition) viewModel.ensureInstalledAppsLoaded()
    }
    val appsReady = afterTransition && state.hasLoadedInstalledApps && !state.isAppsLoading
    val visibleApps = remember(appsReady, state.installedApps, state.smartPackages, showSystem, query) {
        if (!appsReady) emptyList() else filterAndSortApps(state.installedApps, state.smartPackages, showSystem, query)
    }

    OneUiDetailScaffold(
        title = s.smartConversionTitle,
        onBack = onBack,
        avoidKeyboard = true,
        floatingBottomReservedHeight = if (!appsReady) 0.dp else 74.dp,
        floatingBottom = if (!appsReady) null else { haze ->
            OneUiExpandableSearchPill(
                query = query,
                onQueryChange = { query = it },
                expanded = searchExpanded,
                onOpen = { searchExpanded = true },
                onClose = {
                    query = ""
                    searchExpanded = false
                },
                placeholder = s.searchAppsPlaceholder,
                hazeState = haze
            )
        }
    ) {
        item(key = "smart-toggles") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.taxiTitle,
                    summary = s.taxiDescription,
                    trailing = { OneUiSwitch(state.smartTaxiEnabled, viewModel::setSmartTaxiEnabled) },
                    onClick = { viewModel.setSmartTaxiEnabled(!state.smartTaxiEnabled) }
                )
                OneUiListRow(
                    title = s.deliveriesTitle,
                    summary = s.deliveriesDescription,
                    trailing = { OneUiSwitch(state.smartDeliveryEnabled, viewModel::setSmartDeliveryEnabled) },
                    onClick = { viewModel.setSmartDeliveryEnabled(!state.smartDeliveryEnabled) }
                )
                OneUiListRow(
                    title = s.removeOriginalMessageTitle + s.experimentalSuffix,
                    summary = s.removeOriginalMessageDescription,
                    showDivider = false,
                    trailing = { OneUiSwitch(state.smartRemoveOriginalEnabled, viewModel::setSmartRemoveOriginalEnabled) },
                    onClick = { viewModel.setSmartRemoveOriginalEnabled(!state.smartRemoveOriginalEnabled) }
                )
            }
        }
        conversionModeSection(state.smartMode, s, onSelect = viewModel::setSmartMode)
        installedAppsToggleSection(
            state = state,
            selectedPackages = state.smartPackages,
            visibleApps = visibleApps,
            isReady = appsReady,
            showSystemApps = showSystem,
            onToggleShowSystem = { showSystem = !showSystem },
            onTogglePackage = viewModel::toggleSmartPackage
        )
    }
}

@Composable
fun RulesNetworkConnectionsScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setAccessoryBatteryLiveEnabled(true)
        }
    }
    val toggleAccessoryBattery: (Boolean) -> Unit = { next ->
        if (next && !com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.hasBluetoothConnectPermission(context)) {
            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.setAccessoryBatteryLiveEnabled(next)
        }
    }
    val stepBytes = 8 * 1024L
    val maxSteps = 128f
    var sliderSteps by remember(state.networkSpeedThresholdBytesPerSec) {
        mutableFloatStateOf((state.networkSpeedThresholdBytesPerSec / stepBytes).toFloat().coerceIn(0f, maxSteps))
    }
    val previewBytes = (sliderSteps.roundToInt() * stepBytes).coerceIn(0L, 1024L * 1024L)
    val formattedThreshold = remember(previewBytes, state.appLanguageTag) {
        when {
            previewBytes <= 0L -> s.networkSpeedThresholdAlways
            previewBytes < 1024L * 1024L -> {
                val kb = previewBytes / 1024.0
                if (kb < 10) String.format(Locale.getDefault(), "%.1f kB/s", kb) else "${kb.roundToInt()} kB/s"
            }
            else -> "1.0 MB/s"
        }
    }

    OneUiDetailScaffold(title = s.networkConnectionsTitle, onBack = onBack) {
        item(key = "net-primary") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.vpnsTitle,
                    summary = s.vpnsDescription,
                    leadingIcon = painterResource(R.drawable.oui_sec_ic_wifi_signal_4),
                    trailing = { OneUiSwitch(state.smartVpnEnabled, viewModel::setSmartVpnEnabled) },
                    onClick = { viewModel.setSmartVpnEnabled(!state.smartVpnEnabled) }
                )
                OneUiListRow(
                    title = s.externalDevicesTitle,
                    summary = s.externalDevicesDescription,
                    leadingIcon = painterResource(R.drawable.oui_list_ic_true_wireless_earbuds),
                    trailing = { OneUiSwitch(state.smartExternalDevicesEnabled, viewModel::setSmartExternalDevicesEnabled) },
                    onClick = { viewModel.setSmartExternalDevicesEnabled(!state.smartExternalDevicesEnabled) }
                )
                OneUiListRow(
                    title = s.ignoreDebuggingDevicesTitle,
                    summary = s.ignoreDebuggingDevicesDescription,
                    leadingIcon = painterResource(R.drawable.oui_custom_code),
                    enabled = state.smartExternalDevicesEnabled,
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = state.ignoreDebuggingDevices,
                            enabled = state.smartExternalDevicesEnabled,
                            onCheckedChange = viewModel::setIgnoreDebuggingDevices
                        )
                    },
                    onClick = { viewModel.setIgnoreDebuggingDevices(!state.ignoreDebuggingDevices) }
                )
            }
        }

        item(key = "net-accessory-battery-card") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.accessoryBatteryLiveTitle,
                    summary = s.accessoryBatteryLiveDescription,
                    leadingIcon = painterResource(R.drawable.oui_systemui_ic_buds4_pair_solid),
                    trailing = {
                        OneUiSwitch(
                            checked = state.accessoryBatteryLiveEnabled,
                            onCheckedChange = toggleAccessoryBattery
                        )
                    },
                    onClick = { toggleAccessoryBattery(!state.accessoryBatteryLiveEnabled) }
                )
                OneUiListRow(
                    title = s.accessoryBatteryBudsTitle,
                    summary = s.accessoryBatteryBudsDescription,
                    leadingIcon = painterResource(R.drawable.oui_list_ic_true_wireless_earbuds),
                    enabled = state.accessoryBatteryLiveEnabled,
                    trailing = {
                        OneUiSwitch(
                            checked = state.accessoryBatteryBudsEnabled,
                            enabled = state.accessoryBatteryLiveEnabled,
                            onCheckedChange = viewModel::setAccessoryBatteryBudsEnabled
                        )
                    },
                    onClick = { viewModel.setAccessoryBatteryBudsEnabled(!state.accessoryBatteryBudsEnabled) }
                )
                OneUiListRow(
                    title = s.accessoryBatteryWatchesTitle,
                    summary = s.accessoryBatteryWatchesDescription,
                    leadingIcon = painterResource(R.drawable.oui_list_ic_wearable),
                    enabled = state.accessoryBatteryLiveEnabled,
                    trailing = {
                        OneUiSwitch(
                            checked = state.accessoryBatteryWatchesEnabled,
                            enabled = state.accessoryBatteryLiveEnabled,
                            onCheckedChange = viewModel::setAccessoryBatteryWatchesEnabled
                        )
                    },
                    onClick = { viewModel.setAccessoryBatteryWatchesEnabled(!state.accessoryBatteryWatchesEnabled) }
                )
                OneUiListRow(
                    title = s.accessoryBatteryOtherTitle,
                    summary = s.accessoryBatteryOtherDescription,
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_bluetooth),
                    enabled = state.accessoryBatteryLiveEnabled,
                    trailing = {
                        OneUiSwitch(
                            checked = state.accessoryBatteryOtherEnabled,
                            enabled = state.accessoryBatteryLiveEnabled,
                            onCheckedChange = viewModel::setAccessoryBatteryOtherEnabled
                        )
                    },
                    onClick = { viewModel.setAccessoryBatteryOtherEnabled(!state.accessoryBatteryOtherEnabled) }
                )
                val shizukuAvailable = com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.isShizukuAvailable()
                val shizukuGranted = com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.hasShizukuPermission()
                val watchShizukuEnabled = state.accessoryBatteryLiveEnabled && state.accessoryBatteryWatchesEnabled
                OneUiListRow(
                    title = "Watch battery via Shizuku",
                    value = when {
                        shizukuGranted -> "Authorized"
                        shizukuAvailable -> "Tap to authorize Shizuku"
                        else -> "Shizuku not running"
                    },
                    summary = "Reads Galaxy Watch battery from Samsung Battery Widget via Shizuku.",
                    leadingIcon = painterResource(R.drawable.oui_list_ic_wearable),
                    enabled = watchShizukuEnabled,
                    showDivider = false,
                    onClick = {
                        com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor.requestShizukuPermission(context)
                    }
                )
            }
        }

        item(key = "net-charging-card") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.chargingLiveTitle,
                    summary = s.chargingLiveDescription,
                    leadingIcon = painterResource(R.drawable.oui_ic_charging_noti),
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = state.chargingLiveEnabled,
                            onCheckedChange = viewModel::setChargingLiveEnabled
                        )
                    },
                    onClick = { viewModel.setChargingLiveEnabled(!state.chargingLiveEnabled) }
                )
            }
        }

        item(key = "net-speed-card") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.networkSpeedTitle,
                    summary = s.networkSpeedDescription,
                    trailing = { OneUiSwitch(state.networkSpeedEnabled, viewModel::setNetworkSpeedEnabled) },
                    onClick = { viewModel.setNetworkSpeedEnabled(!state.networkSpeedEnabled) }
                )
                OneUiListRow(
                    title = s.networkSpeedHideWhenLocked,
                    summary = s.networkSpeedHideWhenLockedHelp,
                    trailing = { OneUiSwitch(state.networkSpeedHideWhenLocked, viewModel::setNetworkSpeedHideWhenLocked) },
                    onClick = { viewModel.setNetworkSpeedHideWhenLocked(!state.networkSpeedHideWhenLocked) }
                )
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.networkSpeedThresholdTitle, style = OneUi.type.listPrimary, color = c.onSurface)
                            Text(s.networkSpeedThresholdDescription, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(formattedThreshold, style = OneUi.type.button, color = c.accent)
                    }
                    Spacer(Modifier.height(6.dp))
                    OneUiSlider(
                        value = sliderSteps,
                        valueRange = 0f..maxSteps,
                        onValueChange = { sliderSteps = it },
                        onValueChangeFinished = { viewModel.setNetworkSpeedThreshold(previewBytes) }
                    )
                }
            }
        }
    }
}

@Composable
fun RulesMiscellaneousScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    OneUiDetailScaffold(title = s.miscellaneousTitle, onBack = onBack) {
        item(key = "misc-media") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.mediaPlaybackTitle,
                    summary = s.mediaPlaybackDescription,
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note),
                    trailing = { OneUiSwitch(state.smartMediaEnabled, viewModel::setSmartMediaEnabled) },
                    onClick = { viewModel.setSmartMediaEnabled(!state.smartMediaEnabled) }
                )
                OneUiListRow(
                    title = s.showMediaOnLockTitle,
                    summary = s.showMediaOnLockDescription,
                    enabled = state.smartMediaEnabled,
                    trailing = {
                        OneUiSwitch(
                            checked = state.smartMediaShowOnLock,
                            enabled = state.smartMediaEnabled,
                            onCheckedChange = viewModel::setSmartMediaShowOnLock
                        )
                    },
                    onClick = { viewModel.setSmartMediaShowOnLock(!state.smartMediaShowOnLock) }
                )
                OneUiListRow(
                    title = s.useSymbolsInMediaPlayerTitle,
                    summary = s.useSymbolsInMediaPlayerDescription,
                    enabled = state.smartMediaEnabled,
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = state.smartMediaUseSymbols,
                            enabled = state.smartMediaEnabled,
                            onCheckedChange = viewModel::setSmartMediaUseSymbols
                        )
                    },
                    onClick = { viewModel.setSmartMediaUseSymbols(!state.smartMediaUseSymbols) }
                )
            }
        }
        item(key = "misc-other") {
            Spacer(Modifier.height(12.dp))
            OneUiCardGroup {
                OneUiListRow(
                    title = s.callsTitle,
                    summary = s.callsDescription,
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_call),
                    trailing = { OneUiSwitch(state.smartCallsEnabled, viewModel::setSmartCallsEnabled) },
                    onClick = { viewModel.setSmartCallsEnabled(!state.smartCallsEnabled) }
                )
                OneUiListRow(
                    title = s.navigationMapsTitle,
                    summary = s.navigationMapsDescription,
                    leadingIcon = painterResource(R.drawable.oui_list_ic_car),
                    trailing = { OneUiSwitch(state.smartNavigationEnabled, viewModel::setSmartNavigationEnabled) },
                    onClick = { viewModel.setSmartNavigationEnabled(!state.smartNavigationEnabled) }
                )
                OneUiListRow(
                    title = s.weatherBroadcastsTitle,
                    summary = s.weatherBroadcastsDescription,
                    leadingIcon = painterResource(R.drawable.oui_ic_info),
                    showDivider = false,
                    trailing = { OneUiSwitch(state.smartWeatherEnabled, viewModel::setSmartWeatherEnabled) },
                    onClick = { viewModel.setSmartWeatherEnabled(!state.smartWeatherEnabled) }
                )
            }
        }
    }
}

@Composable
fun RulesPerAppBehaviorScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    val c = OneUi.colors
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var showDefaultsSheet by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    val afterTransition = rememberAfterPushTransition()
    LaunchedEffect(afterTransition) {
        if (afterTransition) viewModel.ensureInstalledAppsLoaded()
    }
    val overridesMap = state.presentationOverrides.packageOverrides
    val appsReady = afterTransition && state.hasLoadedInstalledApps && !state.isAppsLoading
    val visibleApps = remember(appsReady, state.installedApps, overridesMap, showSystem, query) {
        if (!appsReady) emptyList() else filterAndSortApps(state.installedApps, overridesMap.keys, showSystem, query)
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importPresentationOverridesFromUri(uri)
    }

    OneUiDetailScaffold(
        title = s.perAppSettingsTitle,
        onBack = onBack,
        avoidKeyboard = true,
        actions = listOf(
            OneUiAction(
                icon = painterResource(R.drawable.oui_custom_more_vert),
                label = "More",
                onClick = { showOverflowSheet = true }
            )
        ),
        floatingBottomReservedHeight = if (!appsReady) 0.dp else 74.dp,
        floatingBottom = if (!appsReady) null else { haze ->
            OneUiExpandableSearchPill(
                query = query,
                onQueryChange = { query = it },
                expanded = searchExpanded,
                onOpen = { searchExpanded = true },
                onClose = {
                    query = ""
                    searchExpanded = false
                },
                placeholder = s.searchAppsPlaceholder,
                hazeState = haze
            )
        }
    ) {
        item(key = "per-app-defaults") {
            OneUiCardGroup {
                OneUiListRow(
                    title = s.defaultsTitle,
                    summary = s.defaultsSubtitle,
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
                    leadingCircleColor = c.accent,
                    showDivider = false,
                    onClick = { showDefaultsSheet = true }
                )
            }
        }
        item(key = "per-app-header") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.appsListTitle,
                    style = OneUi.type.sectionLabel,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                OneUiTextButton(
                    text = if (showSystem) s.hideSystem else s.showSystem,
                    onClick = { showSystem = !showSystem }
                )
            }
        }
        if (!appsReady) {
            item(key = "per-app-loading") {
                OneUiCardGroup {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OneUiLoadingIndicator(size = 24.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(s.loadingApps, style = OneUi.type.body, color = c.onSurfaceVariant)
                    }
                }
            }
        } else if (visibleApps.isEmpty()) {
            item(key = "per-app-empty") {
                OneUiCardGroup {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (state.installedApps.isEmpty()) s.appsLoadFailed else s.searchNoResults,
                            style = OneUi.type.body,
                            color = c.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            oneUiCardItems(
                items = visibleApps,
                key = { _, app -> "per-app-${app.packageName}" }
            ) { _, app, isLast ->
                val hasCustom = app.packageName.lowercase() in overridesMap
                OneUiListRow(
                    title = app.label,
                    value = if (hasCustom) s.customOverrideBadge else null,
                    leadingSlot = {
                        OneUiAppAvatar(app = app, fallbackLabel = app.label, size = 36.dp)
                    },
                    showDivider = !isLast,
                    onClick = { editingApp = app }
                )
            }
        }
    }

    if (showOverflowSheet) {
        OneUiBottomSheet(onDismiss = { showOverflowSheet = false }) {
            OneUiCardGroup(containerColor = c.background) {
                OneUiListRow(
                    title = s.exportLabel,
                    leadingIcon = painterResource(R.drawable.oui_custom_download),
                    onClick = {
                        showOverflowSheet = false
                        viewModel.exportPresentationOverrides()
                    }
                )
                OneUiListRow(
                    title = s.importLabel,
                    leadingIcon = painterResource(R.drawable.oui_custom_upload),
                    showDivider = false,
                    onClick = {
                        showOverflowSheet = false
                        importLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                )
            }
        }
    }

    if (showDefaultsSheet) {
        AppPresentationEditorSheet(
            title = s.defaultsTitle,
            app = null,
            initialValue = state.presentationOverrides.defaultOverride,
            strings = s,
            onChanged = viewModel::updateDefaultPresentationOverride,
            onDismiss = { showDefaultsSheet = false }
        )
    }

    editingApp?.let { app ->
        val key = app.packageName.lowercase()
        val current = state.presentationOverrides.packageOverrides[key] ?: state.presentationOverrides.defaultOverride
        AppPresentationEditorSheet(
            title = app.label,
            app = app,
            initialValue = current,
            strings = s,
            onChanged = { updated -> viewModel.updateAppPresentationOverride(app.packageName, updated) },
            onDismiss = { editingApp = null }
        )
    }
}

@Composable
private fun AppPresentationEditorSheet(
    title: String,
    app: InstalledAppInfo?,
    initialValue: PresentationOverrideUi,
    strings: AppStrings,
    onChanged: (PresentationOverrideUi) -> Unit,
    onDismiss: () -> Unit
) {
    val c = OneUi.colors
    var current by remember(initialValue) { mutableStateOf(initialValue) }

    fun update(next: PresentationOverrideUi) {
        current = next
        onChanged(next)
    }

    OneUiBottomSheet(onDismiss = onDismiss) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sheetMax = (maxHeight * 0.6f).coerceAtLeast(280.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMax)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (app != null) {
                        OneUiAppAvatar(app = app, fallbackLabel = app.label, size = 42.dp)
                    } else {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(c.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
                                contentDescription = null,
                                tint = c.background,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = OneUi.type.sectionHeader, color = c.onSurface)
                        if (app != null) {
                            Text(
                                app.packageName,
                                style = OneUi.type.listSecondary,
                                color = c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OneUiCardGroup(containerColor = c.background) {
                    OneUiListRow(
                        title = strings.removeOriginalMessageTitle + strings.experimentalSuffix,
                        showDivider = false,
                        trailing = {
                            OneUiSwitch(
                                checked = current.removeOriginalMessage,
                                onCheckedChange = { update(current.copy(removeOriginalMessage = it)) }
                            )
                        },
                        onClick = { update(current.copy(removeOriginalMessage = !current.removeOriginalMessage)) }
                    )
                }

                OneUiSectionLabel(strings.titleSourceTitle)
                OneUiCardGroup(containerColor = c.background) {
                    OneUiListRow(
                        title = strings.notificationTitleOption,
                        trailing = {
                            OneUiRadioIndicator(current.titleSource == PresentationOverrideUi.TitleSource.NOTIFICATION_TITLE)
                        },
                        onClick = { update(current.copy(titleSource = PresentationOverrideUi.TitleSource.NOTIFICATION_TITLE)) }
                    )
                    OneUiListRow(
                        title = strings.appTitleOption,
                        showDivider = false,
                        trailing = {
                            OneUiRadioIndicator(current.titleSource == PresentationOverrideUi.TitleSource.APP_TITLE)
                        },
                        onClick = { update(current.copy(titleSource = PresentationOverrideUi.TitleSource.APP_TITLE)) }
                    )
                }

                OneUiSectionLabel(strings.contentSourceTitle)
                OneUiCardGroup(containerColor = c.background) {
                    OneUiListRow(
                        title = strings.notificationTextOption,
                        trailing = {
                            OneUiRadioIndicator(current.contentSource == PresentationOverrideUi.ContentSource.NOTIFICATION_TEXT)
                        },
                        onClick = { update(current.copy(contentSource = PresentationOverrideUi.ContentSource.NOTIFICATION_TEXT)) }
                    )
                    OneUiListRow(
                        title = strings.notificationTitleOption,
                        showDivider = false,
                        trailing = {
                            OneUiRadioIndicator(current.contentSource == PresentationOverrideUi.ContentSource.NOTIFICATION_TITLE)
                        },
                        onClick = { update(current.copy(contentSource = PresentationOverrideUi.ContentSource.NOTIFICATION_TITLE)) }
                    )
                }

                OneUiSectionLabel(strings.iconSourceTitle)
                OneUiCardGroup(containerColor = c.background) {
                    OneUiListRow(
                        title = strings.notificationIconOption,
                        trailing = {
                            OneUiRadioIndicator(current.iconSource == PresentationOverrideUi.IconSource.NOTIFICATION)
                        },
                        onClick = { update(current.copy(iconSource = PresentationOverrideUi.IconSource.NOTIFICATION)) }
                    )
                    OneUiListRow(
                        title = strings.appIconOption,
                        showDivider = false,
                        trailing = {
                            OneUiRadioIndicator(current.iconSource == PresentationOverrideUi.IconSource.APP)
                        },
                        onClick = { update(current.copy(iconSource = PresentationOverrideUi.IconSource.APP)) }
                    )
                }
            }
        }
    }
}

@Composable
fun RulesBypassScreen(
    state: LiveBridgeUiState,
    viewModel: LiveBridgeViewModel,
    onBack: () -> Unit
) {
    val s = state.strings
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val afterTransition = rememberAfterPushTransition()
    LaunchedEffect(afterTransition) {
        if (afterTransition) viewModel.ensureInstalledAppsLoaded()
    }
    val appsReady = afterTransition && state.hasLoadedInstalledApps && !state.isAppsLoading
    val visibleApps = remember(appsReady, state.installedApps, state.bypassPackages, showSystem, query) {
        if (!appsReady) emptyList() else filterAndSortApps(state.installedApps, state.bypassPackages, showSystem, query)
    }

    OneUiDetailScaffold(
        title = s.bypassTitle,
        onBack = onBack,
        avoidKeyboard = true,
        floatingBottomReservedHeight = if (!appsReady) 0.dp else 74.dp,
        floatingBottom = if (!appsReady) null else { haze ->
            OneUiExpandableSearchPill(
                query = query,
                onQueryChange = { query = it },
                expanded = searchExpanded,
                onOpen = { searchExpanded = true },
                onClose = {
                    query = ""
                    searchExpanded = false
                },
                placeholder = s.searchAppsPlaceholder,
                hazeState = haze
            )
        }
    ) {
        installedAppsToggleSection(
            state = state,
            selectedPackages = state.bypassPackages,
            visibleApps = visibleApps,
            isReady = appsReady,
            showSystemApps = showSystem,
            onToggleShowSystem = { showSystem = !showSystem },
            onTogglePackage = viewModel::toggleBypassPackage
        )
    }
}

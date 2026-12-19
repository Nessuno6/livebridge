package com.appsfolder.livebridge.ui.nowbar

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.liveupdate.AccessoryBatteryLiveMonitor
import com.appsfolder.livebridge.liveupdate.AccessoryLiveSnapshot
import com.appsfolder.livebridge.liveupdate.ChargingLiveMonitor
import com.appsfolder.livebridge.liveupdate.ChargingPolicy
import com.appsfolder.livebridge.liveupdate.ChargingSnapshot
import com.appsfolder.livebridge.liveupdate.ChargingSpeedTier
import com.appsfolder.livebridge.liveupdate.GalaxyBudsAncController
import com.appsfolder.livebridge.liveupdate.GalaxyBudsNoiseMode
import com.appsfolder.livebridge.liveupdate.NativeAppStrings
import com.appsfolder.livebridge.ui.oneui.OneUi
import com.appsfolder.livebridge.ui.oneui.OneUiDuration
import com.appsfolder.livebridge.ui.oneui.OneUiEasing
import com.appsfolder.livebridge.ui.oneui.OneUiGray
import com.appsfolder.livebridge.ui.oneui.OneUiShapes
import com.appsfolder.livebridge.ui.oneui.OneUiTheme
import com.appsfolder.livebridge.ui.oneui.OneUiWindowBlurController
import com.appsfolder.livebridge.ui.oneui.RecoilKind
import com.appsfolder.livebridge.ui.oneui.WindowBlurTier
import com.appsfolder.livebridge.ui.oneui.oneUiPopupEnter
import com.appsfolder.livebridge.ui.oneui.oneUiPopupExit
import com.appsfolder.livebridge.ui.oneui.recoilClickable
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Transparent host Activity that displays a top-anchored floating One UI 9 frosted-glass
 * Now Bar card using the 3-tier window blur system (`05-materials-blur.md` §C):
 * Tier 1 Android cross-window blur (25dp subtle frosted glass) -> Tier 2 Samsung `SemBlurInfo` -> Tier 3 solid fallback.
 */
class NowBarPopupActivity : ComponentActivity() {

    private var popupDialog: ComponentDialog? = null
    private var blurController: OneUiWindowBlurController? = null
    private val blurTierState = mutableStateOf(WindowBlurTier.Solid)
    private val modeState = mutableStateOf(MODE_ACCESSORY)
    private val deviceAddressState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableActivityTransitions()
        readIntent(intent)
        showFrostedCardDialog()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    override fun onDestroy() {
        blurController?.detachAfterDismiss()
        blurController = null
        popupDialog?.setOnDismissListener(null)
        popupDialog?.dismiss()
        popupDialog = null
        super.onDestroy()
    }

    private fun readIntent(intent: Intent?) {
        modeState.value = intent?.getStringExtra(EXTRA_MODE) ?: MODE_ACCESSORY
        deviceAddressState.value = intent?.getStringExtra(EXTRA_DEVICE_ADDRESS).orEmpty()
        if (modeState.value == MODE_CHARGING) {
            ChargingLiveMonitor.syncNow(applicationContext)
        } else {
            AccessoryBatteryLiveMonitor.syncNow(applicationContext)
        }
    }

    private fun showFrostedCardDialog() {
        val density = resources.displayMetrics.density
        val cornerPx = 28f * density // ONEUI-OK: panel corner radius 28dp [05 §D]
        val subtleBlurPx = (25f * density).roundToInt() // ONEUI-OK: notification background blur 25dp [05 §D]

        val dialog = ComponentDialog(this, R.style.Theme_LiveBridge_NowBarPopup)
        val dialogWindow = dialog.window ?: run {
            finishWithoutTransition()
            return
        }

        val screenWidthPx = resources.displayMetrics.widthPixels
        val sideMarginPx = (10f * density).roundToInt()
        val maxCardWidthPx = (420f * density).roundToInt()
        val cardWidthPx = min(screenWidthPx - (sideMarginPx * 2), maxCardWidthPx).coerceAtLeast(1)

        val statusBarTopPx = runCatching {
            windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        }.getOrDefault((32f * density).roundToInt())

        dialogWindow.setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        dialogWindow.setWindowAnimations(0)
        dialogWindow.attributes = dialogWindow.attributes.apply {
            width = cardWidthPx
            height = WindowManager.LayoutParams.WRAP_CONTENT
            y = statusBarTopPx + (8f * density).roundToInt()
            dimAmount = 0f
        }

        // Attach 3-tier frosted window blur BEFORE dialog.show() [05-materials-blur.md §C3]
        val controller = OneUiWindowBlurController(
            context = this,
            window = dialogWindow,
            androidRadiusPx = subtleBlurPx,
            cornerPx = cornerPx,
            samsungRadius = 210,
            onTierChanged = { tier -> blurTierState.value = tier }
        )
        controller.attachBeforeShow()
        blurController = controller

        val composeView = ComposeView(this).apply {
            setContent {
                OneUiTheme {
                    val mode by modeState
                    val address by deviceAddressState
                    val tier by blurTierState
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { visible = true }

                    AnimatedVisibility(
                        visible = visible,
                        enter = oneUiPopupEnter(TransformOrigin(0.5f, 0f)),
                        exit = oneUiPopupExit(TransformOrigin(0.5f, 0f))
                    ) {
                        when (mode) {
                            MODE_CHARGING -> ChargingFrostedPopupCard(
                                blurTier = tier,
                                onDismiss = { dialog.dismiss() }
                            )
                            else -> AccessoryFrostedPopupCard(
                                deviceAddress = address,
                                blurTier = tier,
                                onDismiss = { dialog.dismiss() }
                            )
                        }
                    }
                }
            }
        }

        dialogWindow.decorView.setViewTreeLifecycleOwner(this)
        dialogWindow.decorView.setViewTreeSavedStateRegistryOwner(this)
        dialog.setContentView(composeView)
        dialog.setCanceledOnTouchOutside(true)
        dialog.setOnDismissListener {
            blurController?.detachAfterDismiss()
            blurController = null
            finishWithoutTransition()
        }
        popupDialog = dialog
        dialog.show()
    }

    private fun disableActivityTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun finishWithoutTransition() {
        if (!isFinishing) {
            finish()
            disableActivityTransitions()
        }
    }

    companion object {
        private const val EXTRA_MODE = "nowbar_popup_mode"
        private const val EXTRA_DEVICE_ADDRESS = "nowbar_device_address"
        private const val MODE_ACCESSORY = "accessory"
        private const val MODE_CHARGING = "charging"

        fun createAccessoryPendingIntent(context: Context, deviceAddress: String): PendingIntent {
            val intent = Intent(context, NowBarPopupActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_MODE, MODE_ACCESSORY)
                putExtra(EXTRA_DEVICE_ADDRESS, deviceAddress)
            }
            val requestCode = ("nowbar_acc_$deviceAddress".hashCode()) and 0x7FFFFFFF
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun createChargingPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, NowBarPopupActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_MODE, MODE_CHARGING)
            }
            return PendingIntent.getActivity(
                context,
                743_002,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

@Composable
private fun FrostedNowBarCardSurface(
    blurTier: WindowBlurTier,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardFill = when (blurTier) {
        WindowBlurTier.Android -> if (isDark) {
            OneUiGray.G95.copy(alpha = 0.62f)
        } else {
            OneUiGray.G01.copy(alpha = 0.70f)
        }
        WindowBlurTier.Samsung -> if (isDark) {
            OneUiGray.G95.copy(alpha = 0.36f)
        } else {
            OneUiGray.G01.copy(alpha = 0.48f)
        }
        WindowBlurTier.Solid -> if (isDark) {
            OneUiGray.G95.copy(alpha = 0.94f)
        } else {
            OneUiGray.G01.copy(alpha = 0.94f)
        }
    }

    // Per 05-materials-blur.md §C6: Samsung tier uses no white rim/hairline border; Android/Solid get a subtle 1dp rim.
    val rimModifier = if (blurTier == WindowBlurTier.Samsung) {
        Modifier
    } else {
        Modifier.border(
            width = 1.dp,
            color = if (isDark) Color(0x26FFFFFF) else Color(0x14000000),
            shape = OneUiShapes.Panel
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OneUiShapes.Panel)
            .background(cardFill)
            .then(rimModifier)
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
private fun AccessoryFrostedPopupCard(
    deviceAddress: String,
    blurTier: WindowBlurTier,
    onDismiss: () -> Unit
) {
    val accessories by AccessoryBatteryLiveMonitor.activeAccessories.collectAsState()
    val info: AccessoryLiveSnapshot? = accessories[deviceAddress] ?: accessories.values.firstOrNull()
    val context = androidx.compose.ui.platform.LocalContext.current

    if (info == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var localAncMode by remember(info.deviceAddress) {
        mutableStateOf(GalaxyBudsAncController.getMode(info.deviceAddress))
    }
    LaunchedEffect(info) {
        localAncMode = GalaxyBudsAncController.getMode(info.deviceAddress)
    }

    val isDark = isSystemInDarkTheme()
    val primaryText = if (isDark) OneUiGray.G01 else OneUiGray.G100
    val secondaryText = if (isDark) OneUiGray.G30 else OneUiGray.G60
    val accentColor = Color(info.accentColor)
    val trackColor = if (isDark) Color(0x38FFFFFF) else Color(0x1F000000)

    val leftLabel = NativeAppStrings.text(context, "Left", "Левый", "Izq.", "Links", "Sol")
    val rightLabel = NativeAppStrings.text(context, "Right", "Правый", "Der.", "Rechts", "Sağ")
    val caseLabel = NativeAppStrings.text(context, "Case", "Кейс", "Estuche", "Case", "Kutu")
    val batteryLabel = NativeAppStrings.text(context, "Battery", "Заряд", "Batería", "Akku", "Pil")
    val offLabel = NativeAppStrings.text(context, "Off", "Выкл", "Desact.", "Aus", "Kapalı")

    FrostedNowBarCardSurface(blurTier = blurTier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header: rounded squircle icon badge + title & subtitle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(OneUiShapes.TileSmall)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(info.iconRes),
                        contentDescription = null,
                        tint = OneUiGray.G01,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = info.displayName,
                        style = OneUi.type.sectionHeader.copy(fontSize = 18.sp),
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = info.subtitle,
                        style = OneUi.type.heroSubtitle,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Battery progress rows aligned under the title column
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 62.dp, top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasSplit = info.leftPercent != null || info.rightPercent != null
                if (hasSplit) {
                    info.leftPercent?.let { left ->
                        BatteryMetricRow(
                            label = leftLabel,
                            percent = left,
                            barColor = accentColor,
                            trackColor = trackColor,
                            labelColor = primaryText.copy(alpha = 0.90f),
                            valueColor = primaryText
                        )
                    }
                    info.rightPercent?.let { right ->
                        BatteryMetricRow(
                            label = rightLabel,
                            percent = right,
                            barColor = accentColor,
                            trackColor = trackColor,
                            labelColor = primaryText.copy(alpha = 0.90f),
                            valueColor = primaryText
                        )
                    }
                } else {
                    val pct = info.combinedPercent ?: info.percentForColor
                    BatteryMetricRow(
                        label = batteryLabel,
                        percent = pct,
                        barColor = accentColor,
                        trackColor = trackColor,
                        labelColor = primaryText.copy(alpha = 0.90f),
                        valueColor = primaryText
                    )
                }

                info.casePercent?.let { cradle ->
                    BatteryMetricRow(
                        label = caseLabel,
                        percent = cradle,
                        barColor = accentColor,
                        trackColor = trackColor,
                        labelColor = primaryText.copy(alpha = 0.90f),
                        valueColor = primaryText
                    )
                }

                // Segmented Off | ANC pill toggle for Galaxy Buds
                if (info.showAncControls) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val segmentTrackBg = if (isDark) Color(0x26FFFFFF) else Color(0x14000000)
                    val activePillBg = Color(0xFF387AFF) // ONEUI-OK: Samsung One UI accent blue
                    val ancActive = localAncMode.isAncActive

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(OneUiShapes.Capsule)
                            .background(segmentTrackBg)
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SegmentPillButton(
                            label = offLabel,
                            selected = !ancActive,
                            activeColor = activePillBg,
                            inactiveTextColor = primaryText,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                localAncMode = GalaxyBudsNoiseMode.OFF
                                val appCtx = context.applicationContext
                                GalaxyBudsAncController.setModeAsync(appCtx, info.deviceAddress, GalaxyBudsNoiseMode.OFF) {
                                    AccessoryBatteryLiveMonitor.syncNow(appCtx)
                                }
                            }
                        )
                        SegmentPillButton(
                            label = "ANC",
                            selected = ancActive,
                            activeColor = activePillBg,
                            inactiveTextColor = primaryText,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                localAncMode = GalaxyBudsNoiseMode.ANC
                                val appCtx = context.applicationContext
                                GalaxyBudsAncController.setModeAsync(appCtx, info.deviceAddress, GalaxyBudsNoiseMode.ANC) {
                                    AccessoryBatteryLiveMonitor.syncNow(appCtx)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChargingFrostedPopupCard(
    blurTier: WindowBlurTier,
    onDismiss: () -> Unit
) {
    val snapshot: ChargingSnapshot? by ChargingLiveMonitor.latestSnapshot.collectAsState()
    val snap = snapshot
    if (snap == null || !snap.isCharging) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val isDark = isSystemInDarkTheme()
    val primaryText = if (isDark) OneUiGray.G01 else OneUiGray.G100
    val secondaryText = if (isDark) OneUiGray.G30 else OneUiGray.G60
    val accentColor = if (snap.tier.isBlueCharging) {
        Color(0xFF2589FF) // ONEUI-OK: Samsung fast / 2.0 charging blue
    } else {
        Color(0xFF25B871) // ONEUI-OK: Samsung normal charging green
    }
    val iconRes = if (snap.tier.usesDoubleBolt) {
        R.drawable.oui_ic_device_super_fast_charging
    } else {
        R.drawable.oui_ic_device_charging
    }
    val trackColor = if (isDark) Color(0x38FFFFFF) else Color(0x1F000000)
    val chipBg = if (isDark) Color(0x26FFFFFF) else Color(0x14000000)

    val title = ChargingPolicy.formatTitle(snap.tier)
    val etaLine = when {
        snap.isFull -> "Fully charged"
        snap.timeRemainingMs != null && snap.timeRemainingMs > 0L ->
            "${ChargingPolicy.formatChipText(snap)} until full"
        else -> "Charging in progress"
    }
    val tierBadge = when (snap.tier) {
        ChargingSpeedTier.SUPER_FAST_2 -> "Fast 2.0"
        ChargingSpeedTier.SUPER_FAST -> "Super Fast"
        ChargingSpeedTier.FAST -> "Fast"
        ChargingSpeedTier.FAST_WIRELESS -> "Fast Wireless"
        ChargingSpeedTier.WIRELESS -> "Wireless"
        ChargingSpeedTier.CHARGED -> "Full"
        ChargingSpeedTier.NORMAL -> "Normal"
    }

    FrostedNowBarCardSurface(blurTier = blurTier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(OneUiShapes.TileSmall)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = OneUiGray.G01,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = OneUi.type.sectionHeader.copy(fontSize = 18.sp),
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = etaLine,
                        style = OneUi.type.heroSubtitle,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 62.dp, top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BatteryMetricRow(
                    label = "Battery",
                    percent = snap.levelPercent,
                    barColor = accentColor,
                    trackColor = trackColor,
                    labelColor = primaryText.copy(alpha = 0.90f),
                    valueColor = primaryText,
                    barHeightDp = 7
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FrostedMetricChip(text = tierBadge, bgColor = chipBg, textColor = primaryText)
                    snap.watts?.takeIf { it in 1.0..150.0 }?.let { watts ->
                        FrostedMetricChip(
                            text = "${watts.roundToInt()}W",
                            bgColor = chipBg,
                            textColor = primaryText
                        )
                    }
                    snap.temperatureC?.takeIf { it in 10.0..70.0 }?.let { temp ->
                        FrostedMetricChip(
                            text = "${temp.roundToInt()}°C",
                            bgColor = chipBg,
                            textColor = primaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryMetricRow(
    label: String,
    percent: Int,
    barColor: Color,
    trackColor: Color,
    labelColor: Color,
    valueColor: Color,
    barHeightDp: Int = 6
) {
    val fraction by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = OneUiDuration.Default, easing = OneUiEasing.Default),
        label = "nowbar_battery_progress"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = OneUi.type.body,
            color = labelColor,
            maxLines = 1,
            modifier = Modifier.width(64.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, end = 14.dp)
                .height(barHeightDp.dp)
                .clip(OneUiShapes.Capsule)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(OneUiShapes.Capsule)
                    .background(barColor)
            )
        }
        Text(
            text = "${percent.coerceIn(0, 100)}%",
            style = OneUi.type.body.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(46.dp)
        )
    }
}

@Composable
private fun SegmentPillButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    inactiveTextColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(OneUiShapes.Capsule)
            .background(if (selected) activeColor else Color.Transparent)
            .recoilClickable(
                kind = RecoilKind.Button,
                shape = OneUiShapes.Capsule,
                hapticOnTap = true,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = OneUi.type.button,
            color = if (selected) OneUiGray.G01 else inactiveTextColor,
            maxLines = 1
        )
    }
}

@Composable
private fun FrostedMetricChip(
    text: String,
    bgColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .clip(OneUiShapes.Capsule)
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = OneUi.type.chip,
            color = textColor,
            maxLines = 1
        )
    }
}

package com.appsfolder.livebridge.liveupdate

import android.annotation.SuppressLint
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.ui.nowbar.NowBarPopupActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Monitors phone charging state and maintains a live One UI Now Bar / Android 16 Promoted Ongoing
 * charging pill showing estimated time remaining (`≈ 43m` / `≈ 31m`) with a device-charging icon:
 * green + 1 bolt for normal charging, blue + 1 bolt for fast charging, and blue + 2 bolts for
 * Fast Charging 2.0.
 */
object ChargingLiveMonitor {

    private const val TAG = "ChargingLiveMonitor"
    private const val NOTIF_ID = 743_001
    private const val POLL_INTERVAL_MS = 20_000L

    private const val COLOR_NORMAL_CHARGING = 0xFF25B871.toInt() // ONEUI-OK: Samsung normal charging green
    private const val COLOR_FAST_CHARGING = 0xFF2589FF.toInt() // ONEUI-OK: Samsung fast / 2.0 charging blue

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var registered = false
    private var isCurrentlyCharging = false
    private var appContext: Context? = null
    private var posted = false
    private val _latestSnapshot = MutableStateFlow<ChargingSnapshot?>(null)
    val latestSnapshot: StateFlow<ChargingSnapshot?> = _latestSnapshot.asStateFlow()

    private val pollRunnable = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            syncNow(ctx)
            synchronized(lock) {
                if (registered && isCurrentlyCharging) {
                    mainHandler.postDelayed(this, POLL_INTERVAL_MS)
                }
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> syncFromBatteryIntent(context.applicationContext, intent)
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED -> syncNow(context.applicationContext)
            }
        }
    }

    fun start(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!registered) {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                }
                runCatching {
                    ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    registered = true
                }.onFailure {
                    Log.w(TAG, "Failed to register charging receiver", it)
                }
            }
        }
        syncNow(ctx)
    }

    fun stop(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            mainHandler.removeCallbacks(pollRunnable)
            isCurrentlyCharging = false
            if (registered) {
                runCatching { ctx.unregisterReceiver(receiver) }
                registered = false
            }
            cancelLocked(ctx)
        }
    }

    fun syncNow(context: Context) {
        val ctx = context.applicationContext
        ioExecutor.execute {
            val sticky = runCatching {
                ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            syncInternal(ctx, sticky)
        }
    }

    private fun syncFromBatteryIntent(ctx: Context, intent: Intent) {
        ioExecutor.execute {
            syncInternal(ctx, intent)
        }
    }

    private fun syncInternal(ctx: Context, batteryIntent: Intent?) {
        val prefs = ConverterPrefs(ctx)
        if (!prefs.getConverterEnabled() || !prefs.getChargingLiveEnabled() || batteryIntent == null) {
            synchronized(lock) {
                isCurrentlyCharging = false
                mainHandler.removeCallbacks(pollRunnable)
                cancelLocked(ctx)
            }
            return
        }

        val snapshot = readSnapshot(ctx, batteryIntent)
        if (!snapshot.isCharging) {
            synchronized(lock) {
                isCurrentlyCharging = false
                mainHandler.removeCallbacks(pollRunnable)
                cancelLocked(ctx)
            }
            return
        }

        synchronized(lock) {
            val wasCharging = isCurrentlyCharging
            isCurrentlyCharging = true
            _latestSnapshot.value = snapshot
            if (registered && !wasCharging) {
                mainHandler.removeCallbacks(pollRunnable)
                mainHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS)
            }
            LiveUpdateNotifier.ensureChannel(ctx)
            postChargingNotification(ctx, snapshot)
        }
    }

    private fun readSnapshot(context: Context, intent: Intent): ChargingSnapshot {
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val levelPercent = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else 0
        val isPlugged = plugged != 0
        val isCharging = isPlugged && (
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            )
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL || levelPercent >= 100

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val timeRemainingMs = if (isCharging && !isFull && bm != null) {
            runCatching { bm.computeChargeTimeRemaining() }
                .getOrDefault(-1L)
                .takeIf { it > 0L }
        } else {
            null
        }

        // Samsung vendor extras on ACTION_BATTERY_CHANGED
        val samsungChargerType = intent.getIntExtra("charger_type", -1)
        val samsungOnline = intent.getIntExtra("online", -1)
        val hvCharger = intent.getBooleanExtra("hv_charger", false)
        val maxCurrentRaw = intent.getIntExtra("max_charging_current", 0)
        val maxVoltageRaw = intent.getIntExtra("max_charging_voltage", 0)
        val maxWatts = computeWattsFromRaw(maxCurrentRaw, maxVoltageRaw)

        val currentNowRaw = bm?.let {
            runCatching { it.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrDefault(0)
        } ?: 0
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val liveWatts = computeLiveWatts(currentNowRaw, voltageMv)

        val tier = ChargingPolicy.classifyTier(
            plugged = plugged,
            status = status,
            levelPercent = levelPercent,
            samsungChargerType = samsungChargerType,
            samsungOnline = samsungOnline,
            hvCharger = hvCharger,
            maxWatts = maxWatts,
            liveWatts = liveWatts
        )

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperatureC = if (tempTenths != Int.MIN_VALUE && tempTenths > 0) tempTenths / 10.0 else null

        val displayWatts = liveWatts?.takeIf { it >= 1.0 } ?: maxWatts?.takeIf { it >= 1.0 }

        return ChargingSnapshot(
            isCharging = isCharging,
            isFull = isFull,
            levelPercent = levelPercent,
            plugged = plugged,
            tier = tier,
            timeRemainingMs = timeRemainingMs,
            watts = displayWatts,
            temperatureC = temperatureC
        )
    }

    private fun computeWattsFromRaw(currentRaw: Int, voltageRaw: Int): Double? {
        if (currentRaw <= 0 || voltageRaw <= 0) return null
        val amps = if (currentRaw > 20_000) currentRaw / 1_000_000.0 else currentRaw / 1_000.0
        val volts = if (voltageRaw > 50_000) voltageRaw / 1_000_000.0 else voltageRaw / 1_000.0
        val watts = amps * volts
        return watts.takeIf { it in 1.0..150.0 }
    }

    private fun computeLiveWatts(currentNowRaw: Int, voltageMv: Int): Double? {
        if (currentNowRaw == 0 || voltageMv <= 0) return null
        val absCurrent = abs(currentNowRaw)
        val amps = if (absCurrent > 20_000) absCurrent / 1_000_000.0 else absCurrent / 1_000.0
        val volts = voltageMv / 1_000.0
        val watts = amps * volts
        return watts.takeIf { it in 1.0..150.0 }
    }

    @SuppressLint("MissingPermission")
    private fun postChargingNotification(context: Context, snapshot: ChargingSnapshot) {
        val accentColor = if (snapshot.tier.isBlueCharging) {
            COLOR_FAST_CHARGING
        } else {
            COLOR_NORMAL_CHARGING
        }
        val smallIconRes = if (snapshot.tier.usesDoubleBolt) {
            R.drawable.oui_ic_device_super_fast_charging
        } else {
            R.drawable.oui_ic_device_charging
        }
        val chipText = ChargingPolicy.formatChipText(snapshot)
        val title = ChargingPolicy.formatTitle(snapshot.tier)
        val subtitle = ChargingPolicy.formatSubtitle(snapshot)

        val builder = NotificationCompat.Builder(context, "livebridge_network_connections")
            .setSmallIcon(IconCompat.createWithResource(context, smallIconRes))
            .setContentTitle(title)
            .setContentText(subtitle)
            .setShortCriticalText(chipText)
            .setContentIntent(NowBarPopupActivity.createChargingPendingIntent(context))
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setLocalOnly(
                WearOsLiveUpdatesPolicy.isLocalOnly(
                    Build.VERSION.SDK_INT,
                    ConverterPrefs(context).getWearOsLiveUpdatesEnabled()
                )
            )
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(accentColor)
            .setProgress(100, snapshot.levelPercent, false)
            .setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgress(snapshot.levelPercent)
                    .setStyledByProgress(true)
            )
            .setRequestPromotedOngoing(true)

        if (DeviceProps.isSamsung()) {
            val extras = Bundle().apply {
                putBoolean("android.showSmallIcon", true)
                putInt("android.ongoingActivityNoti.chipBgColor", accentColor)
                putInt("android.ongoingActivityNoti.progress", snapshot.levelPercent)
                putInt("android.ongoingActivityNoti.progressMax", 100)
                putInt("android.ongoingActivityNoti.progressSegments.progressColor", accentColor)
            }
            builder.addExtras(extras)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, builder.build())
            posted = true
        }.onFailure {
            Log.w(TAG, "Failed to post charging live update", it)
        }
    }

    private fun cancelLocked(context: Context) {
        _latestSnapshot.value = null
        if (!posted) return
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID) }
        posted = false
    }
}

package com.appsfolder.livebridge.liveupdate

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.appsfolder.livebridge.R
import java.util.Locale

/**
 * Monitors connected Bluetooth accessories (Galaxy Buds, Watch, headsets, etc.) and maintains
 * live Now Bar (Promoted Ongoing) battery chips while they are connected.
 */
object AccessoryBatteryLiveMonitor {

    private const val TAG = "AccessoryBatteryLive"
    private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    private const val POLL_INTERVAL_MS = 60_000L
    private const val NOTIF_ID_BASE = 742_000

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registered = false
    private var appContext: Context? = null
    private val activeNotifIds = mutableMapOf<String, Int>()
    private val cachedLevels = mutableMapOf<String, Int>()

    private val pollRunnable = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            syncNow(ctx)
            if (registered) {
                mainHandler.postDelayed(this, POLL_INTERVAL_MS)
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (device != null && level in 0..100) {
                        synchronized(lock) {
                            cachedLevels[device.address] = level
                        }
                    }
                    syncNow(context.applicationContext)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    if (device != null) {
                        synchronized(lock) {
                            cachedLevels.remove(device.address)
                        }
                    }
                    syncNow(context.applicationContext)
                }
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    mainHandler.postDelayed({ syncNow(context.applicationContext) }, 1_200L)
                }
            }
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun start(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!registered) {
                val filter = IntentFilter().apply {
                    addAction(ACTION_BATTERY_LEVEL_CHANGED)
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                }
                runCatching {
                    ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
                    registered = true
                }.onFailure {
                    Log.w(TAG, "Failed to register Bluetooth battery receiver", it)
                }
                mainHandler.removeCallbacks(pollRunnable)
                mainHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS)
            }
        }
        syncNow(ctx)
    }

    fun stop(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            mainHandler.removeCallbacks(pollRunnable)
            if (registered) {
                runCatching { ctx.unregisterReceiver(receiver) }
                registered = false
            }
            cancelAllLocked(ctx)
        }
    }

    fun syncNow(context: Context) {
        val ctx = context.applicationContext
        val prefs = ConverterPrefs(ctx)
        if (!prefs.getConverterEnabled() || !prefs.getAccessoryBatteryLiveEnabled()) {
            synchronized(lock) { cancelAllLocked(ctx) }
            return
        }
        if (!hasBluetoothConnectPermission(ctx)) {
            synchronized(lock) { cancelAllLocked(ctx) }
            return
        }

        val devices = readConnectedBatteryDevices(ctx)
        val activeAddresses = devices.mapTo(mutableSetOf()) { it.address }

        synchronized(lock) {
            val manager = NotificationManagerCompat.from(ctx)
            val stale = activeNotifIds.keys.filter { it !in activeAddresses }
            for (addr in stale) {
                activeNotifIds.remove(addr)?.let { id ->
                    runCatching { manager.cancel(id) }
                }
            }

            if (devices.isEmpty()) return

            LiveUpdateNotifier.ensureChannel(ctx)
            for (info in devices) {
                val notifId = activeNotifIds.getOrPut(info.address) {
                    NOTIF_ID_BASE + ((info.address.hashCode() and 0x7FFFFFFF) % 10_000)
                }
                postBatteryNotification(ctx, manager, notifId, info)
            }
        }
    }

    private data class ConnectedAccessoryBattery(
        val address: String,
        val displayName: String,
        val compactName: String,
        val percent: Int,
        val detailText: String,
        val iconRes: Int
    )

    @SuppressLint("MissingPermission")
    private fun readConnectedBatteryDevices(context: Context): List<ConnectedAccessoryBattery> {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter = bm.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val result = mutableListOf<ConnectedAccessoryBattery>()

        for (device in bonded) {
            if (!isDeviceConnected(device)) continue
            val level = readBatteryLevel(device).takeIf { it in 0..100 }
                ?: synchronized(lock) { cachedLevels[device.address] }
                ?: continue
            val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
            if (rawName.isBlank()) continue

            val compact = compactDeviceLabel(rawName)
            result += ConnectedAccessoryBattery(
                address = device.address,
                displayName = rawName,
                compactName = compact,
                percent = level,
                detailText = "Battery $level%",
                iconRes = pickIconRes(rawName)
            )
        }
        return result
    }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val m = device.javaClass.getMethod("isConnected")
            (m.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    private fun readBatteryLevel(device: BluetoothDevice): Int {
        return runCatching {
            val m = device.javaClass.getMethod("getBatteryLevel")
            (m.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)
    }

    private fun compactDeviceLabel(raw: String): String {
        val withoutPossessive = raw.replace(Regex("^[^\\s]+'s\\s+", RegexOption.IGNORE_CASE), "").trim()
        val withoutGalaxy = withoutPossessive.replace(Regex("^galaxy\\s+", RegexOption.IGNORE_CASE), "").trim()
        val withoutSuffix = withoutGalaxy.replace(Regex("\\s*\\([A-Z0-9]{4}\\)\\s*$"), "").trim()
        val candidate = withoutSuffix.ifBlank { withoutGalaxy }.ifBlank { withoutPossessive }.ifBlank { raw }
        return if (candidate.length <= 12) candidate else candidate.take(12).trimEnd()
    }

    private fun pickIconRes(deviceName: String): Int {
        val lower = deviceName.lowercase(Locale.ROOT)
        return when {
            lower.contains("buds") || lower.contains("earbud") || lower.contains("airpod") || lower.contains("auricolar") ->
                R.drawable.oui_systemui_ic_buds4_solid
            lower.contains("watch") || lower.contains("orologio") ->
                R.drawable.oui_list_ic_wearable
            lower.contains("headset") || lower.contains("headphone") || lower.contains("cuffi") ->
                R.drawable.oui_list_ic_headset
            else ->
                R.drawable.oui_ic_audio_bluetooth
        }
    }

    @SuppressLint("MissingPermission")
    private fun postBatteryNotification(
        context: Context,
        manager: NotificationManagerCompat,
        notifId: Int,
        info: ConnectedAccessoryBattery
    ) {
        val chipText = "${info.compactName} ${info.percent}%"
        val accentColor = when {
            info.percent <= 15 -> Color.parseColor("#E8453C")
            info.percent <= 25 -> Color.parseColor("#F59E1B")
            else -> Color.parseColor("#387AFF")
        }

        val notification = NotificationCompat.Builder(
            context,
            "livebridge_network_connections"
        )
            .setSmallIcon(IconCompat.createWithResource(context, info.iconRes))
            .setContentTitle(info.displayName)
            .setContentText(info.detailText)
            .setShortCriticalText(chipText)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(accentColor)
            .setRequestPromotedOngoing(true)
            .build()

        runCatching {
            manager.notify(notifId, notification)
        }.onFailure {
            Log.w(TAG, "Failed to post accessory battery live update for ${info.displayName}", it)
        }
    }

    private fun cancelAllLocked(context: Context) {
        if (activeNotifIds.isEmpty()) return
        val manager = NotificationManagerCompat.from(context)
        activeNotifIds.values.forEach { id ->
            runCatching { manager.cancel(id) }
        }
        activeNotifIds.clear()
    }
}

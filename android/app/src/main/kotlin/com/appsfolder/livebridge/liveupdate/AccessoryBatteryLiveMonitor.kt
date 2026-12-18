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
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Monitors connected Bluetooth accessories (Galaxy Buds with Left/Right/Case differentiation,
 * headsets, and Galaxy Watch via Shizuku) and maintains live Now Bar (Promoted Ongoing) battery chips.
 */
object AccessoryBatteryLiveMonitor {

    private const val TAG = "AccessoryBatteryLive"
    private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    private const val POLL_INTERVAL_MS = 60_000L
    private const val NOTIF_ID_BASE = 742_000
    private const val SHIZUKU_PERMISSION_REQUEST_CODE = 7421

    // Samsung SMEP TLV metadata tags (little-endian 2-byte keys for BluetoothDevice.semGetMetadata)
    private val SMEP_TAG_BATTERY_LEFT = byteArrayOf(0x08, 0x02)
    private val SMEP_TAG_BATTERY_RIGHT = byteArrayOf(0x09, 0x02)
    private val SMEP_TAG_BATTERY_CRADLE = byteArrayOf(0x0A, 0x02)

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var registered = false
    private var appContext: Context? = null
    private val activeNotifIds = mutableMapOf<String, Int>()
    private val cachedLevels = mutableMapOf<String, Int>()

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE && grantResult == PackageManager.PERMISSION_GRANTED) {
            appContext?.let { syncNow(it) }
        }
    }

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

    fun isShizukuAvailable(): Boolean {
        return runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    }

    fun hasShizukuPermission(): Boolean {
        return runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestShizukuPermission(context: Context) {
        appContext = context.applicationContext
        runCatching {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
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
                runCatching { Shizuku.addRequestPermissionResultListener(shizukuPermissionListener) }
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
            runCatching { Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener) }
            cancelAllLocked(ctx)
        }
    }

    fun syncNow(context: Context) {
        val ctx = context.applicationContext
        ioExecutor.execute {
            syncInternal(ctx)
        }
    }

    private fun syncInternal(ctx: Context) {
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
        val activeKeys = devices.mapTo(mutableSetOf()) { it.key }

        synchronized(lock) {
            val manager = NotificationManagerCompat.from(ctx)
            val stale = activeNotifIds.keys.filter { it !in activeKeys }
            for (k in stale) {
                activeNotifIds.remove(k)?.let { id ->
                    runCatching { manager.cancel(id) }
                }
            }

            if (devices.isEmpty()) return

            LiveUpdateNotifier.ensureChannel(ctx)
            for (info in devices) {
                val notifId = activeNotifIds.getOrPut(info.key) {
                    NOTIF_ID_BASE + ((info.key.hashCode() and 0x7FFFFFFF) % 10_000)
                }
                postBatteryNotification(ctx, manager, notifId, info)
            }
        }
    }

    private data class ConnectedAccessoryBattery(
        val key: String,
        val displayName: String,
        val chipText: String,
        val detailText: String,
        val percentForColor: Int,
        val iconRes: Int
    )

    @SuppressLint("MissingPermission")
    private fun readConnectedBatteryDevices(context: Context): List<ConnectedAccessoryBattery> {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter = bm.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val connectedDevices = bonded.filter { isDeviceConnected(it) }
        val shizukuCompanionLevels = if (hasShizukuPermission()) {
            readSamsungBatteryWidgetViaShizuku()
        } else {
            emptyMap()
        }

        val result = mutableListOf<ConnectedAccessoryBattery>()

        for (device in connectedDevices) {
            val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
            if (rawName.isBlank()) continue
            val compact = compactDeviceLabel(rawName)
            val iconRes = pickIconRes(rawName)

            // 1) Try Samsung SMEP Left / Right / Case metadata for Galaxy Buds
            val split = readSamsungBudsSplitBattery(device)
            if (split != null && (split.left != null || split.right != null)) {
                val formatted = AccessoryBatteryPolicy.formatBudsBatteryDisplay(compact, split)
                result += ConnectedAccessoryBattery(
                    key = device.address,
                    displayName = rawName,
                    chipText = formatted.first,
                    detailText = formatted.second,
                    percentForColor = split.effectiveMinPercent() ?: 50,
                    iconRes = iconRes
                )
                continue
            }

            // 2) Standard Bluetooth HFP battery level
            val hfpLevel = readBatteryLevel(device).takeIf { it in 0..100 }
                ?: synchronized(lock) { cachedLevels[device.address] }
            if (hfpLevel != null) {
                result += ConnectedAccessoryBattery(
                    key = device.address,
                    displayName = rawName,
                    chipText = "$compact $hfpLevel%",
                    detailText = "Battery $hfpLevel%",
                    percentForColor = hfpLevel,
                    iconRes = iconRes
                )
                continue
            }

            // 3) Shizuku Samsung BatteryWidget fallback (for Galaxy Watch7 & Samsung wearables)
            val macSuffix = device.address.takeLast(5).uppercase(Locale.ROOT)
            val shizukuInfo = shizukuCompanionLevels[macSuffix]
                ?: shizukuCompanionLevels.values.firstOrNull {
                    it.name.equals(rawName, ignoreCase = true) ||
                        compactDeviceLabel(it.name).equals(compact, ignoreCase = true)
                }
            if (shizukuInfo != null && shizukuInfo.level in 0..100) {
                val chargingSuffix = if (shizukuInfo.charging) " ⚡" else ""
                result += ConnectedAccessoryBattery(
                    key = device.address,
                    displayName = rawName,
                    chipText = "$compact ${shizukuInfo.level}%$chargingSuffix",
                    detailText = if (shizukuInfo.charging) "Charging ${shizukuInfo.level}%" else "Battery ${shizukuInfo.level}%",
                    percentForColor = shizukuInfo.level,
                    iconRes = iconRes
                )
            }
        }
        return result
    }

    private fun readSamsungBudsSplitBattery(device: BluetoothDevice): BudsSplitBattery? {
        val left = readSemMetadataPercent(device, SMEP_TAG_BATTERY_LEFT)
        val right = readSemMetadataPercent(device, SMEP_TAG_BATTERY_RIGHT)
        val cradle = readSemMetadataPercent(device, SMEP_TAG_BATTERY_CRADLE)
        if (left == null && right == null && cradle == null) {
            return null
        }
        return BudsSplitBattery(left = left, right = right, cradle = cradle)
    }

    private fun readSemMetadataPercent(device: BluetoothDevice, tag: ByteArray): Int? {
        return runCatching {
            val method = device.javaClass.getMethod("semGetMetadata", ByteArray::class.java)
            val bytes = method.invoke(device, tag) as? ByteArray ?: return null
            if (bytes.isEmpty()) return null
            // Samsung semGetMetadata returns either [tagLo, tagHi, len, value] or [value]
            val raw = (bytes.last().toInt() and 0xFF)
            if (raw in 0..100) raw else null
        }.getOrNull()
    }

    private data class ShizukuDeviceBattery(
        val macSuffix: String,
        val name: String,
        val level: Int,
        val charging: Boolean
    )

    private val widgetDevicePattern = Regex(
        "DeviceInfo\\{mID='[^']*([0-9A-Fa-f]{2}:[0-9A-Fa-f]{2})\\d?',\\s*mDeviceName='([^']+)',\\s*mDeviceType\\s*=\\s*(\\d+),\\s*mBatteryLevel\\s*=\\s*(\\d+),\\s*mIsCharging\\s*=\\s*(true|false)"
    )

    private fun readSamsungBatteryWidgetViaShizuku(): Map<String, ShizukuDeviceBattery> {
        return runCatching {
            val newProcess = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val process = newProcess.invoke(
                null,
                arrayOf("sh", "-c", "logcat -d -s BatteryWidget/DeviceInfoManager:I BatteryWidget/ArcWidget:I | tail -n 30"),
                null,
                null
            ) as Process

            val map = linkedMapOf<String, ShizukuDeviceBattery>()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    for (m in widgetDevicePattern.findAll(line)) {
                        val suffix = m.groupValues[1].uppercase(Locale.ROOT)
                        val name = m.groupValues[2].trim()
                        val deviceType = m.groupValues[3].toIntOrNull() ?: 0
                        val level = m.groupValues[4].toIntOrNull() ?: -1
                        val charging = m.groupValues[5] == "true"
                        // Skip deviceType == 0 (the phone itself)
                        if (deviceType != 0 && level in 0..100 && name.isNotBlank() && name != "null") {
                            map[suffix] = ShizukuDeviceBattery(suffix, name, level, charging)
                        }
                    }
                    line = reader.readLine()
                }
            }
            process.waitFor()
            map
        }.getOrElse {
            Log.w(TAG, "Shizuku companion battery read skipped/failed", it)
            emptyMap()
        }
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
        val accentColor = when {
            info.percentForColor <= 15 -> Color.parseColor("#E8453C")
            info.percentForColor <= 25 -> Color.parseColor("#F59E1B")
            else -> Color.parseColor("#387AFF")
        }

        val notification = NotificationCompat.Builder(
            context,
            "livebridge_network_connections"
        )
            .setSmallIcon(IconCompat.createWithResource(context, info.iconRes))
            .setContentTitle(info.displayName)
            .setContentText(info.detailText)
            .setShortCriticalText(info.chipText)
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

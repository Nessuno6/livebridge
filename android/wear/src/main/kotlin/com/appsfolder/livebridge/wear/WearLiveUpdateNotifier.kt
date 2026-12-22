package com.appsfolder.livebridge.wear

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Posts bridged phone Live Updates as native Wear OS Ongoing Activities / Promoted Ongoing
 * notifications so they appear directly in the Galaxy Watch Now Bar.
 */
object WearLiveUpdateNotifier {

    private const val TAG = "LiveBridgeWear"
    private const val CHANNEL_ID = "livebridge_wear_live_updates"
    private const val NOTIF_ID_OFFSET = 10_000

    private val activeIds = ConcurrentHashMap.newKeySet<Int>()
    private val _activeCount = MutableStateFlow(0)
    val activeCount: StateFlow<Int> = _activeCount.asStateFlow()

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.live_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun post(context: Context, payload: WearProtocol.LiveUpdatePayload) {
        val app = context.applicationContext
        ensureChannel(app)

        val notifId = mapNotificationId(payload.id)
        val touchIntent = PendingIntent.getActivity(
            app,
            notifId,
            Intent(app, WearActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val decodedBitmap = payload.iconPng?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
        val smallIcon = if (decodedBitmap != null) {
            IconCompat.createWithBitmap(decodedBitmap)
        } else {
            IconCompat.createWithResource(app, R.drawable.ic_stat_liveupdate)
        }

        val chipText = payload.chipText.ifBlank { payload.title }.take(24)

        val builder = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setContentTitle(payload.title.ifBlank { app.getString(R.string.app_name) })
            .setContentText(payload.text)
            .setSubText(payload.subText.takeIf { it.isNotBlank() })
            .setContentIntent(touchIntent)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(payload.accentColor)
            .setShortCriticalText(chipText)
            .setRequestPromotedOngoing(true)

        if (payload.indeterminate) {
            builder.setProgress(0, 0, true)
            builder.setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgressIndeterminate(true)
                    .setStyledByProgress(true)
            )
        } else if (payload.progress >= 0 && payload.progressMax > 0) {
            val pct = ((payload.progress.toFloat() / payload.progressMax.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
            builder.setProgress(100, pct, false)
            builder.setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgress(pct)
                    .setStyledByProgress(true)
                    .addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(100).setColor(payload.accentColor)
                    )
            )
        }

        // Attach Wear OS OngoingActivity metadata so Wear OS / One UI Watch Now Bar picks it up.
        runCatching {
            val status = Status.Builder()
                .addTemplate("#text#")
                .addPart("text", Status.TextPart(chipText))
                .build()
            OngoingActivity.Builder(app, notifId, builder)
                .setStaticIcon(R.drawable.ic_stat_liveupdate)
                .setTouchIntent(touchIntent)
                .setStatus(status)
                .build()
                .apply(app)
        }.onFailure {
            Log.w(TAG, "OngoingActivity.apply failed: ${it.message}")
        }

        runCatching {
            NotificationManagerCompat.from(app).notify(notifId, builder.build())
            activeIds.add(notifId)
            _activeCount.value = activeIds.size
        }.onFailure {
            Log.w(TAG, "Failed to post watch live update $notifId", it)
        }
    }

    fun cancel(context: Context, sourceId: Int) {
        val notifId = mapNotificationId(sourceId)
        runCatching { NotificationManagerCompat.from(context.applicationContext).cancel(notifId) }
        activeIds.remove(notifId)
        _activeCount.value = activeIds.size
    }

    fun clearAll(context: Context) {
        val manager = NotificationManagerCompat.from(context.applicationContext)
        val ids = activeIds.toList()
        activeIds.clear()
        ids.forEach { id -> runCatching { manager.cancel(id) } }
        _activeCount.value = 0
    }

    private fun mapNotificationId(sourceId: Int): Int {
        return NOTIF_ID_OFFSET + (sourceId and 0x00FFFFFF)
    }
}

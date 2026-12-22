package com.appsfolder.livebridge.wear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Wear OS LiveBridge dashboard opened when tapping the Watch Now Bar pill or app icon.
 * Displays all active phone Live Updates with full details (charging %, ETA, wattage,
 * battery temperature, weather, downloads, Buds battery, etc.) in scrollable round-watch cards.
 */
class WearActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var cardsContainer: LinearLayout
    private lateinit var headerSubtitle: TextView

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { renderUpdates(WearLiveUpdateNotifier.activeUpdates.value) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WearLiveUpdateNotifier.ensureChannel(this)

        val dp = resources.displayMetrics.density
        val sidePad = (dp * 16).toInt()
        val vertPad = (dp * 28).toInt()

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            isVerticalScrollBarEnabled = false
            isFocusable = true
            isFocusableInTouchMode = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(sidePad, vertPad, sidePad, vertPad)
        }

        val headerTitle = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        headerSubtitle = TextView(this).apply {
            setTextColor(Color.parseColor("#9BA3AF"))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, (dp * 2).toInt(), 0, (dp * 10).toInt())
        }
        cardsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        root.addView(headerTitle)
        root.addView(headerSubtitle)
        root.addView(cardsContainer)
        scrollView.addView(root)
        setContentView(scrollView)
        scrollView.requestFocus()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        scope.launch(Dispatchers.IO) {
            SelfUpdate.publishInfo(applicationContext)
        }

        scope.launch {
            WearLiveUpdateNotifier.activeUpdates.collectLatest { list ->
                renderUpdates(list)
            }
        }

        scope.launch {
            SelfUpdate.pendingConfirm.collectLatest { confirm ->
                if (confirm != null) {
                    runCatching { startActivity(confirm) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        SelfUpdate.pendingConfirm.value?.let { confirm ->
            runCatching { startActivity(confirm) }
        }
    }

    private fun renderUpdates(updates: List<WearProtocol.LiveUpdatePayload>) {
        val dp = resources.displayMetrics.density
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()

        headerSubtitle.text = when {
            !granted -> "Notification permission required"
            updates.isEmpty() -> "v$ver · Waiting for phone Live Updates"
            updates.size == 1 -> "1 active Live Update"
            else -> "${updates.size} active Live Updates"
        }

        cardsContainer.removeAllViews()
        if (updates.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = "Active notifications from your phone will appear here and in the Watch Now Bar."
                setTextColor(Color.parseColor("#8E96A4"))
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding((dp * 8).toInt(), (dp * 10).toInt(), (dp * 8).toInt(), (dp * 6).toInt())
            }
            cardsContainer.addView(emptyView)
            return
        }

        updates.forEachIndexed { index, item ->
            val card = buildLiveUpdateCard(item, dp)
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                if (index > 0) topMargin = (dp * 8).toInt()
            }
            cardsContainer.addView(card, lp)
        }

        if (updates.size > 1) {
            val clearAllBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp * 18f
                setColor(Color.parseColor("#2A2F3A"))
            }
            val clearAllButton = TextView(this).apply {
                text = "Dismiss all"
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = clearAllBg
                setPadding((dp * 14).toInt(), (dp * 9).toInt(), (dp * 14).toInt(), (dp * 9).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (dp * 10).toInt()
                }
                setOnClickListener {
                    WearLiveUpdateNotifier.dismissAllFromWatch(this@WearActivity)
                }
            }
            cardsContainer.addView(clearAllButton)
        }
    }

    private fun buildLiveUpdateCard(item: WearProtocol.LiveUpdatePayload, dp: Float): LinearLayout {
        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp * 18f
            setColor(Color.parseColor("#1D2026"))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            val pad = (dp * 12).toInt()
            setPadding(pad, pad, pad, pad)
        }

        // Top row: icon + title/subText + chip pill
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val iconSize = (dp * 32).toInt()
        val iconView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = (dp * 10).toInt()
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            val bmp = item.iconPng?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            }
            if (bmp != null) {
                setImageBitmap(bmp)
            } else {
                setImageResource(R.drawable.ic_stat_liveupdate)
                setColorFilter(Color.WHITE)
            }
        }
        topRow.addView(iconView)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleView = TextView(this).apply {
            text = item.title.ifBlank { getString(R.string.app_name) }
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        titleCol.addView(titleView)

        if (item.subText.isNotBlank()) {
            val subView = TextView(this).apply {
                text = item.subText
                setTextColor(Color.parseColor("#9BA3AF"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            titleCol.addView(subView)
        }
        topRow.addView(titleCol)

        if (item.chipText.isNotBlank() && item.chipText != item.title) {
            val chipBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp * 12f
                setColor(item.accentColor)
            }
            val chipView = TextView(this).apply {
                text = item.chipText
                setTextColor(Color.WHITE)
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                background = chipBg
                setPadding((dp * 7).toInt(), (dp * 3).toInt(), (dp * 7).toInt(), (dp * 3).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = (dp * 6).toInt()
                }
            }
            topRow.addView(chipView)
        }

        card.addView(topRow)

        // Detailed text (e.g. "75% · ≈ 41m until full · 15W · 31°C" or weather details)
        if (item.text.isNotBlank()) {
            val detailsView = TextView(this).apply {
                text = item.text
                setTextColor(Color.parseColor("#D8DFE8"))
                textSize = 12f
                setPadding(0, (dp * 8).toInt(), 0, 0)
            }
            card.addView(detailsView)
        }

        // Progress bar when present
        if (item.indeterminate || (item.progress >= 0 && item.progressMax > 0)) {
            val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (dp * 6).toInt()
                ).apply {
                    topMargin = (dp * 8).toInt()
                }
                isIndeterminate = item.indeterminate
                if (!item.indeterminate) {
                    max = item.progressMax.coerceAtLeast(1)
                    progress = item.progress.coerceIn(0, max)
                }
                progressTintList = ColorStateList.valueOf(item.accentColor)
                progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
            }
            card.addView(progressBar)
        }

        // Dismiss button (clears on both watch and phone)
        val dismissBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp * 14f
            setColor(Color.parseColor("#2B313C"))
        }
        val dismissBtn = TextView(this).apply {
            text = "Dismiss"
            setTextColor(Color.parseColor("#E5E9F0"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = dismissBg
            setPadding((dp * 10).toInt(), (dp * 6).toInt(), (dp * 10).toInt(), (dp * 6).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (dp * 10).toInt()
            }
            setOnClickListener {
                WearLiveUpdateNotifier.dismissFromWatch(this@WearActivity, item.id)
            }
        }
        card.addView(dismissBtn)

        return card
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

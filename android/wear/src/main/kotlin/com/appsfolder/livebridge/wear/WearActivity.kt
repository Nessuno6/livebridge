package com.appsfolder.livebridge.wear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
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
 * Lightweight Wear OS receiver status screen:
 * - Requests POST_NOTIFICATIONS if needed
 * - Publishes installed version info to the phone
 * - Displays active bridged Live Updates count and handles self-update confirmation prompts
 */
class WearActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var statusView: TextView

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { updateStatusText(WearLiveUpdateNotifier.activeCount.value) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WearLiveUpdateNotifier.ensureChannel(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            val pad = (resources.displayMetrics.density * 24).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
        }
        statusView = TextView(this).apply {
            setTextColor(Color.parseColor("#B0B8C4"))
            textSize = 13f
            gravity = Gravity.CENTER
            val top = (resources.displayMetrics.density * 8).toInt()
            setPadding(0, top, 0, 0)
        }
        root.addView(titleView)
        root.addView(statusView)
        setContentView(root)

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
            WearLiveUpdateNotifier.activeCount.collectLatest { count ->
                updateStatusText(count)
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

    private fun updateStatusText(activeCount: Int) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
        statusView.text = when {
            !granted -> "Notification permission required"
            activeCount == 0 -> "Ready · v$ver\nWaiting for phone Live Updates"
            activeCount == 1 -> "Active · v$ver\n1 Live Update in Now Bar"
            else -> "Active · v$ver\n$activeCount Live Updates in Now Bar"
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

package com.appsfolder.livebridge.ui.oneui

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.view.View
import android.view.Window
import android.view.WindowManager
import java.util.WeakHashMap
import java.util.function.Consumer
import kotlin.math.roundToInt

/**
 * 3-tier cross-window blur system following Samsung One UI 9 guidelines (`05-materials-blur.md` §C):
 * - [Android]: standard API 31+ `Window.setBackgroundBlurRadius` when cross-window blur is enabled.
 * - [Samsung]: `android.view.SemBlurInfo` reflection fallback when Android blur is unavailable.
 * - [Solid]: near-opaque One UI surface fallback (e.g. Battery Saver / blur disabled).
 */
enum class WindowBlurTier { Android, Samsung, Solid }

/** Pure blur tier and radius math (unit-tested independently of Android/Samsung reflection). */
object WindowBlurMath {
    const val SAMSUNG_MAX_RADIUS = 300

    fun chooseTier(
        crossWindowEnabled: Boolean,
        samsungAvailable: Boolean,
        forced: WindowBlurTier? = null
    ): WindowBlurTier {
        return forced ?: when {
            crossWindowEnabled -> WindowBlurTier.Android
            samsungAvailable -> WindowBlurTier.Samsung
            else -> WindowBlurTier.Solid
        }
    }

    /** Maps an Android blur radius (px) into Samsung's 1..300 range; never returns 0 while visible. */
    fun samsungRadius(
        androidPx: Float,
        androidMaxPx: Float,
        fade: Float = 1f,
        samsungMaxRadius: Int = SAMSUNG_MAX_RADIUS
    ): Int {
        if (androidMaxPx <= 0f) return 1
        val fraction = (androidPx / androidMaxPx).coerceIn(0f, 1f)
        val clampedFade = fade.coerceIn(0f, 1f)
        return (fraction * samsungMaxRadius * clampedFade).roundToInt().coerceIn(1, samsungMaxRadius)
    }

    /** Thin cards smear: full blur above 60% visible height, fading smoothly to 0 below 30%. */
    fun heightFade(visibleFraction: Float): Float {
        return ((visibleFraction - 0.30f) / 0.30f).coerceIn(0f, 1f)
    }
}

/**
 * Transparent window background drawable that draws nothing itself while providing a rounded
 * rectangle [Outline] so Android/Samsung cross-window blur clips cleanly to the card corners.
 */
class RoundedOutlineDrawable(private val cornerRadiusPx: Float) : Drawable() {
    override fun draw(canvas: Canvas) = Unit

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT

    override fun getOutline(outline: Outline) {
        if (!bounds.isEmpty) {
            outline.setRoundRect(bounds, cornerRadiusPx)
        }
    }
}

/** Samsung `SemBlurInfo` reflection bridge; never throws on non-Samsung or changed firmware. */
internal object SemBlurBridge {
    private const val TAG = "OneUiWindowBlur"
    private val infoClass = runCatching { Class.forName("android.view.SemBlurInfo") }.getOrNull()
    private val builderClass = runCatching { Class.forName("android.view.SemBlurInfo\$Builder") }.getOrNull()
    private val windowMode = runCatching { infoClass?.getField("BLUR_MODE_WINDOW")?.getInt(null) }.getOrNull()
    private val setBlurMethod = runCatching {
        infoClass?.let { View::class.java.getMethod("semSetBlurInfo", it) }
    }.getOrNull()

    val available: Boolean
        get() = infoClass != null && builderClass != null && windowMode != null && setBlurMethod != null

    // Samsung Quick Settings glass colour adjustment [05-materials-blur.md §C2]
    private val bgColorAdjustment = floatArrayOf(0.10f, 0.18f, 0.85f)
    private val lastRadiusByView = WeakHashMap<View, Int>()

    @Volatile
    var colorAdjustmentMissing: Boolean = false
        private set

    /**
     * Applies Samsung window blur to [view]. Only pass `radius <= 0` AFTER the window is dismissed
     * (never while visible, or Samsung flashes black frames).
     */
    fun apply(view: View, radius: Int, cornerPx: Float): Boolean {
        if (!available) return false
        val cached = synchronized(lastRadiusByView) { lastRadiusByView[view] }
        if (cached == radius) return true
        return runCatching {
            if (radius <= 0) {
                setBlurMethod?.invoke(view, null)
                synchronized(lastRadiusByView) { lastRadiusByView.remove(view) }
                return true
            }
            val builder = builderClass!!.getConstructor(Int::class.javaPrimitiveType).newInstance(windowMode)
            invokeNumeric(builder, "setRadius", radius)
            invokeNumeric(builder, "setBackgroundCornerRadius", cornerPx)
            runCatching {
                invokeNumeric(
                    builder,
                    "setBGColorAdjustment",
                    bgColorAdjustment[0],
                    bgColorAdjustment[1],
                    bgColorAdjustment[2]
                )
            }.onFailure {
                colorAdjustmentMissing = true
            }
            val blurInfo = builderClass.getMethod("build").invoke(builder)
            setBlurMethod?.invoke(view, blurInfo)
            synchronized(lastRadiusByView) { lastRadiusByView[view] = radius }
            true
        }.getOrElse { e ->
            Log.w(
                TAG,
                "Samsung blur failed: ${e.javaClass.simpleName} (BGCA missing=$colorAdjustmentMissing)"
            )
            false
        }
    }

    private fun invokeNumeric(target: Any, name: String, vararg values: Number) {
        val method = target.javaClass.methods.first {
            it.name == name && it.parameterTypes.size == values.size
        }
        val args = method.parameterTypes.mapIndexed { idx, type ->
            when (type) {
                Float::class.javaPrimitiveType -> values[idx].toFloat()
                Int::class.javaPrimitiveType -> values[idx].toInt()
                else -> values[idx]
            }
        }.toTypedArray()
        method.invoke(target, *args)
    }
}

/**
 * Installs 3-tier One UI 9 frosted window blur on a floating [Window] before it is shown,
 * and tracks live `CrossWindowBlurEnabled` changes (e.g. Battery Saver toggles).
 */
class OneUiWindowBlurController(
    private val context: Context,
    private val window: Window,
    private val androidRadiusPx: Int,
    private val cornerPx: Float,
    private val samsungRadius: Int = WindowBlurMath.samsungRadius(
        androidPx = androidRadiusPx.toFloat(),
        androidMaxPx = (androidRadiusPx * 1.35f).coerceAtLeast(1f)
    ),
    private val onTierChanged: (WindowBlurTier) -> Unit,
    private val forcedTier: WindowBlurTier? = null
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var blurEnabledListener: Consumer<Boolean>? = null

    fun attachBeforeShow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setBackgroundDrawable(RoundedOutlineDrawable(cornerPx))
        applyCurrentTier()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager != null) {
            val listener = Consumer<Boolean> { applyCurrentTier() }
            runCatching {
                windowManager.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
                blurEnabledListener = listener
            }
        }
    }

    fun detachAfterDismiss() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager != null) {
            blurEnabledListener?.let { listener ->
                runCatching { windowManager.removeCrossWindowBlurEnabledListener(listener) }
            }
        }
        blurEnabledListener = null
        SemBlurBridge.apply(window.decorView, 0, cornerPx)
    }

    private fun applyCurrentTier() {
        val crossWindowEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (windowManager?.isCrossWindowBlurEnabled == true)
        when (val tier = WindowBlurMath.chooseTier(crossWindowEnabled, SemBlurBridge.available, forcedTier)) {
            WindowBlurTier.Android -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.setBackgroundBlurRadius(androidRadiusPx.coerceAtLeast(1))
                }
                onTierChanged(WindowBlurTier.Android)
            }
            WindowBlurTier.Samsung -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.setBackgroundBlurRadius(0)
                }
                if (SemBlurBridge.apply(window.decorView, samsungRadius.coerceAtLeast(1), cornerPx)) {
                    onTierChanged(WindowBlurTier.Samsung)
                } else {
                    onTierChanged(WindowBlurTier.Solid)
                }
            }
            WindowBlurTier.Solid -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.setBackgroundBlurRadius(0)
                }
                onTierChanged(WindowBlurTier.Solid)
            }
        }
    }
}

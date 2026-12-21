package com.example.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.random.Random

class RideAutoClickerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastActionTime = 0L

    private val targetPackages = setOf(
        "com.pickme.driver",
        "com.ubercab.driver"
    )

    private val acceptKeywords = listOf(
        "accept", "confirm", "book", "take", "start", "go"
    )

    companion object {
        const val PREFS_NAME = "chatuw_spread_prefs"
        const val KEY_AUTO_ENABLED = "auto_click_enabled"
        const val KEY_BASE_DELAY_MS = "base_spread_delay_ms"
        const val KEY_JITTER_MS = "random_jitter_ms"
        const val KEY_OFFSET_PX = "random_offset_px"
        const val KEY_COOLDOWN_MS = "scan_cooldown_ms"

        fun updateSpreadSettings(
            context: Context,
            enabled: Boolean? = null,
            baseDelayMs: Long? = null,
            jitterMs: Long? = null,
            offsetPx: Int? = null,
            cooldownMs: Long? = null
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                enabled?.let { putBoolean(KEY_AUTO_ENABLED, it) }
                baseDelayMs?.let { putLong(KEY_BASE_DELAY_MS, it.coerceIn(10L, 1000L)) }
                jitterMs?.let { putLong(KEY_JITTER_MS, it.coerceIn(0L, 250L)) }
                offsetPx?.let { putInt(KEY_OFFSET_PX, it.coerceIn(0, 30)) }
                cooldownMs?.let { putLong(KEY_COOLDOWN_MS, it.coerceIn(150L, 3000L)) }
                apply()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean(KEY_AUTO_ENABLED, true)
        if (!isEnabled) return

        val pkgName = event.packageName?.toString() ?: return
        if (pkgName !in targetPackages) return

        val now = System.currentTimeMillis()
        val cooldownMs = prefs.getLong(KEY_COOLDOWN_MS, 600L)
        if (now - lastActionTime < cooldownMs) return

        val rootNode = rootInActiveWindow ?: return
        val screenTexts = mutableListOf<String>()
        collectScreenTexts(rootNode, screenTexts)
        val combinedText = screenTexts.joinToString(" | ")

        if (combinedText.isBlank()) return

        val hasRideSignal = combinedText.contains("LKR", ignoreCase = true) ||
            combinedText.contains("Rs", ignoreCase = true) ||
            combinedText.contains("min", ignoreCase = true) ||
            combinedText.contains("km", ignoreCase = true)

        if (!hasRideSignal) return

        val acceptNode = findAcceptButtonNode(rootNode) ?: return
        val bounds = Rect()
        acceptNode.getBoundsInScreen(bounds)
        if (bounds.isEmpty) return

        lastActionTime = now

        val baseDelay = prefs.getLong(KEY_BASE_DELAY_MS, 35L)
        val jitter = prefs.getLong(KEY_JITTER_MS, 20L)
        val finalDelay = (baseDelay + Random.nextLong(0L, jitter + 1L)).coerceAtLeast(10L)

        val offsetRange = prefs.getInt(KEY_OFFSET_PX, 8)
        val dx = Random.nextInt(-offsetRange, offsetRange + 1)
        val dy = Random.nextInt(-offsetRange, offsetRange + 1)

        val targetX = (bounds.centerX() + dx).toFloat().coerceIn(1f, 2000f)
        val targetY = (bounds.centerY() + dy).toFloat().coerceIn(1f, 3500f)
        val touchDuration = Random.nextLong(45L, 95L)

        handler.postDelayed({
            performHumanTap(targetX, targetY, touchDuration)
        }, finalDelay)
    }

    private fun collectScreenTexts(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        node ?: return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            collectScreenTexts(node.getChild(i), out)
        }
    }

    private fun findAcceptButtonNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        node ?: return null
        val label = ((node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")).lowercase()
        if (node.isClickable && acceptKeywords.any { label.contains(it) }) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findAcceptButtonNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun performHumanTap(x: Float, y: Float, durationMs: Long) {
        val path = Path().apply {
            moveTo(x, y)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
    }

    override fun onInterrupt() {
        handler.removeCallbacksAndMessages(null)
    }
}

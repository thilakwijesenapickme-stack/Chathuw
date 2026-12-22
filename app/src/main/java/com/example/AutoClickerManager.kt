package com.example

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.random.Random

data class AutoClickSlot(
    val slotId: Int,
    val name: String = "Click $slotId",
    val enabled: Boolean = false,
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val durationMs: Long = 10L,
    val spreadPx: Int = 12,
    val delayMs: Long = 10L
)

class AutoClickerStore(context: Context) {
    private val prefs = context.getSharedPreferences("chatuw_auto_clicker_5_slots", Context.MODE_PRIVATE)
    private val keySlots = "slots_json"

    fun loadSlots(): List<AutoClickSlot> {
        val raw = prefs.getString(keySlots, null) ?: return defaultFiveSlots()
        return try {
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optInt("slotId", i + 1).coerceIn(1, 5)
                AutoClickSlot(
                    slotId = id,
                    name = obj.optString("name", "Click $id"),
                    enabled = obj.optBoolean("enabled", false),
                    normX = obj.optDouble("normX", 0.5).toFloat().coerceIn(0f, 1f),
                    normY = obj.optDouble("normY", 0.5).toFloat().coerceIn(0f, 1f),
                    durationMs = obj.optLong("durationMs", 10L).coerceAtLeast(10L),
                    spreadPx = obj.optInt("spreadPx", 12).coerceAtLeast(0),
                    delayMs = obj.optLong("delayMs", 10L).coerceAtLeast(10L)
                )
            }
            (1..5).map { id ->
                parsed.find { it.slotId == id } ?: AutoClickSlot(slotId = id)
            }
        } catch (_: Exception) {
            defaultFiveSlots()
        }
    }

    fun saveSlots(slots: List<AutoClickSlot>) {
        val normalized = (1..5).map { id ->
            slots.find { it.slotId == id } ?: AutoClickSlot(slotId = id)
        }
        val arr = JSONArray()
        normalized.forEach { slot ->
            arr.put(
                JSONObject().apply {
                    put("slotId", slot.slotId)
                    put("name", slot.name)
                    put("enabled", slot.enabled)
                    put("normX", slot.normX.toDouble())
                    put("normY", slot.normY.toDouble())
                    put("durationMs", slot.durationMs.coerceAtLeast(10L))
                    put("spreadPx", slot.spreadPx.coerceAtLeast(0))
                    put("delayMs", slot.delayMs.coerceAtLeast(10L))
                }
            )
        }
        prefs.edit().putString(keySlots, arr.toString()).apply()
    }

    fun updateSlot(updated: AutoClickSlot): List<AutoClickSlot> {
        val sanitized = updated.copy(
            slotId = updated.slotId.coerceIn(1, 5),
            durationMs = updated.durationMs.coerceAtLeast(10L),
            spreadPx = updated.spreadPx.coerceAtLeast(0),
            delayMs = updated.delayMs.coerceAtLeast(10L)
        )
        val current = loadSlots().map { if (it.slotId == sanitized.slotId) sanitized else it }
        saveSlots(current)
        return current
    }

    private fun defaultFiveSlots(): List<AutoClickSlot> =
        (1..5).map { id -> AutoClickSlot(slotId = id, name = "Click $id") }
}

fun AccessibilityService.performAutoClick(
    slot: AutoClickSlot,
    screenWidth: Int,
    screenHeight: Int,
    onResult: (Boolean) -> Unit = {}
) {
    if (!slot.enabled || screenWidth <= 0 || screenHeight <= 0) {
        onResult(false)
        return
    }

    val offsetX = if (slot.spreadPx > 0) Random.nextInt(-slot.spreadPx, slot.spreadPx + 1) else 0
    val offsetY = if (slot.spreadPx > 0) Random.nextInt(-slot.spreadPx, slot.spreadPx + 1) else 0

    val targetX = ((slot.normX * screenWidth) + offsetX).roundToInt().coerceIn(0, screenWidth - 1).toFloat()
    val targetY = ((slot.normY * screenHeight) + offsetY).roundToInt().coerceIn(0, screenHeight - 1).toFloat()

    val clickPath = Path().apply {
        moveTo(targetX, targetY)
    }

    val stroke = GestureDescription.StrokeDescription(
        clickPath,
        0L,
        slot.durationMs.coerceAtLeast(10L)
    )

    val gesture = GestureDescription.Builder()
        .addStroke(stroke)
        .build()

    dispatchGesture(
        gesture,
        object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                onResult(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                onResult(false)
            }
        },
        null
    )
}

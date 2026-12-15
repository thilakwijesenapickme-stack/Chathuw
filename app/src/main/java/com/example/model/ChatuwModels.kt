package com.example.model

import com.example.ui.theme.ThemePreference
import java.util.UUID

enum class ConditionType(val displayName: String) {
    EXACT_TEXT("Exact Text"),
    PRICE_RANGE("Price Range"),
    IMAGE_SIMILARITY("Image Similarity"),
    SCREEN_REGION("Screen Region"),
    SCHEDULED_TIME("Scheduled Time")
}

enum class LogicOperator(val symbol: String) {
    AND("AND"),
    OR("OR")
}

enum class TextMatchMode(val label: String) {
    EXACT_FULL("Exact Full"),
    EXACT_PHRASE("Exact Phrase"),
    EXACT_TOKEN("Whole Word")
}

data class NormalizedRegion(
    val left: Float = 0.12f,
    val top: Float = 0.22f,
    val right: Float = 0.88f,
    val bottom: Float = 0.62f
) {
    val width: Float get() = (right - left).coerceAtLeast(0.05f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.05f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun clamped(): NormalizedRegion {
        val l = left.coerceIn(0f, 0.90f)
        val t = top.coerceIn(0f, 0.90f)
        val r = right.coerceIn((l + 0.10f).coerceAtMost(1f), 1f)
        val b = bottom.coerceIn((t + 0.10f).coerceAtMost(1f), 1f)
        return NormalizedRegion(l, t, r, b)
    }
}

enum class SampleImagePreset(val key: String, val label: String) {
    DISPATCH_ROUTE("preset_dispatch_route", "Sample Dispatch Card"),
    RECEIPT_ALT("preset_receipt_alt", "Sample Receipt (Alt)")
}

data class ConditionNode(
    val id: String = UUID.randomUUID().toString(),
    val type: ConditionType,
    val label: String,
    val enabled: Boolean = true,
    val required: Boolean = true,
    /** Operator joining the previous enabled condition with this one */
    val joinOperator: LogicOperator = LogicOperator.AND,
    // Exact Text settings
    val targetText: String = "",
    val caseSensitive: Boolean = false,
    val textMatchMode: TextMatchMode = TextMatchMode.EXACT_PHRASE,
    // Price Range settings
    val minPrice: Double = 850.0,
    val maxPrice: Double = 4500.0,
    val currencySymbol: String = "LKR",
    // Image Similarity settings
    val referenceImageUri: String? = null,
    val referencePreset: SampleImagePreset = SampleImagePreset.DISPATCH_ROUTE,
    val similarityThreshold: Float = 82f,
    val cropImageToRegion: Boolean = true,
    // Screen Region settings
    val targetRegion: NormalizedRegion = NormalizedRegion(),
    val minRegionOverlapPercent: Float = 55f,
    // Scheduled Time settings
    val startHour: Int = 6,
    val startMinute: Int = 0,
    val endHour: Int = 23,
    val endMinute: Int = 30,
    /** 1 = Mon .. 7 = Sun */
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

enum class ActionStepType(val label: String) {
    CUSTOM_SWIPE("Custom Swipe"),
    CUSTOM_TAP("Custom Tap"),
    WAIT_DELAY("Wait / Delay"),
    HAPTIC_ALERT("Alert & Prompt")
}

data class ActionStep(
    val id: String = UUID.randomUUID().toString(),
    val type: ActionStepType,
    val label: String,
    val startX: Float = 0.20f,
    val startY: Float = 0.78f,
    val endX: Float = 0.82f,
    val endY: Float = 0.78f,
    val durationMs: Int = 420,
    val enabled: Boolean = true
)

data class MatchingRule(
    val id: Long = 0L,
    val name: String,
    val description: String,
    val isActive: Boolean = true,
    val conditions: List<ConditionNode>,
    val actions: List<ActionStep>,
    val updatedAt: Long = System.currentTimeMillis()
)

data class EngineSettings(
    val id: Int = 1,
    val minConfidenceThreshold: Float = 85f,
    val cooldownSeconds: Int = 15,
    val duplicateWindowSeconds: Int = 60,
    val defaultCurrency: String = "LKR",
    val hapticOnMatch: Boolean = true,
    val explicitAuthRequired: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.DARK
)

data class LiveTestInput(
    val candidateText: String = "Colombo Airport Express • Fare LKR 2,450 • Priority Pickup",
    val overridePriceText: String = "",
    val candidateImageUri: String? = null,
    val candidateImagePreset: SampleImagePreset = SampleImagePreset.DISPATCH_ROUTE,
    val candidateRegion: NormalizedRegion = NormalizedRegion(0.14f, 0.24f, 0.86f, 0.60f),
    val targetScreenValid: Boolean = true,
    val useRealClock: Boolean = true,
    val simulatedHour: Int = 14,
    val simulatedMinute: Int = 30,
    val simulatedDayOfWeek: Int = 3
)

data class ConditionEvalResult(
    val nodeId: String,
    val type: ConditionType,
    val label: String,
    val enabled: Boolean,
    val required: Boolean,
    val joinOperator: LogicOperator,
    val passed: Boolean,
    val confidencePercent: Float,
    val detail: String
)

enum class SafetyGateType(val label: String) {
    EMERGENCY_STOP("Emergency Stop Clear"),
    RECOGNITION_CONFIDENCE("Confidence Threshold"),
    DUPLICATE_TRIGGER("Duplicate Trigger Guard"),
    TARGET_SCREEN_VALID("Target Screen Valid"),
    COOLDOWN_PERIOD("Cooldown Period Clear")
}

data class SafetyGateResult(
    val gate: SafetyGateType,
    val passed: Boolean,
    val detail: String
)

enum class EvaluationVerdict(val label: String) {
    READY_FOR_USER_AUTH("Awaiting Authorization"),
    AUTHORIZED_PREVIEW("Authorized & Previewed"),
    DECLINED_BY_USER("Declined by User"),
    CONDITION_FAILED("Condition Failed"),
    SAFETY_BLOCKED("Safety Gate Blocked"),
    EMERGENCY_STOPPED("Emergency Stopped")
}

data class EvaluationReport(
    val id: String = UUID.randomUUID().toString(),
    val ruleId: Long,
    val ruleName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val conditionResults: List<ConditionEvalResult>,
    val expressionSummary: String,
    val allConditionsPassed: Boolean,
    val compositeConfidence: Float,
    val safetyGates: List<SafetyGateResult>,
    val allSafetyGatesPassed: Boolean,
    val triggerFingerprint: String,
    val verdict: EvaluationVerdict,
    val reason: String,
    val actionCount: Int
)

data class ExecutionLogEntry(
    val id: Long = 0L,
    val ruleId: Long,
    val ruleName: String,
    val timestamp: Long,
    val verdict: EvaluationVerdict,
    val compositeConfidence: Float,
    val expressionSummary: String,
    val reason: String,
    val conditionBreakdown: List<ConditionEvalResult>,
    val safetyBreakdown: List<SafetyGateResult>,
    val executedActionsSummary: String
)

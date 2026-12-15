package com.example.engine

import com.example.model.ConditionEvalResult
import com.example.model.ConditionNode
import com.example.model.ConditionType
import com.example.model.EngineSettings
import com.example.model.EvaluationReport
import com.example.model.EvaluationVerdict
import com.example.model.LiveTestInput
import com.example.model.LogicOperator
import com.example.model.MatchingRule
import com.example.model.NormalizedRegion
import com.example.model.SafetyGateResult
import com.example.model.SafetyGateType
import com.example.model.TextMatchMode
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ChatuwRecognitionEngine(
    private val imageComparator: ImageComparator
) {
    private val recentFingerprints = mutableMapOf<String, Long>()
    private var lastAuthorizedExecutionMs: Long = 0L

    fun recordAuthorizedExecution(fingerprint: String, timestampMs: Long = System.currentTimeMillis()) {
        recentFingerprints[fingerprint] = timestampMs
        lastAuthorizedExecutionMs = timestampMs
    }

    fun clearDuplicateAndCooldownState() {
        recentFingerprints.clear()
        lastAuthorizedExecutionMs = 0L
    }

    fun remainingCooldownSeconds(settings: EngineSettings, nowMs: Long = System.currentTimeMillis()): Int {
        if (lastAuthorizedExecutionMs <= 0L || settings.cooldownSeconds <= 0) return 0
        val elapsedSec = (nowMs - lastAuthorizedExecutionMs) / 1000L
        return (settings.cooldownSeconds - elapsedSec).coerceAtLeast(0L).toInt()
    }

    fun evaluate(
        rule: MatchingRule,
        input: LiveTestInput,
        settings: EngineSettings,
        isEmergencyStopped: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): EvaluationReport {
        val activeRegionCondition = rule.conditions.firstOrNull {
            it.enabled && it.type == ConditionType.SCREEN_REGION
        }

        var imageFingerprint = input.candidateImageUri ?: input.candidateImagePreset.key

        val evalResults = rule.conditions.map { node ->
            if (!node.enabled) {
                ConditionEvalResult(
                    nodeId = node.id,
                    type = node.type,
                    label = node.label,
                    enabled = false,
                    required = node.required,
                    joinOperator = node.joinOperator,
                    passed = true,
                    confidencePercent = 100f,
                    detail = "Bypassed (condition disabled)"
                )
            } else {
                when (node.type) {
                    ConditionType.EXACT_TEXT -> evaluateTextCondition(node, input)
                    ConditionType.PRICE_RANGE -> evaluatePriceCondition(node, input)
                    ConditionType.IMAGE_SIMILARITY -> {
                        val crop = if (node.cropImageToRegion) {
                            activeRegionCondition?.targetRegion ?: node.targetRegion
                        } else null
                        val cmp = imageComparator.compare(
                            referenceUri = node.referenceImageUri,
                            referencePreset = node.referencePreset,
                            candidateUri = input.candidateImageUri,
                            candidatePreset = input.candidateImagePreset,
                            cropRegion = crop
                        )
                        imageFingerprint = cmp.candidateFingerprint
                        val passed = cmp.similarityPercent >= node.similarityThreshold
                        ConditionEvalResult(
                            nodeId = node.id,
                            type = node.type,
                            label = node.label,
                            enabled = true,
                            required = node.required,
                            joinOperator = node.joinOperator,
                            passed = passed,
                            confidencePercent = cmp.similarityPercent,
                            detail = "${cmp.detail} (Req ≥ ${node.similarityThreshold.toInt()}%)"
                        )
                    }
                    ConditionType.SCREEN_REGION -> evaluateScreenRegionCondition(node, input)
                    ConditionType.SCHEDULED_TIME -> evaluateScheduledTimeCondition(node, input, nowMs)
                }
            }
        }

        val enabledResults = evalResults.filter { it.enabled }
        val (logicPassed, expressionSummary) = evaluateBooleanExpression(enabledResults)
        val failedRequired = enabledResults.filter { it.required && !it.passed }
        val allConditionsPassed = enabledResults.isNotEmpty() && logicPassed && failedRequired.isEmpty()

        val compositeConfidence = if (enabledResults.isEmpty()) {
            0f
        } else {
            enabledResults.map { it.confidencePercent }.average().toFloat()
        }

        val fingerprint = computeFingerprint(
            ruleId = rule.id,
            text = input.candidateText.trim(),
            priceText = input.overridePriceText.trim(),
            imageHash = imageFingerprint,
            region = input.candidateRegion
        )

        // Pre-execution safety gates
        pruneExpiredFingerprints(settings.duplicateWindowSeconds, nowMs)
        val lastSeenDup = recentFingerprints[fingerprint]
        val isDuplicate = lastSeenDup != null &&
            ((nowMs - lastSeenDup) < settings.duplicateWindowSeconds * 1000L)
        val remainingCooldown = remainingCooldownSeconds(settings, nowMs)

        val safetyGates = listOf(
            SafetyGateResult(
                gate = SafetyGateType.EMERGENCY_STOP,
                passed = !isEmergencyStopped,
                detail = if (isEmergencyStopped) "Emergency Stop is ENGAGED" else "Engine armed"
            ),
            SafetyGateResult(
                gate = SafetyGateType.RECOGNITION_CONFIDENCE,
                passed = compositeConfidence >= settings.minConfidenceThreshold,
                detail = String.format(
                    Locale.US,
                    "%.1f%% (Min %.0f%%)",
                    compositeConfidence,
                    settings.minConfidenceThreshold
                )
            ),
            SafetyGateResult(
                gate = SafetyGateType.DUPLICATE_TRIGGER,
                passed = !isDuplicate,
                detail = if (isDuplicate) {
                    val ago = ((nowMs - (lastSeenDup ?: nowMs)) / 1000L).coerceAtLeast(0L)
                    "Duplicate payload seen ${ago}s ago (Window ${settings.duplicateWindowSeconds}s)"
                } else {
                    "Unique trigger #${fingerprint.take(8)}"
                }
            ),
            SafetyGateResult(
                gate = SafetyGateType.TARGET_SCREEN_VALID,
                passed = input.targetScreenValid,
                detail = if (input.targetScreenValid) "Target screen verified active" else "Target screen stale or dismissed"
            ),
            SafetyGateResult(
                gate = SafetyGateType.COOLDOWN_PERIOD,
                passed = remainingCooldown == 0,
                detail = if (remainingCooldown == 0) {
                    "Ready (${settings.cooldownSeconds}s cooldown clear)"
                } else {
                    "Cooldown active: ${remainingCooldown}s remaining"
                }
            )
        )

        val allSafetyPassed = safetyGates.all { it.passed }

        val (verdict, reason) = when {
            isEmergencyStopped -> EvaluationVerdict.EMERGENCY_STOPPED to
                "Execution halted: Emergency Stop is active."
            enabledResults.isEmpty() -> EvaluationVerdict.CONDITION_FAILED to
                "No enabled conditions configured on this rule."
            !allConditionsPassed -> {
                val failedNames = (if (failedRequired.isNotEmpty()) failedRequired else enabledResults.filter { !it.passed })
                    .joinToString(", ") { it.label }
                EvaluationVerdict.CONDITION_FAILED to
                    "Blocked: required or composite condition failed ($failedNames)."
            }
            !allSafetyPassed -> {
                val blockedGate = safetyGates.first { !it.passed }
                EvaluationVerdict.SAFETY_BLOCKED to
                    "Safety gate blocked execution: ${blockedGate.gate.label} — ${blockedGate.detail}"
            }
            else -> EvaluationVerdict.READY_FOR_USER_AUTH to
                "All conditions & safety gates passed (${String.format(Locale.US, "%.1f%%", compositeConfidence)}). Explicit user authorization required before action preview."
        }

        return EvaluationReport(
            ruleId = rule.id,
            ruleName = rule.name,
            timestamp = nowMs,
            conditionResults = evalResults,
            expressionSummary = expressionSummary,
            allConditionsPassed = allConditionsPassed,
            compositeConfidence = compositeConfidence,
            safetyGates = safetyGates,
            allSafetyGatesPassed = allSafetyPassed,
            triggerFingerprint = fingerprint,
            verdict = verdict,
            reason = reason,
            actionCount = rule.actions.count { it.enabled }
        )
    }

    internal fun evaluateTextCondition(node: ConditionNode, input: LiveTestInput): ConditionEvalResult {
        val target = node.targetText.trim()
        val candidate = input.candidateText.trim()
        if (target.isEmpty()) {
            return ConditionEvalResult(
                nodeId = node.id,
                type = node.type,
                label = node.label,
                enabled = true,
                required = node.required,
                joinOperator = node.joinOperator,
                passed = false,
                confidencePercent = 0f,
                detail = "No target text configured"
            )
        }

        val cmpTarget = if (node.caseSensitive) target else target.lowercase(Locale.US)
        val cmpCandidate = if (node.caseSensitive) candidate else candidate.lowercase(Locale.US)

        val passed = when (node.textMatchMode) {
            TextMatchMode.EXACT_FULL -> cmpCandidate == cmpTarget
            TextMatchMode.EXACT_PHRASE -> cmpCandidate.contains(cmpTarget)
            TextMatchMode.EXACT_TOKEN -> {
                val escaped = Regex.escape(cmpTarget)
                Regex("(?<![A-Za-z0-9])$escaped(?![A-Za-z0-9])").containsMatchIn(cmpCandidate)
            }
        }

        val confidence = if (passed) {
            100f
        } else {
            bestSubstringSimilarity(cmpTarget, cmpCandidate) * 100f
        }

        val modeTag = node.textMatchMode.label
        val detail = if (passed) {
            "Matched \"$target\" ($modeTag)"
        } else {
            String.format(Locale.US, "Missing \"$target\" ($modeTag • closest %.0f%%)", confidence)
        }

        return ConditionEvalResult(
            nodeId = node.id,
            type = node.type,
            label = node.label,
            enabled = true,
            required = node.required,
            joinOperator = node.joinOperator,
            passed = passed,
            confidencePercent = confidence,
            detail = detail
        )
    }

    internal fun evaluatePriceCondition(node: ConditionNode, input: LiveTestInput): ConditionEvalResult {
        val sourceText = input.overridePriceText.ifBlank { input.candidateText }
        val extracted = extractPrices(sourceText)
        val minP = min(node.minPrice, node.maxPrice)
        val maxP = max(node.minPrice, node.maxPrice)

        if (extracted.isEmpty()) {
            return ConditionEvalResult(
                nodeId = node.id,
                type = node.type,
                label = node.label,
                enabled = true,
                required = node.required,
                joinOperator = node.joinOperator,
                passed = false,
                confidencePercent = 0f,
                detail = "No numeric price found in scanned text"
            )
        }

        val inRangePrice = extracted.firstOrNull { it in minP..maxP }
        val chosen = inRangePrice ?: extracted.minBy { price ->
            when {
                price < minP -> minP - price
                price > maxP -> price - maxP
                else -> 0.0
            }
        }

        val passed = inRangePrice != null
        val confidence = if (passed) {
            98.5f
        } else {
            val distance = if (chosen < minP) minP - chosen else chosen - maxP
            val scale = max(maxP, 1.0)
            ((1.0 - (distance / scale)).coerceIn(0.0, 0.85) * 100.0).toFloat()
        }

        val detail = if (passed) {
            String.format(
                Locale.US,
                "Detected %s %,.0f within %,.0f–%,.0f",
                node.currencySymbol,
                chosen,
                minP,
                maxP
            )
        } else {
            String.format(
                Locale.US,
                "Detected %s %,.0f outside %,.0f–%,.0f",
                node.currencySymbol,
                chosen,
                minP,
                maxP
            )
        }

        return ConditionEvalResult(
            nodeId = node.id,
            type = node.type,
            label = node.label,
            enabled = true,
            required = node.required,
            joinOperator = node.joinOperator,
            passed = passed,
            confidencePercent = confidence,
            detail = detail
        )
    }

    internal fun evaluateScreenRegionCondition(node: ConditionNode, input: LiveTestInput): ConditionEvalResult {
        val target = node.targetRegion.clamped()
        val candidate = input.candidateRegion.clamped()

        val interLeft = max(target.left, candidate.left)
        val interTop = max(target.top, candidate.top)
        val interRight = min(target.right, candidate.right)
        val interBottom = min(target.bottom, candidate.bottom)

        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        val targetArea = target.width * target.height
        val candArea = candidate.width * candidate.height
        val unionArea = (targetArea + candArea - interArea).coerceAtLeast(1e-5f)

        val iou = (interArea / unionArea) * 100f
        val containment = (interArea / candArea.coerceAtLeast(1e-5f)) * 100f
        val overlapScore = (iou * 0.55f + containment * 0.45f).coerceIn(0f, 100f)
        val passed = overlapScore >= node.minRegionOverlapPercent

        val detail = String.format(
            Locale.US,
            "Overlap %.1f%% (IoU %.0f%% • Req ≥ %.0f%%) [%.2f,%.2f→%.2f,%.2f]",
            overlapScore,
            iou,
            node.minRegionOverlapPercent,
            target.left,
            target.top,
            target.right,
            target.bottom
        )

        return ConditionEvalResult(
            nodeId = node.id,
            type = node.type,
            label = node.label,
            enabled = true,
            required = node.required,
            joinOperator = node.joinOperator,
            passed = passed,
            confidencePercent = overlapScore,
            detail = detail
        )
    }

    internal fun evaluateScheduledTimeCondition(
        node: ConditionNode,
        input: LiveTestInput,
        nowMs: Long
    ): ConditionEvalResult {
        val hour: Int
        val minute: Int
        val dayOfWeek: Int
        if (input.useRealClock) {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            hour = cal.get(Calendar.HOUR_OF_DAY)
            minute = cal.get(Calendar.MINUTE)
            val calDay = cal.get(Calendar.DAY_OF_WEEK)
            dayOfWeek = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
        } else {
            hour = input.simulatedHour.coerceIn(0, 23)
            minute = input.simulatedMinute.coerceIn(0, 59)
            dayOfWeek = input.simulatedDayOfWeek.coerceIn(1, 7)
        }

        val currentMinutes = hour * 60 + minute
        val startMinutes = node.startHour * 60 + node.startMinute
        val endMinutes = node.endHour * 60 + node.endMinute

        val inTimeRange = if (startMinutes <= endMinutes) {
            currentMinutes in startMinutes..endMinutes
        } else {
            // Overnight schedule (e.g. 22:00 -> 04:00)
            currentMinutes >= startMinutes || currentMinutes <= endMinutes
        }
        val dayAllowed = node.activeDays.contains(dayOfWeek)
        val passed = inTimeRange && dayAllowed

        val currentLabel = String.format(Locale.US, "%02d:%02d", hour, minute)
        val windowLabel = String.format(
            Locale.US,
            "%02d:%02d–%02d:%02d",
            node.startHour,
            node.startMinute,
            node.endHour,
            node.endMinute
        )
        val clockSource = if (input.useRealClock) "Live" else "Test"
        val detail = when {
            passed -> "$clockSource $currentLabel inside $windowLabel"
            !dayAllowed -> "$clockSource $currentLabel — day excluded from schedule"
            else -> "$clockSource $currentLabel outside $windowLabel"
        }

        return ConditionEvalResult(
            nodeId = node.id,
            type = node.type,
            label = node.label,
            enabled = true,
            required = node.required,
            joinOperator = node.joinOperator,
            passed = passed,
            confidencePercent = if (passed) 100f else 0f,
            detail = detail
        )
    }

    /**
     * Evaluates chained AND / OR nodes with standard boolean precedence (AND binds tighter than OR).
     */
    internal fun evaluateBooleanExpression(results: List<ConditionEvalResult>): Pair<Boolean, String> {
        if (results.isEmpty()) return false to "EMPTY"

        val orGroups = mutableListOf<MutableList<ConditionEvalResult>>()
        var currentAndGroup = mutableListOf(results.first())
        for (i in 1 until results.size) {
            val item = results[i]
            if (item.joinOperator == LogicOperator.OR) {
                orGroups.add(currentAndGroup)
                currentAndGroup = mutableListOf(item)
            } else {
                currentAndGroup.add(item)
            }
        }
        orGroups.add(currentAndGroup)

        val finalBool = orGroups.any { group -> group.all { it.passed } }
        val summary = buildString {
            results.forEachIndexed { index, r ->
                if (index > 0) append(" ${r.joinOperator.symbol} ")
                val shortType = when (r.type) {
                    ConditionType.EXACT_TEXT -> "TEXT"
                    ConditionType.PRICE_RANGE -> "PRICE"
                    ConditionType.IMAGE_SIMILARITY -> "IMG"
                    ConditionType.SCREEN_REGION -> "REGION"
                    ConditionType.SCHEDULED_TIME -> "TIME"
                }
                append("$shortType[${if (r.passed) "T" else "F"}]")
            }
            append(" ⇒ ${if (finalBool) "TRUE" else "FALSE"}")
        }
        return finalBool to summary
    }

    fun extractPrices(raw: String): List<Double> {
        val regex = Regex("""(?:LKR|Rs\.?|\$|€|£)?\s*([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        return regex.findAll(raw).mapNotNull { match ->
            match.groupValues[1].replace(",", "").toDoubleOrNull()
        }.toList()
    }

    private fun bestSubstringSimilarity(target: String, candidate: String): Float {
        if (target.isEmpty() || candidate.isEmpty()) return 0f
        if (candidate.contains(target)) return 1f
        if (candidate.length <= target.length) {
            val dist = levenshtein(target, candidate)
            return (1f - dist.toFloat() / max(target.length, candidate.length)).coerceIn(0f, 1f)
        }
        var best = 0f
        val window = target.length
        for (i in 0..(candidate.length - window)) {
            val sub = candidate.substring(i, i + window)
            val dist = levenshtein(target, sub)
            val sim = (1f - dist.toFloat() / window).coerceIn(0f, 1f)
            if (sim > best) best = sim
        }
        return best
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    private fun pruneExpiredFingerprints(windowSec: Int, nowMs: Long) {
        val expiryMs = windowSec * 1000L
        val iter = recentFingerprints.entries.iterator()
        while (iter.hasNext()) {
            if (nowMs - iter.next().value >= expiryMs) iter.remove()
        }
    }

    private fun computeFingerprint(
        ruleId: Long,
        text: String,
        priceText: String,
        imageHash: String,
        region: NormalizedRegion
    ): String {
        val payload = "$ruleId|$text|$priceText|$imageHash|${(region.left * 100).toInt()},${(region.top * 100).toInt()},${(region.right * 100).toInt()},${(region.bottom * 100).toInt()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

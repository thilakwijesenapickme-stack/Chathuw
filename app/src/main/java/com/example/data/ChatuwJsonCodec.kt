package com.example.data

import com.example.model.ActionStep
import com.example.model.ActionStepType
import com.example.model.ConditionEvalResult
import com.example.model.ConditionNode
import com.example.model.ConditionType
import com.example.model.LogicOperator
import com.example.model.NormalizedRegion
import com.example.model.SafetyGateResult
import com.example.model.SafetyGateType
import com.example.model.SampleImagePreset
import com.example.model.TextMatchMode
import org.json.JSONArray
import org.json.JSONObject

object ChatuwJsonCodec {

    fun encodeConditions(conditions: List<ConditionNode>): String {
        val arr = JSONArray()
        conditions.forEach { c ->
            val obj = JSONObject().apply {
                put("id", c.id)
                put("type", c.type.name)
                put("label", c.label)
                put("enabled", c.enabled)
                put("required", c.required)
                put("joinOperator", c.joinOperator.name)
                put("targetText", c.targetText)
                put("caseSensitive", c.caseSensitive)
                put("textMatchMode", c.textMatchMode.name)
                put("minPrice", c.minPrice)
                put("maxPrice", c.maxPrice)
                put("currencySymbol", c.currencySymbol)
                put("referenceImageUri", c.referenceImageUri ?: JSONObject.NULL)
                put("referencePreset", c.referencePreset.name)
                put("similarityThreshold", c.similarityThreshold.toDouble())
                put("cropImageToRegion", c.cropImageToRegion)
                put("regionLeft", c.targetRegion.left.toDouble())
                put("regionTop", c.targetRegion.top.toDouble())
                put("regionRight", c.targetRegion.right.toDouble())
                put("regionBottom", c.targetRegion.bottom.toDouble())
                put("minRegionOverlapPercent", c.minRegionOverlapPercent.toDouble())
                put("startHour", c.startHour)
                put("startMinute", c.startMinute)
                put("endHour", c.endHour)
                put("endMinute", c.endMinute)
                put("activeDays", JSONArray(c.activeDays.toList()))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeConditions(json: String): List<ConditionNode> {
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val daysArr = obj.optJSONArray("activeDays")
                val days = if (daysArr != null) {
                    (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet()
                } else {
                    setOf(1, 2, 3, 4, 5, 6, 7)
                }
                val uri = if (obj.isNull("referenceImageUri")) null else obj.optString("referenceImageUri").ifBlank { null }
                ConditionNode(
                    id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                    type = enumValueOrDefault(obj.optString("type"), ConditionType.EXACT_TEXT),
                    label = obj.optString("label", "Condition"),
                    enabled = obj.optBoolean("enabled", true),
                    required = obj.optBoolean("required", true),
                    joinOperator = enumValueOrDefault(obj.optString("joinOperator"), LogicOperator.AND),
                    targetText = obj.optString("targetText", ""),
                    caseSensitive = obj.optBoolean("caseSensitive", false),
                    textMatchMode = enumValueOrDefault(obj.optString("textMatchMode"), TextMatchMode.EXACT_PHRASE),
                    minPrice = obj.optDouble("minPrice", 850.0),
                    maxPrice = obj.optDouble("maxPrice", 4500.0),
                    currencySymbol = obj.optString("currencySymbol", "LKR"),
                    referenceImageUri = uri,
                    referencePreset = enumValueOrDefault(obj.optString("referencePreset"), SampleImagePreset.DISPATCH_ROUTE),
                    similarityThreshold = obj.optDouble("similarityThreshold", 82.0).toFloat(),
                    cropImageToRegion = obj.optBoolean("cropImageToRegion", true),
                    targetRegion = NormalizedRegion(
                        left = obj.optDouble("regionLeft", 0.12).toFloat(),
                        top = obj.optDouble("regionTop", 0.22).toFloat(),
                        right = obj.optDouble("regionRight", 0.88).toFloat(),
                        bottom = obj.optDouble("regionBottom", 0.62).toFloat()
                    ).clamped(),
                    minRegionOverlapPercent = obj.optDouble("minRegionOverlapPercent", 55.0).toFloat(),
                    startHour = obj.optInt("startHour", 6),
                    startMinute = obj.optInt("startMinute", 0),
                    endHour = obj.optInt("endHour", 23),
                    endMinute = obj.optInt("endMinute", 30),
                    activeDays = days
                )
            }
        }.getOrElse { emptyList() }
    }

    fun encodeActions(actions: List<ActionStep>): String {
        val arr = JSONArray()
        actions.forEach { a ->
            val obj = JSONObject().apply {
                put("id", a.id)
                put("type", a.type.name)
                put("label", a.label)
                put("startX", a.startX.toDouble())
                put("startY", a.startY.toDouble())
                put("endX", a.endX.toDouble())
                put("endY", a.endY.toDouble())
                put("durationMs", a.durationMs)
                put("enabled", a.enabled)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeActions(json: String): List<ActionStep> {
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                ActionStep(
                    id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                    type = enumValueOrDefault(obj.optString("type"), ActionStepType.CUSTOM_SWIPE),
                    label = obj.optString("label", "Custom Action"),
                    startX = obj.optDouble("startX", 0.20).toFloat(),
                    startY = obj.optDouble("startY", 0.78).toFloat(),
                    endX = obj.optDouble("endX", 0.82).toFloat(),
                    endY = obj.optDouble("endY", 0.78).toFloat(),
                    durationMs = obj.optInt("durationMs", 420),
                    enabled = obj.optBoolean("enabled", true)
                )
            }
        }.getOrElse { emptyList() }
    }

    fun encodeConditionResults(results: List<ConditionEvalResult>): String {
        val arr = JSONArray()
        results.forEach { r ->
            arr.put(JSONObject().apply {
                put("nodeId", r.nodeId)
                put("type", r.type.name)
                put("label", r.label)
                put("enabled", r.enabled)
                put("required", r.required)
                put("joinOperator", r.joinOperator.name)
                put("passed", r.passed)
                put("confidencePercent", r.confidencePercent.toDouble())
                put("detail", r.detail)
            })
        }
        return arr.toString()
    }

    fun decodeConditionResults(json: String): List<ConditionEvalResult> {
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                ConditionEvalResult(
                    nodeId = obj.optString("nodeId"),
                    type = enumValueOrDefault(obj.optString("type"), ConditionType.EXACT_TEXT),
                    label = obj.optString("label"),
                    enabled = obj.optBoolean("enabled", true),
                    required = obj.optBoolean("required", true),
                    joinOperator = enumValueOrDefault(obj.optString("joinOperator"), LogicOperator.AND),
                    passed = obj.optBoolean("passed", false),
                    confidencePercent = obj.optDouble("confidencePercent", 0.0).toFloat(),
                    detail = obj.optString("detail")
                )
            }
        }.getOrElse { emptyList() }
    }

    fun encodeSafetyResults(results: List<SafetyGateResult>): String {
        val arr = JSONArray()
        results.forEach { r ->
            arr.put(JSONObject().apply {
                put("gate", r.gate.name)
                put("passed", r.passed)
                put("detail", r.detail)
            })
        }
        return arr.toString()
    }

    fun decodeSafetyResults(json: String): List<SafetyGateResult> {
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                SafetyGateResult(
                    gate = enumValueOrDefault(obj.optString("gate"), SafetyGateType.EMERGENCY_STOP),
                    passed = obj.optBoolean("passed", false),
                    detail = obj.optString("detail")
                )
            }
        }.getOrElse { emptyList() }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String, fallback: T): T {
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}

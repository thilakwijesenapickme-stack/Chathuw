package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatuwDatabase
import com.example.data.ChatuwRepository
import com.example.engine.AndroidImageSimilarityAnalyzer
import com.example.engine.ChatuwRecognitionEngine
import com.example.model.ActionStep
import com.example.model.ActionStepType
import com.example.model.ConditionNode
import com.example.model.ConditionType
import com.example.model.EngineSettings
import com.example.model.EvaluationReport
import com.example.model.EvaluationVerdict
import com.example.model.ExecutionLogEntry
import com.example.model.LiveTestInput
import com.example.model.LogicOperator
import com.example.model.MatchingRule
import com.example.model.NormalizedRegion
import com.example.model.SafetyGateResult
import com.example.model.SafetyGateType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ChatuwTab(val label: String) {
    BUILDER("Builder"),
    LIVE_TEST("Live Test"),
    LOGS("Logs"),
    SETTINGS("Settings")
}

data class ChatuwUiState(
    val selectedTab: ChatuwTab = ChatuwTab.BUILDER,
    val rules: List<MatchingRule> = emptyList(),
    val selectedRuleId: Long? = null,
    val settings: EngineSettings = EngineSettings(),
    val logs: List<ExecutionLogEntry> = emptyList(),
    val isEmergencyStopped: Boolean = false,
    val isLiveMonitorRunning: Boolean = false,
    val cooldownRemainingSec: Int = 0,
    val liveTestInput: LiveTestInput = LiveTestInput(),
    val latestReport: EvaluationReport? = null,
    val pendingAuthorizationReport: EvaluationReport? = null,
    val showActionPreviewDialog: Boolean = false,
    val isEvaluating: Boolean = false,
    val statusBannerMessage: String? = null
) {
    val activeRule: MatchingRule?
        get() = rules.firstOrNull { it.id == selectedRuleId } ?: rules.firstOrNull()
}

class ChatuwViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ChatuwDatabase.getInstance(application)
    private val repository = ChatuwRepository(database.chatuwDao())
    private val engine = ChatuwRecognitionEngine(AndroidImageSimilarityAnalyzer(application))

    private val _selectedTab = MutableStateFlow(ChatuwTab.BUILDER)
    private val _selectedRuleId = MutableStateFlow<Long?>(null)
    private val _isEmergencyStopped = MutableStateFlow(false)
    private val _isLiveMonitorRunning = MutableStateFlow(false)
    private val _cooldownRemainingSec = MutableStateFlow(0)
    private val _liveTestInput = MutableStateFlow(LiveTestInput())
    private val _latestReport = MutableStateFlow<EvaluationReport?>(null)
    private val _pendingAuthReport = MutableStateFlow<EvaluationReport?>(null)
    private val _showActionPreviewDialog = MutableStateFlow(false)
    private val _isEvaluating = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private var liveMonitorJob: Job? = null
    private var cooldownTickerJob: Job? = null

    private val persistedFlow = combine(
        repository.rules,
        repository.settings,
        repository.logs
    ) { rules, settings, logs ->
        Triple(rules, settings, logs)
    }

    private val interactionFlow = combine(
        _selectedTab,
        _selectedRuleId,
        _isEmergencyStopped,
        _isLiveMonitorRunning,
        _cooldownRemainingSec
    ) { tab, ruleId, eStop, monitor, cooldown ->
        InteractionSnapshot(tab, ruleId, eStop, monitor, cooldown)
    }

    private val evaluationFlow = combine(
        _liveTestInput,
        _latestReport,
        _pendingAuthReport,
        _showActionPreviewDialog,
        _isEvaluating
    ) { input, latest, pending, showPreview, evaluating ->
        EvaluationSnapshot(input, latest, pending, showPreview, evaluating)
    }

    val uiState: StateFlow<ChatuwUiState> = combine(
        persistedFlow,
        interactionFlow,
        evaluationFlow,
        _statusBanner
    ) { persisted, inter, eval, banner ->
        val (rules, settings, logs) = persisted
        val resolvedRuleId = inter.selectedRuleId?.takeIf { id -> rules.any { it.id == id } }
            ?: rules.firstOrNull()?.id
        ChatuwUiState(
            selectedTab = inter.tab,
            rules = rules,
            selectedRuleId = resolvedRuleId,
            settings = settings,
            logs = logs,
            isEmergencyStopped = inter.isEmergencyStopped,
            isLiveMonitorRunning = inter.isLiveMonitorRunning,
            cooldownRemainingSec = inter.cooldownRemainingSec,
            liveTestInput = eval.liveTestInput,
            latestReport = eval.latestReport,
            pendingAuthorizationReport = eval.pendingAuthReport,
            showActionPreviewDialog = eval.showActionPreviewDialog,
            isEvaluating = eval.isEvaluating,
            statusBannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatuwUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultSeeded()
        }
        startCooldownTicker()
    }

    private fun startCooldownTicker() {
        cooldownTickerJob?.cancel()
        cooldownTickerJob = viewModelScope.launch {
            while (isActive) {
                val rem = engine.remainingCooldownSeconds(uiState.value.settings)
                if (_cooldownRemainingSec.value != rem) {
                    _cooldownRemainingSec.value = rem
                }
                delay(500L)
            }
        }
    }

    fun selectTab(tab: ChatuwTab) {
        _selectedTab.value = tab
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun selectRule(ruleId: Long) {
        _selectedRuleId.value = ruleId
        _latestReport.value = null
        _pendingAuthReport.value = null
    }

    fun createNewRule(name: String, description: String) {
        viewModelScope.launch {
            val cleanName = name.trim().ifBlank { "Custom Match Rule" }
            val defaultCurrency = uiState.value.settings.defaultCurrency
            val newRule = MatchingRule(
                name = cleanName,
                description = description.trim().ifBlank { "User-configured multi-condition recognition rule." },
                isActive = true,
                conditions = listOf(
                    ConditionNode(
                        type = ConditionType.EXACT_TEXT,
                        label = "Exact Text Match",
                        targetText = "Airport Express"
                    ),
                    ConditionNode(
                        type = ConditionType.PRICE_RANGE,
                        label = "Fare Range",
                        minPrice = 1000.0,
                        maxPrice = 4000.0,
                        currencySymbol = defaultCurrency
                    )
                ),
                actions = listOf(
                    ActionStep(
                        type = ActionStepType.HAPTIC_ALERT,
                        label = "Alert & Request User Approval",
                        durationMs = 200
                    ),
                    ActionStep(
                        type = ActionStepType.CUSTOM_SWIPE,
                        label = "Custom Preview Swipe",
                        startX = 0.20f,
                        startY = 0.80f,
                        endX = 0.82f,
                        endY = 0.80f,
                        durationMs = 400
                    )
                )
            )
            val insertedId = repository.saveRule(newRule)
            _selectedRuleId.value = insertedId
            _statusBanner.value = "Created rule \"$cleanName\""
        }
    }

    fun duplicateActiveRule() {
        val current = uiState.value.activeRule ?: return
        viewModelScope.launch {
            val copy = current.copy(
                id = 0L,
                name = "${current.name} (Copy)",
                updatedAt = System.currentTimeMillis()
            )
            val id = repository.saveRule(copy)
            _selectedRuleId.value = id
            _statusBanner.value = "Duplicated rule profile"
        }
    }

    fun deleteActiveRule() {
        val current = uiState.value.activeRule ?: return
        if (uiState.value.rules.size <= 1) {
            _statusBanner.value = "At least one rule profile must remain active."
            return
        }
        viewModelScope.launch {
            repository.deleteRule(current.id)
            _statusBanner.value = "Deleted \"${current.name}\""
        }
    }

    fun updateRuleMeta(name: String, description: String) {
        val current = uiState.value.activeRule ?: return
        saveRuleInternal(current.copy(name = name, description = description))
    }

    fun addCondition(type: ConditionType) {
        val current = uiState.value.activeRule ?: return
        val currency = uiState.value.settings.defaultCurrency
        val node = when (type) {
            ConditionType.EXACT_TEXT -> ConditionNode(
                type = type,
                label = "Exact Text Match",
                targetText = "Priority Pickup"
            )
            ConditionType.PRICE_RANGE -> ConditionNode(
                type = type,
                label = "Price Range Filter",
                minPrice = 1000.0,
                maxPrice = 5000.0,
                currencySymbol = currency
            )
            ConditionType.IMAGE_SIMILARITY -> ConditionNode(
                type = type,
                label = "Reference Image Match",
                similarityThreshold = 80f
            )
            ConditionType.SCREEN_REGION -> ConditionNode(
                type = type,
                label = "Target Screen Region",
                targetRegion = NormalizedRegion(0.10f, 0.20f, 0.90f, 0.65f)
            )
            ConditionType.SCHEDULED_TIME -> ConditionNode(
                type = type,
                label = "Scheduled Time Window",
                startHour = 6,
                startMinute = 0,
                endHour = 23,
                endMinute = 59
            )
        }
        saveRuleInternal(current.copy(conditions = current.conditions + node))
    }

    fun updateCondition(updated: ConditionNode) {
        val current = uiState.value.activeRule ?: return
        val next = current.conditions.map { if (it.id == updated.id) updated else it }
        saveRuleInternal(current.copy(conditions = next))
    }

    fun toggleConditionOperator(conditionId: String) {
        val current = uiState.value.activeRule ?: return
        val next = current.conditions.map { node ->
            if (node.id == conditionId) {
                val toggled = if (node.joinOperator == LogicOperator.AND) LogicOperator.OR else LogicOperator.AND
                node.copy(joinOperator = toggled)
            } else node
        }
        saveRuleInternal(current.copy(conditions = next))
    }

    fun removeCondition(conditionId: String) {
        val current = uiState.value.activeRule ?: return
        if (current.conditions.size <= 1) {
            _statusBanner.value = "A rule needs at least one condition."
            return
        }
        saveRuleInternal(current.copy(conditions = current.conditions.filterNot { it.id == conditionId }))
    }

    fun addActionStep(type: ActionStepType) {
        val current = uiState.value.activeRule ?: return
        val step = when (type) {
            ActionStepType.CUSTOM_SWIPE -> ActionStep(
                type = type,
                label = "Custom Swipe Gesture",
                startX = 0.18f,
                startY = 0.78f,
                endX = 0.84f,
                endY = 0.78f,
                durationMs = 420
            )
            ActionStepType.CUSTOM_TAP -> ActionStep(
                type = type,
                label = "Custom Screen Tap",
                startX = 0.50f,
                startY = 0.50f,
                endX = 0.50f,
                endY = 0.50f,
                durationMs = 120
            )
            ActionStepType.WAIT_DELAY -> ActionStep(
                type = type,
                label = "Stabilization Delay",
                durationMs = 350
            )
            ActionStepType.HAPTIC_ALERT -> ActionStep(
                type = type,
                label = "Haptic & Confirmation Prompt",
                durationMs = 200
            )
        }
        saveRuleInternal(current.copy(actions = current.actions + step))
    }

    fun updateActionStep(updated: ActionStep) {
        val current = uiState.value.activeRule ?: return
        val next = current.actions.map { if (it.id == updated.id) updated else it }
        saveRuleInternal(current.copy(actions = next))
    }

    fun removeActionStep(stepId: String) {
        val current = uiState.value.activeRule ?: return
        saveRuleInternal(current.copy(actions = current.actions.filterNot { it.id == stepId }))
    }

    fun moveActionStep(stepId: String, moveUp: Boolean) {
        val current = uiState.value.activeRule ?: return
        val list = current.actions.toMutableList()
        val idx = list.indexOfFirst { it.id == stepId }
        if (idx < 0) return
        val target = if (moveUp) idx - 1 else idx + 1
        if (target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        saveRuleInternal(current.copy(actions = list))
    }

    fun updateLiveTestInput(transform: (LiveTestInput) -> LiveTestInput) {
        _liveTestInput.update(transform)
    }

    fun runSingleEvaluation(logResult: Boolean = true) {
        val rule = uiState.value.activeRule ?: return
        val settings = uiState.value.settings
        val input = _liveTestInput.value
        val eStop = _isEmergencyStopped.value

        viewModelScope.launch {
            _isEvaluating.value = true
            val report = withContext(Dispatchers.Default) {
                engine.evaluate(
                    rule = rule,
                    input = input,
                    settings = settings,
                    isEmergencyStopped = eStop
                )
            }
            _isEvaluating.value = false
            _latestReport.value = report

            if (report.verdict == EvaluationVerdict.READY_FOR_USER_AUTH) {
                _pendingAuthReport.value = report
                if (settings.hapticOnMatch) {
                    triggerMatchHaptic()
                }
            } else {
                _pendingAuthReport.value = null
                if (logResult) {
                    logReport(report, report.verdict, "Not executed — ${report.reason}")
                }
            }
        }
    }

    fun toggleLiveMonitor() {
        if (_isEmergencyStopped.value) {
            _statusBanner.value = "Re-arm Emergency Stop before starting Live Testing."
            return
        }
        if (_isLiveMonitorRunning.value) {
            stopLiveMonitor()
        } else {
            _isLiveMonitorRunning.value = true
            liveMonitorJob?.cancel()
            liveMonitorJob = viewModelScope.launch {
                while (isActive && _isLiveMonitorRunning.value) {
                    if (_isEmergencyStopped.value) {
                        _isLiveMonitorRunning.value = false
                        break
                    }
                    if (_pendingAuthReport.value == null) {
                        runSingleEvaluation(logResult = false)
                    }
                    delay(2500L)
                }
            }
        }
    }

    private fun stopLiveMonitor() {
        _isLiveMonitorRunning.value = false
        liveMonitorJob?.cancel()
        liveMonitorJob = null
    }

    fun openActionPreview() {
        if (_isEmergencyStopped.value) {
            _statusBanner.value = "Action preview disabled while Emergency Stop is engaged."
            return
        }
        _showActionPreviewDialog.value = true
    }

    fun closeActionPreview() {
        _showActionPreviewDialog.value = false
    }

    fun authorizePendingMatch() {
        val report = _pendingAuthReport.value ?: return
        val rule = uiState.value.activeRule ?: return
        if (_isEmergencyStopped.value) {
            _pendingAuthReport.value = null
            return
        }
        engine.recordAuthorizedExecution(report.triggerFingerprint)
        _cooldownRemainingSec.value = uiState.value.settings.cooldownSeconds
        val authorizedReport = report.copy(
            verdict = EvaluationVerdict.AUTHORIZED_PREVIEW,
            reason = "Explicitly authorized by user. Action preview sequence launched."
        )
        _latestReport.value = authorizedReport
        _pendingAuthReport.value = null
        _showActionPreviewDialog.value = true

        val actionSummary = rule.actions.filter { it.enabled }
            .joinToString(" → ") { "${it.label} (${it.durationMs}ms)" }
            .ifBlank { "No enabled actions" }

        viewModelScope.launch {
            logReport(authorizedReport, EvaluationVerdict.AUTHORIZED_PREVIEW, "Previewed: $actionSummary")
        }
    }

    fun declinePendingMatch() {
        val report = _pendingAuthReport.value ?: return
        val declined = report.copy(
            verdict = EvaluationVerdict.DECLINED_BY_USER,
            reason = "User declined explicit authorization prompt. No action executed."
        )
        _latestReport.value = declined
        _pendingAuthReport.value = null
        viewModelScope.launch {
            logReport(declined, EvaluationVerdict.DECLINED_BY_USER, "Aborted by explicit user choice")
        }
    }

    fun triggerEmergencyStop() {
        _isEmergencyStopped.value = true
        stopLiveMonitor()
        _pendingAuthReport.value = null
        _showActionPreviewDialog.value = false
        _statusBanner.value = "EMERGENCY STOP ENGAGED — All recognition & action previews halted."

        val rule = uiState.value.activeRule
        viewModelScope.launch {
            repository.appendLog(
                ExecutionLogEntry(
                    ruleId = rule?.id ?: 0L,
                    ruleName = rule?.name ?: "Global Engine",
                    timestamp = System.currentTimeMillis(),
                    verdict = EvaluationVerdict.EMERGENCY_STOPPED,
                    compositeConfidence = 0f,
                    expressionSummary = "E-STOP OVERRIDE",
                    reason = "User triggered Emergency Stop kill switch.",
                    conditionBreakdown = emptyList(),
                    safetyBreakdown = listOf(
                        SafetyGateResult(
                            gate = SafetyGateType.EMERGENCY_STOP,
                            passed = false,
                            detail = "Manually engaged by operator"
                        )
                    ),
                    executedActionsSummary = "All pending actions aborted immediately"
                )
            )
        }
    }

    fun resetEmergencyStop() {
        _isEmergencyStopped.value = false
        _statusBanner.value = "Engine re-armed. Explicit authorization still required."
    }

    fun resetDuplicateAndCooldownCache() {
        engine.clearDuplicateAndCooldownState()
        _cooldownRemainingSec.value = 0
        _statusBanner.value = "Cleared duplicate trigger cache & active cooldown."
    }

    fun updateSettings(transform: (EngineSettings) -> EngineSettings) {
        val next = transform(uiState.value.settings).copy(explicitAuthRequired = true)
        viewModelScope.launch {
            repository.saveSettings(next)
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearAllLogs()
            _statusBanner.value = "Cleared execution logs."
        }
    }

    fun restoreDefaultDemoRule() {
        viewModelScope.launch {
            val id = repository.saveRule(repository.createDefaultAirportRule())
            _selectedRuleId.value = id
            _statusBanner.value = "Added default Priority Express Filter rule."
        }
    }

    fun buildExportLogsText(): String {
        val logs = uiState.value.logs
        if (logs.isEmpty()) return "Chatuw Execution Logs: No records yet."
        return buildString {
            appendLine("=== CHATUW MULTI-CONDITION ENGINE LOGS ===")
            logs.take(50).forEach { log ->
                appendLine("[${log.verdict.label}] ${log.ruleName} (${String.format("%.1f%%", log.compositeConfidence)})")
                appendLine("  Logic: ${log.expressionSummary}")
                appendLine("  Reason: ${log.reason}")
                appendLine("  Action: ${log.executedActionsSummary}")
                appendLine()
            }
        }
    }

    private fun saveRuleInternal(rule: MatchingRule) {
        viewModelScope.launch {
            repository.saveRule(rule)
        }
    }

    private suspend fun logReport(
        report: EvaluationReport,
        verdict: EvaluationVerdict,
        actionsSummary: String
    ) {
        repository.appendLog(
            ExecutionLogEntry(
                ruleId = report.ruleId,
                ruleName = report.ruleName,
                timestamp = report.timestamp,
                verdict = verdict,
                compositeConfidence = report.compositeConfidence,
                expressionSummary = report.expressionSummary,
                reason = report.reason,
                conditionBreakdown = report.conditionResults,
                safetyBreakdown = report.safetyGates,
                executedActionsSummary = actionsSummary
            )
        )
    }

    private fun triggerMatchHaptic() {
        runCatching {
            val app = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(90L)
                }
            }
        }
    }

    private data class InteractionSnapshot(
        val tab: ChatuwTab,
        val selectedRuleId: Long?,
        val isEmergencyStopped: Boolean,
        val isLiveMonitorRunning: Boolean,
        val cooldownRemainingSec: Int
    )

    private data class EvaluationSnapshot(
        val liveTestInput: LiveTestInput,
        val latestReport: EvaluationReport?,
        val pendingAuthReport: EvaluationReport?,
        val showActionPreviewDialog: Boolean,
        val isEvaluating: Boolean
    )
}

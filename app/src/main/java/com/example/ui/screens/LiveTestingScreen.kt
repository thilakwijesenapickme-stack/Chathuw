package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ConditionType
import com.example.model.EvaluationReport
import com.example.model.EvaluationVerdict
import com.example.model.LiveTestInput
import com.example.model.NormalizedRegion
import com.example.model.SampleImagePreset
import com.example.ui.components.SampleOrUriImage
import com.example.ui.components.TargetRegionSelectorCanvas
import com.example.ui.theme.LocalChatuwColors
import com.example.viewmodel.ChatuwUiState
import java.util.Locale

@Composable
fun LiveTestingScreen(
    uiState: ChatuwUiState,
    onUpdateInput: ((LiveTestInput) -> LiveTestInput) -> Unit,
    onRunEvaluation: () -> Unit,
    onToggleLiveMonitor: () -> Unit,
    onAuthorizePending: () -> Unit,
    onDeclinePending: () -> Unit,
    onOpenActionPreview: () -> Unit,
    onResetDuplicateCooldown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRule = uiState.activeRule
    val input = uiState.liveTestInput
    val report = uiState.latestReport
    val pendingAuth = uiState.pendingAuthorizationReport
    val targetRegion = activeRule?.conditions
        ?.firstOrNull { it.enabled && it.type == ConditionType.SCREEN_REGION }
        ?.targetRegion

    val candidatePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateInput { it.copy(candidateImageUri = uri.toString()) }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Control Bar Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE TESTING SANDBOX",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeRule?.name ?: "No rule selected",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        if (uiState.cooldownRemainingSec > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = LocalChatuwColors.current.warningContainer
                            ) {
                                Text(
                                    text = "COOLDOWN ${uiState.cooldownRemainingSec}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LocalChatuwColors.current.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRunEvaluation,
                            enabled = !uiState.isEvaluating && activeRule != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_evaluation_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.isEvaluating) "Scanning..." else "Evaluate Now")
                        }

                        FilledTonalButton(
                            onClick = onToggleLiveMonitor,
                            enabled = activeRule != null && !uiState.isEmergencyStopped,
                            colors = if (uiState.isLiveMonitorRunning) {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = LocalChatuwColors.current.successContainer,
                                    contentColor = LocalChatuwColors.current.onSuccessContainer
                                )
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_live_monitor_button")
                        ) {
                            Icon(
                                if (uiState.isLiveMonitorRunning) Icons.Rounded.Stop else Icons.Rounded.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.isLiveMonitorRunning) "Stop Live" else "Live Loop")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenActionPreview,
                            enabled = !uiState.isEmergencyStopped && activeRule != null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_open_preview_button")
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Action Preview")
                        }
                        OutlinedButton(
                            onClick = onResetDuplicateCooldown,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reset_guard_cache_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Guards")
                        }
                    }
                }
            }
        }

        // Explicit User Authorization Banner when ALL conditions & safety gates pass
        if (pendingAuth != null) {
            item {
                ExplicitAuthorizationCard(
                    report = pendingAuth,
                    onAuthorize = onAuthorizePending,
                    onDecline = onDeclinePending
                )
            }
        }

        // Quick Test Scenarios Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "QUICK TEST SCENARIOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = {
                            onUpdateInput {
                                it.copy(
                                    candidateText = "Colombo Airport Express • Fare LKR 2,450 • Priority Pickup",
                                    overridePriceText = "",
                                    candidateImageUri = null,
                                    candidateImagePreset = SampleImagePreset.DISPATCH_ROUTE,
                                    candidateRegion = NormalizedRegion(0.14f, 0.24f, 0.86f, 0.60f),
                                    targetScreenValid = true
                                )
                            }
                        },
                        label = { Text("Valid Match") },
                        modifier = Modifier.testTag("preset_valid_match")
                    )
                    AssistChip(
                        onClick = {
                            onUpdateInput {
                                it.copy(
                                    candidateText = "Colombo Airport Express • Fare LKR 420 • Economy",
                                    overridePriceText = "",
                                    candidateImageUri = null,
                                    candidateImagePreset = SampleImagePreset.DISPATCH_ROUTE,
                                    targetScreenValid = true
                                )
                            }
                        },
                        label = { Text("Low Price Fail") }
                    )
                    AssistChip(
                        onClick = {
                            onUpdateInput {
                                it.copy(
                                    candidateText = "Colombo Airport Express • Fare LKR 2,100",
                                    overridePriceText = "",
                                    candidateImageUri = null,
                                    candidateImagePreset = SampleImagePreset.RECEIPT_ALT,
                                    targetScreenValid = true
                                )
                            }
                        },
                        label = { Text("Image Mismatch") }
                    )
                    AssistChip(
                        onClick = {
                            onUpdateInput {
                                it.copy(
                                    candidateText = "Colombo Airport Express • Fare LKR 2,600",
                                    targetScreenValid = false
                                )
                            }
                        },
                        label = { Text("Invalid Screen") }
                    )
                }
            }
        }

        // Evaluation Report Matrix (when available)
        if (report != null) {
            item {
                EvaluationVerdictCard(report = report)
            }
        }

        // Live Candidate Input Editor Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "CANDIDATE SCREEN INPUTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    OutlinedTextField(
                        value = input.candidateText,
                        onValueChange = { txt -> onUpdateInput { it.copy(candidateText = txt) } },
                        label = { Text("Scanned Screen Text & Fare") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_candidate_text_input")
                    )

                    // Candidate Image Selector (zero-permission Photo Picker + built-in sample)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SampleOrUriImage(
                            imageUri = input.candidateImageUri,
                            preset = input.candidateImagePreset,
                            contentDescription = "Candidate test screenshot",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (input.candidateImageUri != null) "Picked Device Image" else input.candidateImagePreset.label,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        candidatePhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("pick_candidate_image_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pick Photo")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val nextPreset = if (input.candidateImagePreset == SampleImagePreset.DISPATCH_ROUTE) {
                                            SampleImagePreset.RECEIPT_ALT
                                        } else SampleImagePreset.DISPATCH_ROUTE
                                        onUpdateInput {
                                            it.copy(candidateImageUri = null, candidateImagePreset = nextPreset)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Swap Sample")
                                }
                            }
                        }
                    }

                    // Candidate region overlaid against rule target region
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Candidate Region (Cyan) vs Target Zone (Dashed Green)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TargetRegionSelectorCanvas(
                            region = input.candidateRegion,
                            onRegionChanged = { r -> onUpdateInput { it.copy(candidateRegion = r) } },
                            backgroundUri = input.candidateImageUri,
                            backgroundPreset = input.candidateImagePreset,
                            secondaryRegion = targetRegion
                        )
                    }

                    // Target screen validity & clock mode toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Target Screen Still Valid", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Uncheck to test Target Screen Validity safety block",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = input.targetScreenValid,
                            onCheckedChange = { v -> onUpdateInput { it.copy(targetScreenValid = v) } },
                            modifier = Modifier.testTag("target_screen_valid_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Live Device Clock", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (input.useRealClock) "Evaluating against current Android system time"
                                else String.format(Locale.US, "Custom test clock: %02d:%02d", input.simulatedHour, input.simulatedMinute),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = input.useRealClock,
                            onCheckedChange = { v -> onUpdateInput { it.copy(useRealClock = v) } }
                        )
                    }

                    if (!input.useRealClock) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(3 to "03:00", 9 to "09:00", 14 to "14:30", 21 to "21:00").forEach { (hr, lbl) ->
                                FilterChip(
                                    selected = input.simulatedHour == hr,
                                    onClick = {
                                        onUpdateInput { it.copy(simulatedHour = hr, simulatedMinute = if (hr == 14) 30 else 0) }
                                    },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ExplicitAuthorizationCard(
    report: EvaluationReport,
    onAuthorize: () -> Unit,
    onDecline: () -> Unit
) {
    val ext = LocalChatuwColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ext.successContainer),
        border = BorderStroke(1.5.dp, ext.success)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Rounded.VerifiedUser,
                    contentDescription = "Authorization required",
                    tint = ext.success,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ALL CONDITIONS & SAFETY GATES PASSED",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.success
                    )
                    Text(
                        text = "Explicit User Authorization Required",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.onSuccessContainer
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.1f%%", report.compositeConfidence),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ext.success
                )
            }

            Text(
                text = "Chatuw will never auto-accept or confirm a job silently. Confirm below to launch the ${report.actionCount}-step Action Sequence Preview.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.onSuccessContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAuthorize,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.success,
                        contentColor = ext.onSuccess
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("authorize_action_preview_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Authorize Preview")
                }
                OutlinedButton(
                    onClick = onDecline,
                    border = BorderStroke(1.dp, ext.onSuccessContainer.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("decline_authorization_button")
                ) {
                    Text("Decline", color = ext.onSuccessContainer)
                }
            }
        }
    }
}

@Composable
private fun EvaluationVerdictCard(report: EvaluationReport) {
    val ext = LocalChatuwColors.current
    val (badgeColor, badgeBg) = when (report.verdict) {
        EvaluationVerdict.READY_FOR_USER_AUTH,
        EvaluationVerdict.AUTHORIZED_PREVIEW -> ext.success to ext.successContainer
        EvaluationVerdict.DECLINED_BY_USER -> ext.warning to ext.warningContainer
        EvaluationVerdict.CONDITION_FAILED,
        EvaluationVerdict.SAFETY_BLOCKED,
        EvaluationVerdict.EMERGENCY_STOPPED -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.errorContainer
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = report.verdict.label.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = String.format(Locale.US, "CONF %.1f%%", report.compositeConfidence),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = report.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = report.expressionSummary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            // Condition Breakdown Matrix
            Text(
                text = "CONDITION EVALUATION MATRIX",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.conditionResults.forEach { res ->
                    val statusColor = when {
                        !res.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        res.passed -> ext.success
                        else -> MaterialTheme.colorScheme.error
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (res.passed) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = res.label,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = if (!res.enabled) "OFF" else String.format(Locale.US, "%s %.0f%%", if (res.passed) "PASS" else "FAIL", res.confidencePercent),
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor
                            )
                        }
                        Text(
                            text = res.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (res.enabled) {
                            LinearProgressIndicator(
                                progress = { (res.confidencePercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = statusColor
                            )
                        }
                    }
                }
            }

            // Pre-Execution Safety Gates Matrix
            Text(
                text = "PRE-EXECUTION SAFETY GATES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                report.safetyGates.forEach { gate ->
                    val gColor = if (gate.passed) ext.success else MaterialTheme.colorScheme.error
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(gColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gate.gate.label, style = MaterialTheme.typography.labelLarge)
                            Text(
                                gate.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            if (gate.passed) Icons.Rounded.Security else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = gColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

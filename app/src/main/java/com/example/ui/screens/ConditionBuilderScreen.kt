package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ActionStep
import com.example.model.ActionStepType
import com.example.model.ConditionNode
import com.example.model.ConditionType
import com.example.model.LogicOperator
import com.example.model.MatchingRule
import com.example.model.SampleImagePreset
import com.example.model.TextMatchMode
import com.example.ui.components.ActionSwipeEditorCanvas
import com.example.ui.components.SampleOrUriImage
import com.example.ui.components.TargetRegionSelectorCanvas
import com.example.ui.theme.LocalChatuwColors
import com.example.viewmodel.ChatuwUiState
import java.util.Locale

@Composable
fun ConditionBuilderScreen(
    uiState: ChatuwUiState,
    onSelectRule: (Long) -> Unit,
    onCreateRule: (String, String) -> Unit,
    onDuplicateRule: () -> Unit,
    onDeleteRule: () -> Unit,
    onUpdateRuleMeta: (String, String) -> Unit,
    onAddCondition: (ConditionType) -> Unit,
    onUpdateCondition: (ConditionNode) -> Unit,
    onToggleConditionOperator: (String) -> Unit,
    onRemoveCondition: (String) -> Unit,
    onAddActionStep: (ActionStepType) -> Unit,
    onUpdateActionStep: (ActionStep) -> Unit,
    onRemoveActionStep: (String) -> Unit,
    onMoveActionStep: (String, Boolean) -> Unit,
    onOpenActionPreview: () -> Unit,
    onNavigateToLiveTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRule = uiState.activeRule
    var showCreateRuleDialog by remember { mutableStateOf(false) }
    var showEditRuleDialog by remember { mutableStateOf(false) }
    var pickingImageForConditionId by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker per Google Play policy
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val condId = pickingImageForConditionId
        if (uri != null && condId != null && activeRule != null) {
            val targetNode = activeRule.conditions.firstOrNull { it.id == condId }
            if (targetNode != null) {
                onUpdateCondition(targetNode.copy(referenceImageUri = uri.toString()))
            }
        }
        pickingImageForConditionId = null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Telemetry Overview Card
        item {
            EngineHeroHeaderCard(
                rules = uiState.rules,
                activeRule = activeRule,
                onSelectRule = onSelectRule,
                onOpenCreateDialog = { showCreateRuleDialog = true },
                onOpenEditDialog = { showEditRuleDialog = true },
                onDuplicateRule = onDuplicateRule,
                onDeleteRule = onDeleteRule,
                onNavigateToLiveTest = onNavigateToLiveTest
            )
        }

        if (activeRule != null) {
            // Live Boolean Formula Preview Strip
            item {
                LogicFormulaStrip(rule = activeRule)
            }

            // Section Title: Visual Condition Chain
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "VISUAL CONDITION BUILDER",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${activeRule.conditions.count { it.enabled }} of ${activeRule.conditions.size} conditions active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Condition Node Chain with AND / OR Connector Pills
            itemsIndexed(
                items = activeRule.conditions,
                key = { _, node -> node.id }
            ) { index, node ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (index > 0) {
                        LogicConnectorRow(
                            operator = node.joinOperator,
                            onToggle = { onToggleConditionOperator(node.id) },
                            conditionId = node.id
                        )
                    }
                    ConditionNodeCard(
                        index = index,
                        node = node,
                        referenceImageCondition = activeRule.conditions.firstOrNull { it.type == ConditionType.IMAGE_SIMILARITY },
                        onUpdate = onUpdateCondition,
                        onRemove = { onRemoveCondition(node.id) },
                        onPickReferenceImage = {
                            pickingImageForConditionId = node.id
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }
            }

            // Add Condition Palette
            item {
                AddConditionPalette(onAddCondition = onAddCondition)
            }

            // Custom Swipe / Action Sequence Section
            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CUSTOM SWIPE & ACTION SEQUENCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Runs in safe preview only after explicit user authorization",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenActionPreview,
                        modifier = Modifier.testTag("builder_preview_actions_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview")
                    }
                }
            }

            itemsIndexed(
                items = activeRule.actions,
                key = { _, step -> step.id }
            ) { index, step ->
                ActionStepCard(
                    index = index,
                    total = activeRule.actions.size,
                    step = step,
                    onUpdate = onUpdateActionStep,
                    onRemove = { onRemoveActionStep(step.id) },
                    onMoveUp = { onMoveActionStep(step.id, true) },
                    onMoveDown = { onMoveActionStep(step.id, false) }
                )
            }

            item {
                AddActionPalette(onAddAction = onAddActionStep)
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showCreateRuleDialog) {
        RuleMetaDialog(
            title = "New Matching Rule",
            initialName = "",
            initialDescription = "",
            confirmLabel = "Create Rule",
            onDismiss = { showCreateRuleDialog = false },
            onConfirm = { name, desc ->
                onCreateRule(name, desc)
                showCreateRuleDialog = false
            }
        )
    }

    if (showEditRuleDialog && activeRule != null) {
        RuleMetaDialog(
            title = "Edit Rule Details",
            initialName = activeRule.name,
            initialDescription = activeRule.description,
            confirmLabel = "Save Changes",
            onDismiss = { showEditRuleDialog = false },
            onConfirm = { name, desc ->
                onUpdateRuleMeta(name, desc)
                showEditRuleDialog = false
            }
        )
    }
}

@Composable
private fun EngineHeroHeaderCard(
    rules: List<MatchingRule>,
    activeRule: MatchingRule?,
    onSelectRule: (Long) -> Unit,
    onOpenCreateDialog: () -> Unit,
    onOpenEditDialog: () -> Unit,
    onDuplicateRule: () -> Unit,
    onDeleteRule: () -> Unit,
    onNavigateToLiveTest: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_engine_banner_1797299222349),
                contentDescription = "Chatuw telemetry backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC0A0E14),
                                Color(0xEE121821)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTIVE RULE PROFILE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = activeRule?.name ?: "Loading Rule...",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFF1F5F9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onNavigateToLiveTest,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("hero_live_test_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Live Test")
                    }
                }

                if (activeRule != null) {
                    Text(
                        text = activeRule.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Rule Profile Switcher Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rules.forEach { rule ->
                        val selected = rule.id == activeRule?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectRule(rule.id) },
                            label = {
                                Text(
                                    text = rule.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("rule_chip_${rule.id}")
                        )
                    }
                    AssistChip(
                        onClick = onOpenCreateDialog,
                        label = { Text("New Rule") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("create_rule_chip")
                    )
                }

                // Quick rule management row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenEditDialog,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onDuplicateRule,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clone", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onDeleteRule,
                        enabled = rules.size > 1,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogicFormulaStrip(rule: MatchingRule) {
    val enabled = rule.conditions.filter { it.enabled }
    val formula = if (enabled.isEmpty()) {
        "NO ACTIVE CONDITIONS"
    } else {
        buildString {
            append("IF ")
            enabled.forEachIndexed { idx, node ->
                if (idx > 0) append(" ${node.joinOperator.symbol} ")
                append(node.type.displayName.uppercase(Locale.US))
                if (node.required) append("*")
            }
            append(" ⇒ AUTHORIZE PREVIEW")
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "EXECUTION LOGIC EXPRESSION (* = Required)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formula,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LogicConnectorRow(
    operator: LogicOperator,
    onToggle: () -> Unit,
    conditionId: String
) {
    val isAnd = operator == LogicOperator.AND
    val containerColor = if (isAnd) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val contentColor = if (isAnd) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
        Surface(
            onClick = onToggle,
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            border = BorderStroke(1.dp, contentColor.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .testTag("logic_toggle_$conditionId")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = operator.symbol,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = "tap to switch",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.75f)
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
    }
}

@Composable
private fun ConditionNodeCard(
    index: Int,
    node: ConditionNode,
    referenceImageCondition: ConditionNode?,
    onUpdate: (ConditionNode) -> Unit,
    onRemove: () -> Unit,
    onPickReferenceImage: () -> Unit
) {
    var expanded by remember(node.id) { mutableStateOf(index < 2) }
    val icon = conditionIcon(node.type)
    val accent = when (node.type) {
        ConditionType.EXACT_TEXT -> MaterialTheme.colorScheme.primary
        ConditionType.PRICE_RANGE -> LocalChatuwColors.current.success
        ConditionType.IMAGE_SIMILARITY -> MaterialTheme.colorScheme.secondary
        ConditionType.SCREEN_REGION -> MaterialTheme.colorScheme.secondary
        ConditionType.SCHEDULED_TIME -> MaterialTheme.colorScheme.primary
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (node.enabled) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (node.enabled) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = node.type.displayName, tint = accent)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = node.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = summarizeCondition(node),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = node.enabled,
                    onCheckedChange = { onUpdate(node.copy(enabled = it)) },
                    modifier = Modifier.testTag("condition_switch_${node.id}")
                )

                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse condition" else "Expand condition"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header controls: label, Required toggle, delete
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = node.required,
                            onClick = { onUpdate(node.copy(required = !node.required)) },
                            label = {
                                Text(if (node.required) "Required Gate" else "Optional (OR-eligible)")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                        TextButton(
                            onClick = onRemove,
                            modifier = Modifier.testTag("remove_condition_${node.id}")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }

                    // Type-specific configuration fields
                    when (node.type) {
                        ConditionType.EXACT_TEXT -> ExactTextEditor(node, onUpdate)
                        ConditionType.PRICE_RANGE -> PriceRangeEditor(node, onUpdate)
                        ConditionType.IMAGE_SIMILARITY -> ImageSimilarityEditor(
                            node = node,
                            onUpdate = onUpdate,
                            onPickReferenceImage = onPickReferenceImage
                        )
                        ConditionType.SCREEN_REGION -> ScreenRegionEditor(
                            node = node,
                            refImgUri = referenceImageCondition?.referenceImageUri,
                            refPreset = referenceImageCondition?.referencePreset ?: SampleImagePreset.DISPATCH_ROUTE,
                            onUpdate = onUpdate
                        )
                        ConditionType.SCHEDULED_TIME -> ScheduledTimeEditor(node, onUpdate)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExactTextEditor(
    node: ConditionNode,
    onUpdate: (ConditionNode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = node.targetText,
            onValueChange = { onUpdate(node.copy(targetText = it)) },
            label = { Text("Target Text") },
            placeholder = { Text("e.g. Airport Express") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("target_text_input_${node.id}")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextMatchMode.entries.forEach { mode ->
                FilterChip(
                    selected = node.textMatchMode == mode,
                    onClick = { onUpdate(node.copy(textMatchMode = mode)) },
                    label = { Text(mode.label) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Case-sensitive exact match", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = node.caseSensitive,
                onCheckedChange = { onUpdate(node.copy(caseSensitive = it)) }
            )
        }
    }
}

@Composable
private fun PriceRangeEditor(
    node: ConditionNode,
    onUpdate: (ConditionNode) -> Unit
) {
    var minText by remember(node.id, node.minPrice) { mutableStateOf(node.minPrice.toInt().toString()) }
    var maxText by remember(node.id, node.maxPrice) { mutableStateOf(node.maxPrice.toInt().toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = minText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() || it == '.' }
                    minText = digits
                    digits.toDoubleOrNull()?.let { onUpdate(node.copy(minPrice = it)) }
                },
                label = { Text("Min (${node.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("min_price_input_${node.id}")
            )
            OutlinedTextField(
                value = maxText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() || it == '.' }
                    maxText = digits
                    digits.toDoubleOrNull()?.let { onUpdate(node.copy(maxPrice = it)) }
                },
                label = { Text("Max (${node.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("max_price_input_${node.id}")
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Currency:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf("LKR", "USD", "INR", "EUR").forEach { curr ->
                FilterChip(
                    selected = node.currencySymbol == curr,
                    onClick = { onUpdate(node.copy(currencySymbol = curr)) },
                    label = { Text(curr) }
                )
            }
        }
    }
}

@Composable
private fun ImageSimilarityEditor(
    node: ConditionNode,
    onUpdate: (ConditionNode) -> Unit,
    onPickReferenceImage: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SampleOrUriImage(
                imageUri = node.referenceImageUri,
                preset = node.referencePreset,
                contentDescription = "Selected reference image",
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (node.referenceImageUri != null) "Custom Device Photo" else node.referencePreset.label,
                    style = MaterialTheme.typography.titleSmall
                )
                FilledTonalButton(
                    onClick = onPickReferenceImage,
                    modifier = Modifier.testTag("pick_reference_image_${node.id}")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Reference Photo")
                }
            }
        }

        // Quick preset switcher
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SampleImagePreset.entries.forEach { preset ->
                FilterChip(
                    selected = node.referenceImageUri == null && node.referencePreset == preset,
                    onClick = { onUpdate(node.copy(referenceImageUri = null, referencePreset = preset)) },
                    label = { Text(preset.label, maxLines = 1) }
                )
            }
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Similarity Threshold", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "${node.similarityThreshold.toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Slider(
                value = node.similarityThreshold,
                onValueChange = { onUpdate(node.copy(similarityThreshold = it)) },
                valueRange = 50f..100f
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Crop comparison to Target Screen Region", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = node.cropImageToRegion,
                onCheckedChange = { onUpdate(node.copy(cropImageToRegion = it)) }
            )
        }
    }
}

@Composable
private fun ScreenRegionEditor(
    node: ConditionNode,
    refImgUri: String?,
    refPreset: SampleImagePreset,
    onUpdate: (ConditionNode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TargetRegionSelectorCanvas(
            region = node.targetRegion,
            onRegionChanged = { onUpdate(node.copy(targetRegion = it)) },
            backgroundUri = refImgUri,
            backgroundPreset = refPreset
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Minimum Region Overlap", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "${node.minRegionOverlapPercent.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Slider(
            value = node.minRegionOverlapPercent,
            onValueChange = { onUpdate(node.copy(minRegionOverlapPercent = it)) },
            valueRange = 20f..95f
        )
    }
}

@Composable
private fun ScheduledTimeEditor(
    node: ConditionNode,
    onUpdate: (ConditionNode) -> Unit
) {
    val days = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TimeStepperBox(
                title = "START TIME",
                hour = node.startHour,
                minute = node.startMinute,
                onChange = { h, m -> onUpdate(node.copy(startHour = h, startMinute = m)) },
                modifier = Modifier.weight(1f)
            )
            TimeStepperBox(
                title = "END TIME",
                hour = node.endHour,
                minute = node.endMinute,
                onChange = { h, m -> onUpdate(node.copy(endHour = h, endMinute = m)) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEach { (dayNum, letter) ->
                val active = node.activeDays.contains(dayNum)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable {
                            val next = if (active && node.activeDays.size > 1) {
                                node.activeDays - dayNum
                            } else {
                                node.activeDays + dayNum
                            }
                            onUpdate(node.copy(activeDays = next))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeStepperBox(
    title: String,
    hour: Int,
    minute: Int,
    onChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = String.format(Locale.US, "%02d:%02d", hour, minute),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onChange((hour + 23) % 24, minute) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("-1h") }
                OutlinedButton(
                    onClick = { onChange((hour + 1) % 24, minute) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("+1h") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onChange(hour, (minute + 45) % 60) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("-15m") }
                OutlinedButton(
                    onClick = { onChange(hour, (minute + 15) % 60) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("+15m") }
            }
        }
    }
}

@Composable
private fun AddConditionPalette(onAddCondition: (ConditionType) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "ADD CONDITION NODE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConditionType.entries.forEach { type ->
                    AssistChip(
                        onClick = { onAddCondition(type) },
                        label = { Text(type.displayName) },
                        leadingIcon = {
                            Icon(conditionIcon(type), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("add_condition_${type.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionStepCard(
    index: Int,
    total: Int,
    step: ActionStep,
    onUpdate: (ActionStep) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    var expanded by remember(step.id) { mutableStateOf(step.type == ActionStepType.CUSTOM_SWIPE) }
    val stepIcon = when (step.type) {
        ActionStepType.CUSTOM_SWIPE -> Icons.Rounded.Gesture
        ActionStepType.CUSTOM_TAP -> Icons.Rounded.TouchApp
        ActionStepType.WAIT_DELAY -> Icons.Rounded.Timer
        ActionStepType.HAPTIC_ALERT -> Icons.Rounded.NotificationsActive
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(stepIcon, contentDescription = step.type.label, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${index + 1}. ${step.label}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${step.type.label} • ${step.durationMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = step.enabled,
                    onCheckedChange = { onUpdate(step.copy(enabled = it)) }
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = step.label,
                        onValueChange = { onUpdate(step.copy(label = it)) },
                        label = { Text("Action Step Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (step.type == ActionStepType.CUSTOM_SWIPE || step.type == ActionStepType.CUSTOM_TAP) {
                        ActionSwipeEditorCanvas(
                            step = step,
                            onStepChanged = onUpdate
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Duration", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${step.durationMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = step.durationMs.toFloat(),
                            onValueChange = { onUpdate(step.copy(durationMs = it.toInt())) },
                            valueRange = 80f..2000f
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = onMoveUp, enabled = index > 0) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move step up")
                            }
                            IconButton(onClick = onMoveDown, enabled = index < total - 1) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move step down")
                            }
                        }
                        TextButton(onClick = onRemove) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete Step")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddActionPalette(onAddAction: (ActionStepType) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionStepType.entries.forEach { type ->
            AssistChip(
                onClick = { onAddAction(type) },
                label = { Text("+ ${type.label}") },
                modifier = Modifier.testTag("add_action_${type.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun RuleMetaDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, desc) }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun conditionIcon(type: ConditionType): ImageVector = when (type) {
    ConditionType.EXACT_TEXT -> Icons.Rounded.TextFields
    ConditionType.PRICE_RANGE -> Icons.Rounded.AttachMoney
    ConditionType.IMAGE_SIMILARITY -> Icons.Rounded.Image
    ConditionType.SCREEN_REGION -> Icons.Rounded.CropFree
    ConditionType.SCHEDULED_TIME -> Icons.Rounded.Schedule
}

private fun summarizeCondition(node: ConditionNode): String = when (node.type) {
    ConditionType.EXACT_TEXT -> "\"${node.targetText}\" (${node.textMatchMode.label})"
    ConditionType.PRICE_RANGE -> String.format(
        Locale.US,
        "%s %,.0f – %,.0f",
        node.currencySymbol,
        node.minPrice,
        node.maxPrice
    )
    ConditionType.IMAGE_SIMILARITY -> "Similarity ≥ ${node.similarityThreshold.toInt()}% • ${if (node.referenceImageUri != null) "Custom Photo" else node.referencePreset.label}"
    ConditionType.SCREEN_REGION -> String.format(
        Locale.US,
        "Zone [%.2f,%.2f→%.2f,%.2f] ≥ %d%%",
        node.targetRegion.left,
        node.targetRegion.top,
        node.targetRegion.right,
        node.targetRegion.bottom,
        node.minRegionOverlapPercent.toInt()
    )
    ConditionType.SCHEDULED_TIME -> String.format(
        Locale.US,
        "%02d:%02d–%02d:%02d (%d days)",
        node.startHour,
        node.startMinute,
        node.endHour,
        node.endMinute,
        node.activeDays.size
    )
}

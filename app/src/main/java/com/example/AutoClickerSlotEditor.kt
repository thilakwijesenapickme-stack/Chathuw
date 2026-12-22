package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun AutoClickerFiveSlotsCard(
    store: AutoClickerStore,
    modifier: Modifier = Modifier,
    onSlotsSaved: (List<AutoClickSlot>) -> Unit = {}
) {
    var slots by remember { mutableStateOf(store.loadSlots()) }
    var selectedSlotId by remember { mutableIntStateOf(1) }

    val activeSlot = slots.firstOrNull { it.slotId == selectedSlotId }
        ?: AutoClickSlot(slotId = selectedSlotId)

    var nameInput by remember(selectedSlotId, activeSlot.name) { mutableStateOf(activeSlot.name) }
    var xInput by remember(selectedSlotId, activeSlot.normX) {
        mutableStateOf(String.format("%.2f", activeSlot.normX))
    }
    var yInput by remember(selectedSlotId, activeSlot.normY) {
        mutableStateOf(String.format("%.2f", activeSlot.normY))
    }
    var durationInput by remember(selectedSlotId, activeSlot.durationMs) {
        mutableStateOf(activeSlot.durationMs.toString())
    }
    var spreadInput by remember(selectedSlotId, activeSlot.spreadPx) {
        mutableStateOf(activeSlot.spreadPx.toString())
    }
    var delayInput by remember(selectedSlotId, activeSlot.delayMs) {
        mutableStateOf(activeSlot.delayMs.toString())
    }
    var enabledState by remember(selectedSlotId, activeSlot.enabled) {
        mutableStateOf(activeSlot.enabled)
    }
    var statusMessage by remember(selectedSlotId) { mutableStateOf<String?>(null) }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Auto Clicker Slots (1 - 5)",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..5).forEach { id ->
                    FilterChip(
                        selected = selectedSlotId == id,
                        onClick = { selectedSlotId = id },
                        label = { Text("Slot $id") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Enable Slot $selectedSlotId")
                Switch(
                    checked = enabledState,
                    onCheckedChange = { enabledState = it }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Slot Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = xInput,
                    onValueChange = { xInput = it },
                    label = { Text("X (0.0 - 1.0)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = yInput,
                    onValueChange = { yInput = it },
                    label = { Text("Y (0.0 - 1.0)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { xInput = "0.06" },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Left Edge (0.06)")
                }
                OutlinedButton(
                    onClick = { xInput = "0.50"; yInput = "0.50" },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Center (0.50)")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = durationInput,
                    onValueChange = { durationInput = it },
                    label = { Text("Tap ms") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = spreadInput,
                    onValueChange = { spreadInput = it },
                    label = { Text("Spread px") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = delayInput,
                    onValueChange = { delayInput = it },
                    label = { Text("Delay ms") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    val parsedX = xInput.toFloatOrNull()?.coerceIn(0f, 1f) ?: activeSlot.normX
                    val parsedY = yInput.toFloatOrNull()?.coerceIn(0f, 1f) ?: activeSlot.normY
                    val parsedDuration = durationInput.toLongOrNull()?.coerceAtLeast(10L) ?: 10L
                    val parsedSpread = spreadInput.toIntOrNull()?.coerceAtLeast(0) ?: activeSlot.spreadPx
                    val parsedDelay = delayInput.toLongOrNull()?.coerceAtLeast(10L) ?: 10L

                    val updatedSlot = AutoClickSlot(
                        slotId = selectedSlotId,
                        name = nameInput.trim().ifEmpty { "Click $selectedSlotId" },
                        enabled = enabledState,
                        normX = parsedX,
                        normY = parsedY,
                        durationMs = parsedDuration,
                        spreadPx = parsedSpread,
                        delayMs = parsedDelay
                    )

                    val updatedList = store.updateSlot(updatedSlot)
                    slots = updatedList
                    onSlotsSaved(updatedList)
                    statusMessage = "Slot $selectedSlotId saved (${String.format("%.2f", parsedX)}, ${String.format("%.2f", parsedY)})"
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Slot $selectedSlotId")
            }

            if (statusMessage != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

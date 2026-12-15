package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.EngineSettings
import com.example.ui.theme.LocalChatuwColors
import com.example.ui.theme.ThemePreference

@Composable
fun SettingsScreen(
    settings: EngineSettings,
    onUpdateSettings: ((EngineSettings) -> EngineSettings) -> Unit,
    onRestoreDemoRule: () -> Unit,
    onResetGuardCache: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalChatuwColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Authorization & Compliance Lock Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ext.infoContainer),
                border = BorderStroke(1.dp, ext.info.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = ext.info)
                        Text(
                            text = "AUTHORIZATION & COMPLIANCE POLICY",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.info
                        )
                    }
                    Text(
                        text = "Explicit User Authorization is permanently enabled. Chatuw will never silently confirm or accept a job on your behalf and operates strictly within PickMe automation guidelines and Android security restrictions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.onInfoContainer
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.success)
                                Text("Require Explicit Approval", style = MaterialTheme.typography.titleSmall)
                            }
                            Text("LOCKED ON", style = MaterialTheme.typography.labelMedium, color = ext.success)
                        }
                    }
                }
            }
        }

        // Recognition & Safety Gate Thresholds
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "SAFETY GATE THRESHOLDS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Confidence threshold
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Min Recognition Confidence", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${settings.minConfidenceThreshold.toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.minConfidenceThreshold,
                            onValueChange = { v -> onUpdateSettings { it.copy(minConfidenceThreshold = v) } },
                            valueRange = 50f..100f,
                            modifier = Modifier.testTag("settings_confidence_slider")
                        )
                    }

                    // Cooldown period
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Cooldown Period Between Triggers", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${settings.cooldownSeconds} sec",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.cooldownSeconds.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(cooldownSeconds = v.toInt()) } },
                            valueRange = 0f..180f,
                            modifier = Modifier.testTag("settings_cooldown_slider")
                        )
                    }

                    // Duplicate suppression window
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Duplicate Trigger Guard Window", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${settings.duplicateWindowSeconds} sec",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.duplicateWindowSeconds.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(duplicateWindowSeconds = v.toInt()) } },
                            valueRange = 5f..300f,
                            modifier = Modifier.testTag("settings_duplicate_slider")
                        )
                    }
                }
            }
        }

        // General Editable Settings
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
                        text = "GENERAL & APPEARANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Default Currency Symbol", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("LKR", "USD", "INR", "EUR").forEach { curr ->
                                FilterChip(
                                    selected = settings.defaultCurrency == curr,
                                    onClick = { onUpdateSettings { it.copy(defaultCurrency = curr) } },
                                    label = { Text(curr) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Haptic Alert on Verified Match", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Vibrate when all conditions & safety gates pass",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.hapticOnMatch,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(hapticOnMatch = v) } },
                            modifier = Modifier.testTag("settings_haptic_switch")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Interface Theme", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ThemePreference.DARK to "Dark Telemetry",
                                ThemePreference.LIGHT to "Light Studio",
                                ThemePreference.SYSTEM to "System"
                            ).forEach { (pref, label) ->
                                FilterChip(
                                    selected = settings.themePreference == pref,
                                    onClick = { onUpdateSettings { it.copy(themePreference = pref) } },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Maintenance Actions
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ENGINE MAINTENANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onRestoreDemoRule,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_restore_demo_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add Default Priority Express Rule")
                    }
                    OutlinedButton(
                        onClick = onResetGuardCache,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Duplicate Cache & Cooldown")
                    }
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear All Execution Logs")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

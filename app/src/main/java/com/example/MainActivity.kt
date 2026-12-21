package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AnimatedActionPreviewDialog
import com.example.ui.screens.ConditionBuilderScreen
import com.example.ui.screens.ExecutionLogsScreen
import com.example.ui.screens.LiveTestingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ChatuwTheme
import com.example.viewmodel.ChatuwTab
import com.example.viewmodel.ChatuwViewModel
import androidx.compose.ui.platform.testTag

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChatuwAppRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatuwAppRoot(
    viewModel: ChatuwViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Support system back gesture returning to primary Builder tab
    BackHandler(enabled = uiState.selectedTab != ChatuwTab.BUILDER) {
        viewModel.selectTab(ChatuwTab.BUILDER)
    }

    ChatuwTheme(themePreference = uiState.settings.themePreference) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 680.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_chatuw_icon_fg_1797299220396),
                                        contentDescription = "Chatuw emblem",
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                    )
                                    Column {
                                        Text(
                                            text = "CHATUW",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (uiState.isEmergencyStopped) "ENGINE HALTED"
                                            else if (uiState.isLiveMonitorRunning) "LIVE SCANNER ACTIVE"
                                            else "MULTI-CONDITION ENGINE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (uiState.isEmergencyStopped) MaterialTheme.colorScheme.error
                                            else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            actions = {
                                // Persistent Global Emergency Stop (E-STOP) Button
                                Button(
                                    onClick = {
                                        if (uiState.isEmergencyStopped) {
                                            viewModel.resetEmergencyStop()
                                        } else {
                                            viewModel.triggerEmergencyStop()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (uiState.isEmergencyStopped) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        contentColor = if (uiState.isEmergencyStopped) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onError
                                        }
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .testTag("global_estop_button")
                                ) {
                                    Icon(
                                        if (uiState.isEmergencyStopped) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Warning,
                                        contentDescription = "Emergency Stop",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (uiState.isEmergencyStopped) "RE-ARM" else "E-STOP",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        )

                        // Emergency Stop Active Banner
                        AnimatedVisibility(visible = uiState.isEmergencyStopped) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = "EMERGENCY STOP ENGAGED — All recognition & action previews blocked.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = { viewModel.resetEmergencyStop() },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("banner_rearm_button")
                                    ) {
                                        Text("Re-Arm")
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            ChatuwTab.entries.forEach { tab ->
                                val selected = uiState.selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            ChatuwTab.entries.forEach { tab ->
                                val selected = uiState.selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentMod = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val prefs = androidx.compose.runtime.remember { ctx.getSharedPreferences("chatuw_ride_prefs", android.content.Context.MODE_PRIVATE) }
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${ctx.packageName}"))) }, modifier = Modifier.weight(1f)) { Text("Top") }
                        Button(onClick = { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:${ctx.packageName}"))) }, modifier = Modifier.weight(1f)) { Text("Sleep") }
                        Button(onClick = { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.weight(1f)) { Text("Access") }
                    }
                    Text("Spread: ${prefs.getInt("spread_px", 12)} px | Delay: ${prefs.getInt("delay_ms", 45)} ms")
                }
}
                        when (uiState.selectedTab) {
                            ChatuwTab.BUILDER -> ConditionBuilderScreen(
                                uiState = uiState,
                                onSelectRule = viewModel::selectRule,
                                onCreateRule = viewModel::createNewRule,
                                onDuplicateRule = viewModel::duplicateActiveRule,
                                onDeleteRule = viewModel::deleteActiveRule,
                                onUpdateRuleMeta = viewModel::updateRuleMeta,
                                onAddCondition = viewModel::addCondition,
                                onUpdateCondition = viewModel::updateCondition,
                                onToggleConditionOperator = viewModel::toggleConditionOperator,
                                onRemoveCondition = viewModel::removeCondition,
                                onAddActionStep = viewModel::addActionStep,
                                onUpdateActionStep = viewModel::updateActionStep,
                                onRemoveActionStep = viewModel::removeActionStep,
                                onMoveActionStep = viewModel::moveActionStep,
                                onOpenActionPreview = viewModel::openActionPreview,
                                onNavigateToLiveTest = { viewModel.selectTab(ChatuwTab.LIVE_TEST) },
                                modifier = contentMod
                            )
                            ChatuwTab.LIVE_TEST -> LiveTestingScreen(
                                uiState = uiState,
                                onUpdateInput = viewModel::updateLiveTestInput,
                                onRunEvaluation = { viewModel.runSingleEvaluation(logResult = true) },
                                onToggleLiveMonitor = viewModel::toggleLiveMonitor,
                                onAuthorizePending = viewModel::authorizePendingMatch,
                                onDeclinePending = viewModel::declinePendingMatch,
                                onOpenActionPreview = viewModel::openActionPreview,
                                onResetDuplicateCooldown = viewModel::resetDuplicateAndCooldownCache,
                                modifier = contentMod
                            )
                            ChatuwTab.LOGS -> ExecutionLogsScreen(
                                logs = uiState.logs,
                                onClearLogs = viewModel::clearLogs,
                                onBuildExportText = viewModel::buildExportLogsText,
                                modifier = contentMod
                            )
                            ChatuwTab.SETTINGS -> SettingsScreen(
                                settings = uiState.settings,
                                onUpdateSettings = viewModel::updateSettings,
                                onRestoreDemoRule = viewModel::restoreDefaultDemoRule,
                                onResetGuardCache = viewModel::resetDuplicateAndCooldownCache,
                                onClearLogs = viewModel::clearLogs,
                                modifier = contentMod
                            )
                        }
                    }
                }
            }

            // Animated Action Preview Modal
            val activeRule = uiState.activeRule
            if (uiState.showActionPreviewDialog && activeRule != null) {
                AnimatedActionPreviewDialog(
                    ruleName = activeRule.name,
                    actions = activeRule.actions,
                    onDismiss = viewModel::closeActionPreview,
                    onEmergencyStop = viewModel::triggerEmergencyStop
                )
            }
        }
    }
}

private fun tabIcon(tab: ChatuwTab, selected: Boolean) = when (tab) {
    ChatuwTab.BUILDER -> if (selected) Icons.Filled.AccountTree else Icons.Outlined.AccountTree
    ChatuwTab.LIVE_TEST -> if (selected) Icons.Filled.Radar else Icons.Outlined.Radar
    ChatuwTab.LOGS -> if (selected) Icons.Filled.History else Icons.Outlined.History
    ChatuwTab.SETTINGS -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
}
@Composable
fun QuickSystemAndSpreadBar(modifier: Modifier = Modifier) {
    val context = android.content.Context::class.java.let { androidx.compose.ui.platform.LocalContext.current }
    val prefs = androidx.compose.runtime.remember {
        context.getSharedPreferences("chatuw_ride_prefs", android.content.Context.MODE_PRIVATE)
    }

    var canOverlay by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(android.provider.Settings.canDrawOverlays(context))
    }
    var ignoreBattery by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            (context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager)
                .isIgnoringBatteryOptimizations(context.packageName)
        )
    }
    var spreadPx by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(prefs.getInt("spread_px", 12).toFloat())
    }
    var delayMs by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(prefs.getInt("delay_ms", 45).toFloat())
    }

    androidx.lifecycle.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        canOverlay = android.provider.Settings.canDrawOverlays(context)
        ignoreBattery = (context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)
    }

    androidx.compose.material3.Card(
        modifier = modifier
            .androidx.compose.foundation.layout.fillMaxWidth()
            .androidx.compose.foundation.layout.padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier.androidx.compose.foundation.layout.padding(12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier.androidx.compose.foundation.layout.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
            ) {
                androidx.compose.material3.Button(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}")
                            )
                        )
                    },
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                ) {
                    androidx.compose.material3.Text(if (canOverlay) "Top: ON" else "Top Appear")
                }

                androidx.compose.material3.Button(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                android.net.Uri.parse("package:${context.packageName}")
                            )
                        )
                    },
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                ) {
                    androidx.compose.material3.Text(if (ignoreBattery) "Batt: OFF" else "No Sleep")
                }

                androidx.compose.material3.Button(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        )
                    },
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                ) {
                    androidx.compose.material3.Text("Access.")
                }
            }

            androidx.compose.material3.Text("Jitter Spread: ${spreadPx.toInt()} px")
            androidx.compose.material3.Slider(
                value = spreadPx,
                onValueChange = {
                    spreadPx = it
                    prefs.edit().putInt("spread_px", it.toInt()).apply()
                },
                valueRange = 0f..40f
            )

            androidx.compose.material3.Text("Reaction Delay: ${delayMs.toInt()} ms")
            androidx.compose.material3.Slider(
                value = delayMs,
                onValueChange = {
                    delayMs = it
                    prefs.edit().putInt("delay_ms", it.toInt()).apply()
                },
                valueRange = 5f..250f
            )
        }
    }
}

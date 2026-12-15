package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ActionStep
import com.example.model.ActionStepType
import com.example.model.NormalizedRegion
import com.example.model.SampleImagePreset
import com.example.ui.theme.LocalChatuwColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun SampleOrUriImage(
    imageUri: String?,
    preset: SampleImagePreset,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (!imageUri.isNullOrBlank()) {
        AsyncImage(
            model = Uri.parse(imageUri),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val drawableRes = when (preset) {
            SampleImagePreset.DISPATCH_ROUTE -> R.drawable.img_sample_dispatch_card_1797299221526
            SampleImagePreset.RECEIPT_ALT -> R.drawable.img_sample_dispatch_alt_1797299238586
        }
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

private enum class RegionDragHandle {
    NONE, MOVE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

@Composable
fun TargetRegionSelectorCanvas(
    region: NormalizedRegion,
    onRegionChanged: (NormalizedRegion) -> Unit,
    backgroundUri: String?,
    backgroundPreset: SampleImagePreset,
    secondaryRegion: NormalizedRegion? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary
    val successColor = LocalChatuwColors.current.success
    var currentRegion by remember(region) { mutableStateOf(region) }
    var activeHandle by remember { mutableStateOf(RegionDragHandle.NONE) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .testTag("target_region_canvas")
        ) {
            SampleOrUriImage(
                imageUri = backgroundUri,
                preset = backgroundPreset,
                contentDescription = "Screen region preview backdrop",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                val r = currentRegion
                                val cornerTol = 0.11f
                                activeHandle = when {
                                    hypot(nx - r.left, ny - r.top) < cornerTol -> RegionDragHandle.TOP_LEFT
                                    hypot(nx - r.right, ny - r.top) < cornerTol -> RegionDragHandle.TOP_RIGHT
                                    hypot(nx - r.left, ny - r.bottom) < cornerTol -> RegionDragHandle.BOTTOM_LEFT
                                    hypot(nx - r.right, ny - r.bottom) < cornerTol -> RegionDragHandle.BOTTOM_RIGHT
                                    nx in r.left..r.right && ny in r.top..r.bottom -> RegionDragHandle.MOVE
                                    else -> RegionDragHandle.NONE
                                }
                            },
                            onDragEnd = {
                                activeHandle = RegionDragHandle.NONE
                                onRegionChanged(currentRegion.clamped())
                            },
                            onDragCancel = {
                                activeHandle = RegionDragHandle.NONE
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dx = dragAmount.x / size.width
                                val dy = dragAmount.y / size.height
                                val r = currentRegion
                                val updated = when (activeHandle) {
                                    RegionDragHandle.MOVE -> {
                                        val w = r.width
                                        val h = r.height
                                        val nl = (r.left + dx).coerceIn(0f, 1f - w)
                                        val nt = (r.top + dy).coerceIn(0f, 1f - h)
                                        NormalizedRegion(nl, nt, nl + w, nt + h)
                                    }
                                    RegionDragHandle.TOP_LEFT -> r.copy(
                                        left = (r.left + dx).coerceIn(0f, r.right - 0.12f),
                                        top = (r.top + dy).coerceIn(0f, r.bottom - 0.12f)
                                    )
                                    RegionDragHandle.TOP_RIGHT -> r.copy(
                                        right = (r.right + dx).coerceIn(r.left + 0.12f, 1f),
                                        top = (r.top + dy).coerceIn(0f, r.bottom - 0.12f)
                                    )
                                    RegionDragHandle.BOTTOM_LEFT -> r.copy(
                                        left = (r.left + dx).coerceIn(0f, r.right - 0.12f),
                                        bottom = (r.bottom + dy).coerceIn(r.top + 0.12f, 1f)
                                    )
                                    RegionDragHandle.BOTTOM_RIGHT -> r.copy(
                                        right = (r.right + dx).coerceIn(r.left + 0.12f, 1f),
                                        bottom = (r.bottom + dy).coerceIn(r.top + 0.12f, 1f)
                                    )
                                    RegionDragHandle.NONE -> r
                                }
                                currentRegion = updated.clamped()
                                onRegionChanged(currentRegion)
                            }
                        )
                    }
            ) {
                // Darken outside overlay
                drawRect(Color.Black.copy(alpha = 0.42f))

                // Telemetry grid lines
                val gridStepX = size.width / 6f
                val gridStepY = size.height / 4f
                for (i in 1..5) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.10f),
                        start = Offset(gridStepX * i, 0f),
                        end = Offset(gridStepX * i, size.height),
                        strokeWidth = 1f
                    )
                }
                for (j in 1..3) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.10f),
                        start = Offset(0f, gridStepY * j),
                        end = Offset(size.width, gridStepY * j),
                        strokeWidth = 1f
                    )
                }

                // Optional secondary region (e.g. candidate overlay in Live Test)
                if (secondaryRegion != null) {
                    val sLeft = secondaryRegion.left * size.width
                    val sTop = secondaryRegion.top * size.height
                    val sW = secondaryRegion.width * size.width
                    val sH = secondaryRegion.height * size.height
                    drawRect(
                        color = successColor.copy(alpha = 0.16f),
                        topLeft = Offset(sLeft, sTop),
                        size = Size(sW, sH)
                    )
                    drawRect(
                        color = successColor,
                        topLeft = Offset(sLeft, sTop),
                        size = Size(sW, sH),
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }

                // Active target region box
                val leftPx = currentRegion.left * size.width
                val topPx = currentRegion.top * size.height
                val wPx = currentRegion.width * size.width
                val hPx = currentRegion.height * size.height

                drawRect(
                    color = accentColor.copy(alpha = 0.18f),
                    topLeft = Offset(leftPx, topPx),
                    size = Size(wPx, hPx)
                )
                drawRect(
                    color = accentColor,
                    topLeft = Offset(leftPx, topPx),
                    size = Size(wPx, hPx),
                    style = Stroke(width = 2.5.dp.toPx())
                )

                // Corner drag handles
                val corners = listOf(
                    Offset(leftPx, topPx),
                    Offset(leftPx + wPx, topPx),
                    Offset(leftPx, topPx + hPx),
                    Offset(leftPx + wPx, topPx + hPx)
                )
                corners.forEach { pt ->
                    drawCircle(color = primaryColor, radius = 7.dp.toPx(), center = pt)
                    drawCircle(color = Color.Black, radius = 3.dp.toPx(), center = pt)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(
                    Locale.US,
                    "X: %.2f–%.2f  Y: %.2f–%.2f",
                    currentRegion.left,
                    currentRegion.right,
                    currentRegion.top,
                    currentRegion.bottom
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Drag corners or center",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private enum class GestureHandle { NONE, START, END }

@Composable
fun ActionSwipeEditorCanvas(
    step: ActionStep,
    onStepChanged: (ActionStep) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val successColor = LocalChatuwColors.current.success
    val cyanColor = MaterialTheme.colorScheme.secondary
    var currentStep by remember(step) { mutableStateOf(step) }
    var dragTarget by remember { mutableStateOf(GestureHandle.NONE) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .testTag("action_swipe_canvas_${step.id}")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(currentStep.type) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val nx = (offset.x / size.width).coerceIn(0.05f, 0.95f)
                                val ny = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                                dragTarget = if (currentStep.type == ActionStepType.CUSTOM_TAP) {
                                    GestureHandle.START
                                } else {
                                    val dStart = hypot(nx - currentStep.startX, ny - currentStep.startY)
                                    val dEnd = hypot(nx - currentStep.endX, ny - currentStep.endY)
                                    if (dStart <= dEnd) GestureHandle.START else GestureHandle.END
                                }
                            },
                            onDragEnd = {
                                dragTarget = GestureHandle.NONE
                                onStepChanged(currentStep)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dx = dragAmount.x / size.width
                                val dy = dragAmount.y / size.height
                                currentStep = when (dragTarget) {
                                    GestureHandle.START -> {
                                        val sx = (currentStep.startX + dx).coerceIn(0.05f, 0.95f)
                                        val sy = (currentStep.startY + dy).coerceIn(0.05f, 0.95f)
                                        if (currentStep.type == ActionStepType.CUSTOM_TAP) {
                                            currentStep.copy(startX = sx, startY = sy, endX = sx, endY = sy)
                                        } else {
                                            currentStep.copy(startX = sx, startY = sy)
                                        }
                                    }
                                    GestureHandle.END -> {
                                        val ex = (currentStep.endX + dx).coerceIn(0.05f, 0.95f)
                                        val ey = (currentStep.endY + dy).coerceIn(0.05f, 0.95f)
                                        currentStep.copy(endX = ex, endY = ey)
                                    }
                                    GestureHandle.NONE -> currentStep
                                }
                                onStepChanged(currentStep)
                            }
                        )
                    }
            ) {
                // Subtle screen wireframe grid
                for (i in 1..4) {
                    val x = size.width * (i / 5f)
                    drawLine(Color.White.copy(alpha = 0.06f), Offset(x, 0f), Offset(x, size.height), 1f)
                }
                for (j in 1..3) {
                    val y = size.height * (j / 4f)
                    drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, y), Offset(size.width, y), 1f)
                }

                val startPt = Offset(currentStep.startX * size.width, currentStep.startY * size.height)
                val endPt = Offset(currentStep.endX * size.width, currentStep.endY * size.height)

                if (currentStep.type == ActionStepType.CUSTOM_SWIPE) {
                    drawLine(
                        color = primaryColor,
                        start = startPt,
                        end = endPt,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Arrowhead
                    val angle = atan2((endPt.y - startPt.y).toDouble(), (endPt.x - startPt.x).toDouble())
                    val headLen = 14.dp.toPx()
                    val p1 = Offset(
                        (endPt.x - headLen * cos(angle - 0.5)).toFloat(),
                        (endPt.y - headLen * sin(angle - 0.5)).toFloat()
                    )
                    val p2 = Offset(
                        (endPt.x - headLen * cos(angle + 0.5)).toFloat(),
                        (endPt.y - headLen * sin(angle + 0.5)).toFloat()
                    )
                    val arrow = Path().apply {
                        moveTo(endPt.x, endPt.y)
                        lineTo(p1.x, p1.y)
                        moveTo(endPt.x, endPt.y)
                        lineTo(p2.x, p2.y)
                    }
                    drawPath(arrow, color = primaryColor, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))

                    // Start node
                    drawCircle(color = cyanColor, radius = 9.dp.toPx(), center = startPt)
                    drawCircle(color = Color.Black, radius = 3.5.dp.toPx(), center = startPt)
                    // End node
                    drawCircle(color = successColor, radius = 9.dp.toPx(), center = endPt)
                    drawCircle(color = Color.Black, radius = 3.5.dp.toPx(), center = endPt)
                } else {
                    // Tap target reticle
                    drawCircle(color = successColor.copy(alpha = 0.25f), radius = 22.dp.toPx(), center = startPt)
                    drawCircle(
                        color = successColor,
                        radius = 12.dp.toPx(),
                        center = startPt,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawCircle(color = primaryColor, radius = 4.5.dp.toPx(), center = startPt)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (currentStep.type == ActionStepType.CUSTOM_SWIPE) {
                    String.format(
                        Locale.US,
                        "Start (%.2f, %.2f) → End (%.2f, %.2f)",
                        currentStep.startX, currentStep.startY, currentStep.endX, currentStep.endY
                    )
                } else {
                    String.format(Locale.US, "Tap Point (%.2f, %.2f)", currentStep.startX, currentStep.startY)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Drag handles",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AnimatedActionPreviewDialog(
    ruleName: String,
    actions: List<ActionStep>,
    onDismiss: () -> Unit,
    onEmergencyStop: () -> Unit
) {
    val enabledActions = remember(actions) { actions.filter { it.enabled } }
    var activeIndex by remember { mutableIntStateOf(0) }
    var stepProgress by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(true) }
    var playbackKey by remember { mutableIntStateOf(0) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val cyanColor = MaterialTheme.colorScheme.secondary
    val successColor = LocalChatuwColors.current.success

    LaunchedEffect(playbackKey, isPlaying, enabledActions) {
        if (!isPlaying || enabledActions.isEmpty()) return@LaunchedEffect
        for (idx in enabledActions.indices) {
            activeIndex = idx
            val duration = enabledActions[idx].durationMs.coerceIn(250, 2500)
            val frames = 24
            val frameDelay = (duration / frames).coerceAtLeast(16).toLong()
            for (f in 0..frames) {
                stepProgress = f.toFloat() / frames.toFloat()
                delay(frameDelay)
            }
            delay(180L)
        }
        isPlaying = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .clip(RoundedCornerShape(22.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTION SEQUENCE PREVIEW",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = ruleName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_action_preview_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                }

                // Compliance notice banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LocalChatuwColors.current.infoContainer)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = LocalChatuwColors.current.info,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Safe Sandboxed Preview — No job is auto-accepted without explicit user action.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalChatuwColors.current.onInfoContainer
                    )
                }

                // Live animated phone canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    val currentAction = enabledActions.getOrNull(activeIndex)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw all swipe/tap trajectories faintly
                        enabledActions.forEachIndexed { idx, step ->
                            val isCurr = idx == activeIndex
                            val alpha = if (isCurr) 0.95f else 0.25f
                            val s = Offset(step.startX * size.width, step.startY * size.height)
                            val e = Offset(step.endX * size.width, step.endY * size.height)
                            when (step.type) {
                                ActionStepType.CUSTOM_SWIPE -> {
                                    drawLine(
                                        color = primaryColor.copy(alpha = alpha),
                                        start = s,
                                        end = e,
                                        strokeWidth = if (isCurr) 4.dp.toPx() else 2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    if (isCurr) {
                                        val currX = s.x + (e.x - s.x) * stepProgress
                                        val currY = s.y + (e.y - s.y) * stepProgress
                                        val pointer = Offset(currX, currY)
                                        drawLine(
                                            color = successColor,
                                            start = s,
                                            end = pointer,
                                            strokeWidth = 5.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                        drawCircle(
                                            color = primaryColor.copy(alpha = 0.28f),
                                            radius = 22.dp.toPx(),
                                            center = pointer
                                        )
                                        drawCircle(
                                            color = primaryColor,
                                            radius = 9.dp.toPx(),
                                            center = pointer
                                        )
                                    }
                                }
                                ActionStepType.CUSTOM_TAP -> {
                                    if (isCurr) {
                                        val rippleR = (10f + 34f * stepProgress).dp.toPx()
                                        drawCircle(
                                            color = successColor.copy(alpha = (1f - stepProgress).coerceIn(0f, 1f)),
                                            radius = rippleR,
                                            center = s,
                                            style = Stroke(width = 3.dp.toPx())
                                        )
                                    }
                                    drawCircle(
                                        color = successColor.copy(alpha = alpha),
                                        radius = 8.dp.toPx(),
                                        center = s
                                    )
                                }
                                ActionStepType.HAPTIC_ALERT -> {
                                    if (isCurr) {
                                        val pulse = (14f + 46f * stepProgress).dp.toPx()
                                        drawCircle(
                                            color = cyanColor.copy(alpha = (1f - stepProgress) * 0.7f),
                                            radius = pulse,
                                            center = Offset(size.width / 2f, size.height / 2f),
                                            style = Stroke(width = 3.dp.toPx())
                                        )
                                    }
                                }
                                ActionStepType.WAIT_DELAY -> Unit
                            }
                        }
                    }

                    // Active step pill overlay
                    if (currentAction != null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isPlaying) successColor else primaryColor)
                            )
                            Text(
                                text = "Step ${activeIndex + 1}/${enabledActions.size}: ${currentAction.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Step timeline progress
                if (enabledActions.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = {
                            val total = enabledActions.size.toFloat()
                            ((activeIndex + stepProgress) / total).coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        enabledActions.forEachIndexed { idx, step ->
                            val isActive = idx == activeIndex && isPlaying
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isActive) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${step.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${step.durationMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No enabled actions in this rule. Add a Swipe, Tap, Delay, or Alert step.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            activeIndex = 0
                            stepProgress = 0f
                            isPlaying = true
                            playbackKey++
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("replay_action_preview_button")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Replay")
                    }

                    Button(
                        onClick = onEmergencyStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_estop_button")
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("E-STOP")
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
            }
        }
    }
}

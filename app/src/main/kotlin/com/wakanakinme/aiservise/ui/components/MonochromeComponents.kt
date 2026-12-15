package com.wakanakinme.aiservise.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wakanakinme.aiservise.R
import com.wakanakinme.aiservise.firewall.FirewallAppItem
import com.wakanakinme.aiservise.firewall.FirewallApps
import com.wakanakinme.aiservise.record.RecorderMath
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun WakanaGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WakanaPalette.Black),
    ) {
        Image(
            painter = painterResource(R.drawable.app_bg_custom),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xA606080D),
                        Color(0x7406080D),
                        Color(0xAD05070B),
                    ),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x16FFFFFF), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.08f),
                    radius = size.maxDimension * 0.48f,
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.16f, size.height * 0.08f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x10CFD8E6), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.42f),
                    radius = size.maxDimension * 0.44f,
                ),
                radius = size.maxDimension * 0.44f,
                center = Offset(size.width * 0.88f, size.height * 0.42f),
            )
        }
        content()
    }
}

@Composable
fun WakanaCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            )
            .clip(shape)
            .background(Color(0xBA0C0F15))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        WakanaPalette.GlassFillTop,
                        WakanaPalette.GlassFillBottom,
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        WakanaPalette.GlassEdgeTop,
                        WakanaPalette.GlassEdgeBottom,
                    ),
                ),
                shape = shape,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .padding(horizontal = 24.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            WakanaPalette.GlassSheen,
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content,
        )
    }
}

@Composable
fun WakanaHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(vertical = 10.dp),
        thickness = 1.dp,
        color = WakanaPalette.Line,
    )
}

@Composable
fun WakanaSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
fun WakanaButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = MaterialTheme.shapes.extraLarge
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "wakanaBtnScale",
    )
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = shape,
            border = BorderStroke(1.dp, Color(0x66FFFFFF)),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFF3F5F8),
                contentColor = WakanaPalette.Black,
                disabledContainerColor = WakanaPalette.Dim,
                disabledContentColor = WakanaPalette.Mist,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = shape,
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(
                    colors = listOf(
                        WakanaPalette.GlassEdgeTop,
                        WakanaPalette.GlassEdgeBottom,
                    ),
                ),
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0x1EFFFFFF),
                contentColor = WakanaPalette.White,
                disabledContainerColor = Color(0x0CFFFFFF),
                disabledContentColor = WakanaPalette.Dim,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun WakanaSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    switchTestTag: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WakanaPalette.Black,
                checkedTrackColor = Color(0xFFF3F5F8),
                checkedBorderColor = Color(0x88FFFFFF),
                uncheckedThumbColor = WakanaPalette.Silver,
                uncheckedTrackColor = Color(0x22FFFFFF),
                uncheckedBorderColor = WakanaPalette.LineHi,
            ),
        )
    }
}

@Composable
fun WakanaStatusRow(
    title: String,
    subtitle: String?,
    ready: Boolean,
    fixLabel: String? = null,
    onFix: (() -> Unit)? = null,
    fixTestTag: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (ready) WakanaPalette.White else Color(0x33FFFFFF))
                .border(
                    width = 1.dp,
                    color = if (ready) WakanaPalette.White else WakanaPalette.LineHi,
                    shape = CircleShape,
                ),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
            }
        }
        if (!fixLabel.isNullOrEmpty() && onFix != null) {
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onFix,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, WakanaPalette.GlassEdgeTop),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0x22FFFFFF),
                    contentColor = WakanaPalette.White,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = (if (fixTestTag != null) Modifier.testTag(fixTestTag) else Modifier)
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = fixLabel,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
fun WakanaSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "seg",
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0x16FFFFFF))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        WakanaPalette.GlassEdgeTop,
                        WakanaPalette.GlassEdgeBottom,
                    ),
                ),
                shape = shape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFFF3F5F8) else Color.Transparent)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelected(index) },
                        )
                        .testTag("${testTagPrefix}_$index")
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        ),
                        color = if (selected) WakanaPalette.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun WakanaSliderRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    unit: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    sliderTestTag: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Slider(
            value = value.coerceIn(min, max).toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = WakanaPalette.White,
                activeTrackColor = WakanaPalette.White,
                inactiveTrackColor = WakanaPalette.Line,
            ),
            modifier = (if (sliderTestTag != null) Modifier.testTag(sliderTestTag) else Modifier)
                .weight(1f),
        )
        Text(
            text = "$value $unit",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
            textAlign = TextAlign.End,
            modifier = Modifier.width(58.dp),
        )
    }
}

@Composable
fun WakanaValueRow(
    title: String,
    subtitle: String?,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Row(
        modifier = (if (testTag != null) modifier.testTag(testTag) else modifier)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = WakanaPalette.Mist,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun WakanaInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun RingGauge(
    ok: Boolean,
    fps: Float,
    refreshHz: Float,
    modifier: Modifier = Modifier,
) {
    val label = if (ok) min(999, fps.roundToInt()).toString() else "–"
    val cd = if (ok) "$label fps" else "FPS belum tersedia"
    val maxHz = max(60f, refreshHz)
    val targetSweep = if (ok) (fps / maxHz).coerceIn(0f, 1f) * 270f else 0f
    val sweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "ringGaugeSweep",
    )

    Box(
        modifier = modifier
            .size(106.dp)
            .clip(CircleShape)
            .background(Color(0x12FFFFFF))
            .border(1.dp, WakanaPalette.GlassEdgeBottom, CircleShape)
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 6.dp.toPx()
            val inset = strokePx / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = WakanaPalette.TrackDim,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (sweep > 0f) {
                drawArc(
                    color = WakanaPalette.White,
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontSize = 31.sp,
                fontWeight = FontWeight.Light,
                color = if (ok) WakanaPalette.White else WakanaPalette.Mist,
            )
            Text(
                text = "fps",
                fontSize = 11.sp,
                color = WakanaPalette.Mist,
            )
        }
    }
}

@Composable
fun SparklineChart(
    data: List<Float>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
    ) {
        val w = size.width
        val h = size.height
        val pad = 2.dp.toPx()
        if (data.size < 2) {
            drawLine(
                color = WakanaPalette.Line,
                start = Offset(0f, h - pad),
                end = Offset(w, h - pad),
                strokeWidth = 1.dp.toPx(),
            )
            return@Canvas
        }
        var maxV = 60f
        for (v in data) if (v > maxV) maxV = v
        val linePath = Path()
        val fillPath = Path()
        data.forEachIndexed { idx, v ->
            val x = idx.toFloat() / (data.size - 1).toFloat() * w
            val y = h - pad - (v / maxV).coerceIn(0f, 1f) * (h - pad * 2f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x36FFFFFF), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = WakanaPalette.White,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun WakanaTextDialog(
    title: String,
    text: String,
    monospace: Boolean,
    copyable: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEB0E1117),
            border = BorderStroke(1.dp, WakanaPalette.GlassEdgeTop),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = if (monospace) {
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 18.sp,
                                )
                            } else {
                                MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (copyable) {
                        TextButton(
                            onClick = onShare,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dialog_share_button"),
                        ) {
                            Text("Bagikan", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(
                            onClick = onCopy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dialog_copy_button"),
                        ) {
                            Text("Salin", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dialog_close_button"),
                    ) {
                        Text("Tutup", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

data class ChoiceOption(
    val title: String,
    val desc: String? = null,
    val badge: String? = null,
    val enabled: Boolean = true,
)

@Composable
fun WakanaChoiceDialog(
    title: String,
    subtitle: String?,
    options: List<ChoiceOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 540.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEB0E1117),
            border = BorderStroke(1.dp, WakanaPalette.GlassEdgeTop),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Mist,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.forEachIndexed { index, op ->
                        val active = index == selectedIndex
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .then(
                                    if (op.enabled) {
                                        Modifier.clickable {
                                            onSelect(index)
                                            onDismiss()
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("choice_option_$index"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) Color(0x28FFFFFF) else Color(0x10FFFFFF),
                            border = BorderStroke(
                                1.dp,
                                if (active) WakanaPalette.HairBorderBright else WakanaPalette.Line,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (active) "●  ${op.title}" else "○  ${op.title}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                        ),
                                        color = if (op.enabled) MaterialTheme.colorScheme.onSurface else WakanaPalette.Dim,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!op.badge.isNullOrEmpty()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0x18FFFFFF),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        ) {
                                            Text(
                                                text = op.badge,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = WakanaPalette.Silver,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (!op.desc.isNullOrEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = op.desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (op.enabled) WakanaPalette.Mist else WakanaPalette.Dim,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                WakanaButton(
                    text = "Batal",
                    primary = false,
                    onClick = onDismiss,
                    modifier = Modifier.testTag("choice_cancel_button"),
                )
            }
        }
    }
}

@Composable
fun CustomSizeDialog(
    initialW: Int,
    initialH: Int,
    onSave: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var widthText by remember { mutableStateOf(initialW.toString()) }
    var heightText by remember { mutableStateOf(initialH.toString()) }
    var errorMsg by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEB0E1117),
            border = BorderStroke(1.dp, WakanaPalette.GlassEdgeTop),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Ukuran kustom",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Isi lebar dan tinggi dalam piksel (${RecorderMath.MIN_DIM} sampai ${RecorderMath.MAX_DIM}). Sisi yang lebih panjang dipasang searah sisi panjang layar. Bila rasionya berbeda dari layar, gambar mendapat bidang hitam di tepi. Angka disesuaikan dengan batas encoder HP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) widthText = it },
                        singleLine = true,
                        label = { Text("Lebar") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = wakanaFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_width_input"),
                    )
                    Text(
                        text = "×",
                        fontSize = 18.sp,
                        color = WakanaPalette.Mist,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) heightText = it },
                        singleLine = true,
                        label = { Text("Tinggi") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = wakanaFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_height_input"),
                    )
                }
                if (errorMsg.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    WakanaButton(
                        text = "Batal",
                        primary = false,
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_size_cancel"),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    WakanaButton(
                        text = "Simpan",
                        primary = true,
                        onClick = {
                            val cw = widthText.trim().toIntOrNull() ?: -1
                            val ch = heightText.trim().toIntOrNull() ?: -1
                            if (cw !in RecorderMath.MIN_DIM..RecorderMath.MAX_DIM ||
                                ch !in RecorderMath.MIN_DIM..RecorderMath.MAX_DIM
                            ) {
                                errorMsg = "Lebar dan tinggi harus ${RecorderMath.MIN_DIM} sampai ${RecorderMath.MAX_DIM} piksel."
                            } else {
                                onSave(cw, ch)
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_size_save"),
                    )
                }
            }
        }
    }
}

@Composable
fun AppPickerDialog(
    initialSelected: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var apps by remember { mutableStateOf<List<FirewallAppItem>>(emptyList()) }
    val selected = remember { mutableStateListOf<String>().apply { addAll(initialSelected) } }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { FirewallApps.loadLaunchable(context) }
        apps = loaded
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 540.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEB0E1117),
            border = BorderStroke(1.dp, WakanaPalette.GlassEdgeTop),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Selalu boleh online",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Aplikasi yang dicentang tetap bisa memakai internet walau Firewall aktif.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = WakanaPalette.White)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        apps.forEach { item ->
                            val isChecked = selected.contains(item.pkg)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .toggleable(
                                        value = isChecked,
                                        role = Role.Checkbox,
                                        onValueChange = { check ->
                                            if (check) {
                                                if (!selected.contains(item.pkg)) selected.add(item.pkg)
                                            } else {
                                                selected.remove(item.pkg)
                                            }
                                        },
                                    )
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = WakanaPalette.White,
                                        checkmarkColor = WakanaPalette.Black,
                                        uncheckedColor = WakanaPalette.Mist,
                                    ),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    WakanaButton(
                        text = "Batal",
                        primary = false,
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("app_picker_cancel"),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    WakanaButton(
                        text = "Simpan",
                        primary = true,
                        onClick = {
                            onSave(LinkedHashSet(selected))
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("app_picker_save"),
                    )
                }
            }
        }
    }
}

@Composable
fun wakanaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = WakanaPalette.White,
    unfocusedTextColor = WakanaPalette.White,
    focusedContainerColor = Color(0x22FFFFFF),
    unfocusedContainerColor = Color(0x14FFFFFF),
    focusedBorderColor = WakanaPalette.White,
    unfocusedBorderColor = WakanaPalette.LineHi,
    cursorColor = WakanaPalette.White,
    focusedLabelColor = WakanaPalette.Silver,
    unfocusedLabelColor = WakanaPalette.Mist,
)

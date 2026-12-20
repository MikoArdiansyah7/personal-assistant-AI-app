package com.wakanakinme.aiservise.launcher

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import com.wakanakinme.aiservise.launcher.DesktopWorkspaceStore.WorkspacePreset
import com.wakanakinme.aiservise.launcher.DesktopWorkspaceStore.WorkspaceSlot
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaHairline
import com.wakanakinme.aiservise.ui.components.WakanaSegmented
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import kotlin.math.roundToInt

private val QUICK_WORKSPACE_NAMES = listOf(
    "Nonton + Chat",
    "Kerja",
    "Riset",
    "Gaming",
)

private val SLOT_COLORS = listOf(
    Color(0xFF56B4FF),
    Color(0xFF5CE09A),
    Color(0xFFFFB86C),
    Color(0xFFFF8EC7),
    Color(0xFFB39DFF),
)

/**
 * Main dialog listing saved multi-window DeX Workspace presets with miniature visual previews
 * and one-tap launch, plus create/edit/delete controls.
 */
@Composable
fun DesktopWorkspaceDialog(
    allApps: List<LauncherAppEntry>,
    accentColor: Color,
    presets: List<WorkspacePreset>,
    onPresetsChanged: (List<WorkspacePreset>) -> Unit,
    onLaunchPreset: (WorkspacePreset) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val appByPkg = remember(allApps) { allApps.associateBy { it.packageName } }
    var editingPreset by remember { mutableStateOf<WorkspacePreset?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

    if (creatingNew || editingPreset != null) {
        DesktopWorkspaceEditorDialog(
            initial = editingPreset,
            allApps = allApps,
            accentColor = accentColor,
            onSave = { saved ->
                val updated = DesktopWorkspaceStore.upsert(context, saved)
                onPresetsChanged(updated)
                creatingNew = false
                editingPreset = null
                Toast.makeText(context, "Workspace \"${saved.name}\" disimpan", Toast.LENGTH_SHORT).show()
            },
            onDismiss = {
                creatingNew = false
                editingPreset = null
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF510141C),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewQuilt,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Workspace Multi-Jendela (${presets.size}/${DesktopWorkspaceStore.MAX_PRESETS})",
                    color = WakanaPalette.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Simpan kombinasi 1–5 aplikasi lengkap dengan posisi jendela rapi, lalu buka semuanya sekaligus dalam 1 ketukan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WakanaPalette.Mist,
                )

                if (presets.isEmpty()) {
                    Surface(
                        color = Color(0x14FFFFFF),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x26FFFFFF)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Belum ada preset Workspace tersimpan",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = WakanaPalette.White,
                            )
                            Text(
                                text = "Contoh: Nonton + Chat (Fokus 65/35) atau Kerja (Kiri–Kanan 50/50).",
                                fontSize = 11.sp,
                                color = WakanaPalette.Mist,
                            )
                            WakanaButton(
                                text = "+ Buat Workspace Pertama",
                                primary = true,
                                onClick = { creatingNew = true },
                                modifier = Modifier.testTag("desktop_workspace_create_empty_btn"),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(presets, key = { _, p -> p.id }) { _, preset ->
                            WorkspacePresetCard(
                                preset = preset,
                                appByPkg = appByPkg,
                                accentColor = accentColor,
                                onLaunch = {
                                    onDismiss()
                                    onLaunchPreset(preset)
                                },
                                onTogglePinDesktop = {
                                    val updated = DesktopWorkspaceStore.upsert(
                                        context,
                                        preset.copy(pinnedDesktop = !preset.pinnedDesktop),
                                    )
                                    onPresetsChanged(updated)
                                },
                                onTogglePinTaskbar = {
                                    val updated = DesktopWorkspaceStore.upsert(
                                        context,
                                        preset.copy(pinnedTaskbar = !preset.pinnedTaskbar),
                                    )
                                    onPresetsChanged(updated)
                                },
                                onEdit = { editingPreset = preset },
                                onDelete = {
                                    val updated = DesktopWorkspaceStore.delete(context, preset.id)
                                    onPresetsChanged(updated)
                                    Toast.makeText(
                                        context,
                                        "Workspace \"${preset.name}\" dihapus",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (presets.isNotEmpty() && presets.size < DesktopWorkspaceStore.MAX_PRESETS) {
                TextButton(
                    onClick = { creatingNew = true },
                    modifier = Modifier.testTag("desktop_workspace_add_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buat Baru", color = accentColor)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = WakanaPalette.Mist)
            }
        },
    )
}

@Composable
private fun WorkspacePresetCard(
    preset: WorkspacePreset,
    appByPkg: Map<String, LauncherAppEntry>,
    accentColor: Color,
    onLaunch: () -> Unit,
    onTogglePinDesktop: () -> Unit,
    onTogglePinTaskbar: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val layoutLabel = DesktopWorkspaceStore.LAYOUT_LABELS.getOrElse(preset.layout) { "Kiri–Kanan" }
    Surface(
        color = Color(0x16FFFFFF),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLaunch)
            .testTag("desktop_workspace_card_${preset.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WorkspaceMiniPreview(
                layout = preset.layout,
                slots = preset.slots,
                appByPkg = appByPkg,
                selectedSlotIdx = -1,
                modifier = Modifier
                    .width(96.dp)
                    .height(58.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = preset.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WakanaPalette.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$layoutLabel · ${preset.slots.size} aplikasi",
                    fontSize = 11.sp,
                    color = WakanaPalette.Mist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val labels = preset.slots.mapNotNull { s ->
                    appByPkg[s.packageName]?.label ?: s.label.ifBlank { null }
                }
                if (labels.isNotEmpty()) {
                    Text(
                        text = labels.joinToString(" + "),
                        fontSize = 10.sp,
                        color = accentColor.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PinToggleChip(
                        label = "Desktop",
                        pinned = preset.pinnedDesktop,
                        accentColor = accentColor,
                        onClick = onTogglePinDesktop,
                        testTag = "desktop_workspace_pin_desk_${preset.id}",
                    )
                    PinToggleChip(
                        label = "Taskbar",
                        pinned = preset.pinnedTaskbar,
                        accentColor = accentColor,
                        onClick = onTogglePinTaskbar,
                        testTag = "desktop_workspace_pin_bar_${preset.id}",
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onLaunch,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("desktop_workspace_launch_${preset.id}"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.24f))
                            .border(1.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Buka Workspace ${preset.name}",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("desktop_workspace_edit_${preset.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit Workspace ${preset.name}",
                        tint = WakanaPalette.Mist,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("desktop_workspace_delete_${preset.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus Workspace ${preset.name}",
                        tint = Color(0xFFFF8F8F),
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceMiniPreview(
    layout: Int,
    slots: List<WorkspaceSlot>,
    appByPkg: Map<String, LauncherAppEntry>,
    selectedSlotIdx: Int,
    onSelectSlot: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val norms = remember(layout, slots) {
        DesktopWorkspaceStore.computeNormRects(layout, slots)
    }
    Surface(
        color = Color(0xFF0A0D14),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color(0x38FFFFFF)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val aw = maxWidth
                val ah = maxHeight
                norms.forEachIndexed { idx, r ->
                    val slot = slots.getOrNull(idx) ?: return@forEachIndexed
                    val c = SLOT_COLORS[idx % SLOT_COLORS.size]
                    val isSelected = idx == selectedSlotIdx
                    val icon = appByPkg[slot.packageName]?.icon
                    Box(
                        modifier = Modifier
                            .offset(x = r.leftF * aw, y = r.topF * ah)
                            .width((r.widthF * aw).coerceAtLeast(10.dp))
                            .height((r.heightF * ah).coerceAtLeast(10.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.copy(alpha = if (isSelected) 0.34f else 0.18f))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) c else c.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(4.dp),
                            )
                            .then(
                                if (onSelectSlot != null) {
                                    Modifier.clickable { onSelectSlot(idx) }
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = slot.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = WakanaPalette.White,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            // Mini taskbar strip representation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0x38FFFFFF)),
            )
        }
    }
}

@Composable
private fun DesktopWorkspaceEditorDialog(
    initial: WorkspacePreset?,
    allApps: List<LauncherAppEntry>,
    accentColor: Color,
    onSave: (WorkspacePreset) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val appByPkg = remember(allApps) { allApps.associateBy { it.packageName } }

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var layout by remember { mutableIntStateOf(initial?.layout ?: DesktopWorkspaceStore.LAYOUT_FOCUS) }
    var slots by remember { mutableStateOf(initial?.slots ?: emptyList()) }
    var selectedSlotIdx by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    val filteredApps = remember(allApps, search) {
        val q = search.trim()
        if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    fun applyTemplateForCustomIfNeeded(nextLayout: Int) {
        if (nextLayout == DesktopWorkspaceStore.LAYOUT_CUSTOM && layout != DesktopWorkspaceStore.LAYOUT_CUSTOM && slots.isNotEmpty()) {
            // Seed custom sliders from current layout rects so the user starts from a clean arrangement
            val seeded = DesktopWorkspaceStore.computeNormRects(layout, slots)
            slots = slots.mapIndexed { idx, s ->
                val nr = seeded.getOrNull(idx) ?: return@mapIndexed s
                s.copy(leftF = nr.leftF, topF = nr.topF, widthF = nr.widthF, heightF = nr.heightF)
            }
        }
        layout = nextLayout
    }

    fun toggleApp(app: LauncherAppEntry) {
        val existingIdx = slots.indexOfFirst { it.packageName == app.packageName }
        if (existingIdx >= 0) {
            val next = slots.toMutableList().apply { removeAt(existingIdx) }
            slots = next
            selectedSlotIdx = selectedSlotIdx.coerceIn(0, (next.size - 1).coerceAtLeast(0))
        } else {
            if (slots.size >= DesktopWorkspaceStore.MAX_APPS_PER_PRESET) {
                Toast.makeText(
                    context,
                    "Maksimal ${DesktopWorkspaceStore.MAX_APPS_PER_PRESET} aplikasi per Workspace",
                    Toast.LENGTH_SHORT,
                ).show()
                return
            }
            val next = slots + WorkspaceSlot(
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
            )
            slots = next
            selectedSlotIdx = next.lastIndex
        }
    }

    fun moveSlot(idx: Int, delta: Int) {
        val target = idx + delta
        if (idx !in slots.indices || target !in slots.indices) return
        val mutable = slots.toMutableList()
        val tmp = mutable[idx]
        mutable[idx] = mutable[target]
        mutable[target] = tmp
        slots = mutable
        selectedSlotIdx = target
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF510141C),
        title = {
            Text(
                text = if (initial == null) "Buat Workspace DeX" else "Edit Workspace DeX",
                color = WakanaPalette.White,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 24) name = it },
                    singleLine = true,
                    label = { Text("Nama Workspace") },
                    placeholder = { Text("Mis. Nonton + Chat") },
                    colors = wakanaFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("desktop_workspace_name_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QUICK_WORKSPACE_NAMES.forEach { presetName ->
                        Surface(
                            color = if (name == presetName) accentColor.copy(alpha = 0.24f) else Color(0x14FFFFFF),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(
                                1.dp,
                                if (name == presetName) accentColor.copy(alpha = 0.7f) else Color(0x28FFFFFF),
                            ),
                            modifier = Modifier.clickable { name = presetName },
                        ) {
                            Text(
                                text = presetName,
                                fontSize = 11.sp,
                                color = if (name == presetName) accentColor else WakanaPalette.Mist,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                WakanaSegmented(
                    options = DesktopWorkspaceStore.LAYOUT_LABELS,
                    selectedIndex = layout,
                    onSelected = ::applyTemplateForCustomIfNeeded,
                )

                // Live miniature desktop monitor preview
                WorkspaceMiniPreview(
                    layout = layout,
                    slots = slots,
                    appByPkg = appByPkg,
                    selectedSlotIdx = selectedSlotIdx.coerceIn(0, (slots.size - 1).coerceAtLeast(0)),
                    onSelectSlot = { idx -> selectedSlotIdx = idx },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp),
                )

                // Ordered selected apps strip (swap Slot #1/#2 etc.)
                if (slots.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Urutan Jendela (${slots.size}/${DesktopWorkspaceStore.MAX_APPS_PER_PRESET}) — #1 utama/kiri",
                            fontSize = 11.sp,
                            color = WakanaPalette.Mist,
                        )
                        slots.forEachIndexed { idx, slot ->
                            val isSel = idx == selectedSlotIdx
                            val badgeColor = SLOT_COLORS[idx % SLOT_COLORS.size]
                            val app = appByPkg[slot.packageName]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) badgeColor.copy(alpha = 0.14f) else Color(0x0EFFFFFF))
                                    .border(
                                        1.dp,
                                        if (isSel) badgeColor.copy(alpha = 0.6f) else Color(0x1CFFFFFF),
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable { selectedSlotIdx = idx }
                                    .padding(start = 8.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                if (app != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = app?.label ?: slot.label.ifBlank { slot.packageName },
                                    fontSize = 12.sp,
                                    color = WakanaPalette.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { moveSlot(idx, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Naikkan urutan jendela",
                                        tint = if (idx > 0) WakanaPalette.White else Color(0x44FFFFFF),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { moveSlot(idx, 1) },
                                    enabled = idx < slots.lastIndex,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Turunkan urutan jendela",
                                        tint = if (idx < slots.lastIndex) WakanaPalette.White else Color(0x44FFFFFF),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Custom geometry sliders for selected window slot
                    if (layout == DesktopWorkspaceStore.LAYOUT_CUSTOM) {
                        val active = slots.getOrNull(selectedSlotIdx)
                        if (active != null) {
                            Surface(
                                color = Color(0x14FFFFFF),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Posisi Jendela #${selectedSlotIdx + 1} (${active.label.ifBlank { active.packageName }})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SLOT_COLORS[selectedSlotIdx % SLOT_COLORS.size],
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    NormSliderRow(
                                        label = "Geser X",
                                        value = active.leftF,
                                        range = 0f..(1f - active.widthF).coerceAtLeast(0.05f),
                                        accentColor = accentColor,
                                        onValueChange = { v ->
                                            slots = slots.toMutableList().also {
                                                it[selectedSlotIdx] = active.copy(leftF = v)
                                            }
                                        },
                                    )
                                    NormSliderRow(
                                        label = "Geser Y",
                                        value = active.topF,
                                        range = 0f..(1f - active.heightF).coerceAtLeast(0.05f),
                                        accentColor = accentColor,
                                        onValueChange = { v ->
                                            slots = slots.toMutableList().also {
                                                it[selectedSlotIdx] = active.copy(topF = v)
                                            }
                                        },
                                    )
                                    NormSliderRow(
                                        label = "Lebar",
                                        value = active.widthF,
                                        range = 0.22f..1f,
                                        accentColor = accentColor,
                                        onValueChange = { v ->
                                            slots = slots.toMutableList().also {
                                                val maxLx = (1f - v).coerceAtLeast(0f)
                                                it[selectedSlotIdx] = active.copy(
                                                    widthF = v,
                                                    leftF = active.leftF.coerceAtMost(maxLx),
                                                )
                                            }
                                        },
                                    )
                                    NormSliderRow(
                                        label = "Tinggi",
                                        value = active.heightF,
                                        range = 0.26f..1f,
                                        accentColor = accentColor,
                                        onValueChange = { v ->
                                            slots = slots.toMutableList().also {
                                                val maxTy = (1f - v).coerceAtLeast(0f)
                                                it[selectedSlotIdx] = active.copy(
                                                    heightF = v,
                                                    topF = active.topF.coerceAtMost(maxTy),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                WakanaHairline()

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    placeholder = { Text("Cari & centang aplikasi…") },
                    colors = wakanaFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                val selectedSet = remember(slots) { slots.map { it.packageName }.toSet() }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    filteredApps.forEach { app ->
                        val checked = app.packageName in selectedSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { toggleApp(app) }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = accentColor),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Image(
                                bitmap = app.icon,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = app.label,
                                fontSize = 13.sp,
                                color = WakanaPalette.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = WakanaPalette.Mist)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (slots.isEmpty()) {
                        Toast.makeText(context, "Pilih minimal 1 aplikasi", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    val finalName = name.trim().ifBlank {
                        when {
                            slots.size == 1 -> slots[0].label.ifBlank { "Workspace" }
                            else -> "${slots[0].label.take(10)} + ${slots.size - 1}"
                        }
                    }
                    onSave(
                        WorkspacePreset(
                            id = initial?.id ?: java.util.UUID.randomUUID().toString().take(8),
                            name = finalName.take(24),
                            layout = layout,
                            slots = slots,
                            pinnedDesktop = initial?.pinnedDesktop ?: false,
                            pinnedTaskbar = initial?.pinnedTaskbar ?: false,
                        ),
                    )
                },
                modifier = Modifier.testTag("desktop_workspace_save_btn"),
            ) {
                Text("Simpan", color = accentColor, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun NormSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = WakanaPalette.Mist,
            modifier = Modifier.widthIn(min = 46.dp),
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color(0x33FFFFFF),
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${(value * 100f).roundToInt()}%",
            fontSize = 10.sp,
            color = WakanaPalette.White,
            modifier = Modifier.width(32.dp),
        )
    }
}

@Composable
private fun PinToggleChip(
    label: String,
    pinned: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = if (pinned) accentColor.copy(alpha = 0.24f) else Color(0x14FFFFFF),
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(
            1.dp,
            if (pinned) accentColor.copy(alpha = 0.72f) else Color(0x28FFFFFF),
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = if (pinned) accentColor else WakanaPalette.Mist,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (pinned) FontWeight.SemiBold else FontWeight.Normal,
                color = if (pinned) accentColor else WakanaPalette.Mist,
            )
        }
    }
}

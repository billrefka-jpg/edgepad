package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.EdgePadApplication
import com.example.data.local.LauncherPadEntity
import com.example.data.local.PadSlotEntity
import com.example.data.local.PadWithSlots
import com.example.data.model.InstalledAppInfo
import com.example.data.model.SlotActionType
import com.example.data.model.SystemShortcutAction
import com.example.ui.EdgePadUiState
import com.example.ui.components.SlotIconBadge
import com.example.ui.components.systemActionIcon
import com.example.ui.theme.PadAccentOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PadsScreen(
    uiState: EdgePadUiState,
    onSelectPad: (Long) -> Unit,
    onCreatePad: (String, Int, Int, Long) -> Unit,
    onUpdatePad: (LauncherPadEntity) -> Unit,
    onDeletePad: (Long) -> Unit,
    onAssignSlot: (Long, Int, SlotActionType, String, String, String, Long) -> Unit,
    onClearSlot: (Long, Int) -> Unit,
    onTestPad: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePadDialog by remember { mutableStateOf(false) }
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }

    val selectedPadWithSlots = uiState.padsWithSlots.firstOrNull { it.pad.id == uiState.selectedPadId }
        ?: uiState.padsWithSlots.firstOrNull()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pads & Slots",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tap any tile to assign apps, tools, or nested Sub-Pads",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCreatePadDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("create_pad_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Pad")
                    }
                }
            }

            // Pad Selector Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.padsWithSlots.forEach { item ->
                        val isSelected = item.pad.id == selectedPadWithSlots?.pad?.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectPad(item.pad.id) },
                            label = { Text(item.pad.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(item.pad.accentColorHex))
                                )
                            },
                            modifier = Modifier.testTag("select_pad_chip_${item.pad.id}")
                        )
                    }
                }
            }

            selectedPadWithSlots?.let { padWithSlots ->
                val pad = padWithSlots.pad
                val accent = Color(pad.accentColorHex)
                val slotMap = padWithSlots.slots.associateBy { it.slotIndex }

                // Pad Layout & Color Bar
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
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
                                Text(
                                    text = "${pad.name} (${pad.rows}×${pad.columns})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onTestPad(pad.id) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("test_pad_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Preview")
                                    }
                                    if (!pad.isDefault) {
                                        IconButton(
                                            onClick = { onDeletePad(pad.id) },
                                            modifier = Modifier.testTag("delete_pad_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete pad",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }

                            // Grid dimensions
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Grid:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf(3 to 3, 3 to 4, 4 to 4).forEach { (r, c) ->
                                    FilterChip(
                                        selected = pad.rows == r && pad.columns == c,
                                        onClick = { onUpdatePad(pad.copy(rows = r, columns = c)) },
                                        label = { Text("${r}×${c}") },
                                        modifier = Modifier.testTag("grid_size_${r}x${c}")
                                    )
                                }
                            }

                            // Accent palette
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Accent:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                PadAccentOptions.forEach { colorHex ->
                                    val isChosen = pad.accentColorHex == colorHex
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(colorHex))
                                            .border(
                                                width = if (isChosen) 3.dp else 0.dp,
                                                color = if (isChosen) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { onUpdatePad(pad.copy(accentColorHex = colorHex)) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Visual Grid Slot Editor
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (r in 0 until pad.rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    for (c in 0 until pad.columns) {
                                        val idx = r * pad.columns + c
                                        val slot = slotMap[idx]
                                        Surface(
                                            onClick = { editingSlotIndex = idx },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (slot != null) {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (slot != null) {
                                                    Color(slot.badgeColorHex).copy(alpha = 0.45f)
                                                } else {
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .testTag("pad_slot_$idx")
                                        ) {
                                            if (slot != null) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(6.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    SlotIconBadge(
                                                        slot = slot,
                                                        isTorchOn = uiState.isTorchOn,
                                                        size = 34.dp
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = slot.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = "Assign slot ${idx + 1}",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePadDialog) {
        CreatePadDialog(
            onDismiss = { showCreatePadDialog = false },
            onCreate = { name, rows, cols, colorHex ->
                onCreatePad(name, rows, cols, colorHex)
                showCreatePadDialog = false
            }
        )
    }

    val activePad = selectedPadWithSlots?.pad
    val activeSlotIdx = editingSlotIndex
    if (activePad != null && activeSlotIdx != null) {
        val currentSlot = selectedPadWithSlots.slots.firstOrNull { it.slotIndex == activeSlotIdx }
        SlotAssignmentSheet(
            slotIndex = activeSlotIdx,
            existingSlot = currentSlot,
            installedApps = uiState.installedApps,
            otherPads = uiState.padsWithSlots.filter { it.pad.id != activePad.id },
            onDismiss = { editingSlotIndex = null },
            onAssign = { type, label, target, iconKey, colorHex ->
                onAssignSlot(activePad.id, activeSlotIdx, type, label, target, iconKey, colorHex)
                editingSlotIndex = null
            },
            onClear = {
                onClearSlot(activePad.id, activeSlotIdx)
                editingSlotIndex = null
            }
        )
    }
}

@Composable
private fun CreatePadDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Int, Int, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }
    var accent by remember { mutableLongStateOf(PadAccentOptions.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Launcher Pad") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Pad Name") },
                    placeholder = { Text("e.g. Media & Social") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_pad_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3 to 3, 3 to 4, 4 to 4).forEach { (r, c) ->
                        FilterChip(
                            selected = rows == r && cols == c,
                            onClick = {
                                rows = r
                                cols = c
                            },
                            label = { Text("${r}×${c}") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PadAccentOptions.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (accent == hex) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { accent = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.ifBlank { "Custom Pad" }, rows, cols, accent) },
                modifier = Modifier.testTag("confirm_create_pad_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlotAssignmentSheet(
    slotIndex: Int,
    existingSlot: PadSlotEntity?,
    installedApps: List<InstalledAppInfo>,
    otherPads: List<PadWithSlots>,
    onDismiss: () -> Unit,
    onAssign: (SlotActionType, String, String, String, Long) -> Unit,
    onClear: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var customLabel by remember { mutableStateOf("") }
    var customTarget by remember { mutableStateOf("") }
    var isDialMode by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val appsRepo = remember(context) {
        (context.applicationContext as EdgePadApplication).installedAppsRepository
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 560.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Assign Slot #${slotIndex + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (existingSlot != null) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("clear_slot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Apps") },
                    icon = { Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Actions") },
                    icon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Web/Dial") },
                    icon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Sub-Pad") },
                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedTab) {
                0 -> {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search installed apps...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_search_input")
                    )
                    val filtered = remember(installedApps, searchQuery) {
                        if (searchQuery.isBlank()) installedApps
                        else installedApps.filter {
                            it.label.contains(searchQuery, ignoreCase = true) ||
                                it.packageName.contains(searchQuery, ignoreCase = true)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val bmp = remember(app.packageName) {
                                appsRepo.getAppBitmap(app.packageName)?.asImageBitmap()
                            }
                            Surface(
                                onClick = {
                                    onAssign(
                                        SlotActionType.APP,
                                        app.label,
                                        app.packageName,
                                        "",
                                        0xFF2EE6D6L
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pick_app_${app.packageName}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Apps, contentDescription = app.label)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(SystemShortcutAction.entries) { action ->
                            Surface(
                                onClick = {
                                    onAssign(
                                        SlotActionType.SYSTEM_ACTION,
                                        action.label,
                                        action.key,
                                        action.key,
                                        0xFF60A5FAL
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = systemActionIcon(action),
                                        contentDescription = action.label,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = action.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isDialMode,
                                onClick = { isDialMode = false },
                                label = { Text("Web Bookmark") },
                                leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            FilterChip(
                                selected = isDialMode,
                                onClick = { isDialMode = true },
                                label = { Text("Quick Dial") },
                                leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                        OutlinedTextField(
                            value = customLabel,
                            onValueChange = { customLabel = it },
                            label = { Text("Label") },
                            placeholder = { Text(if (isDialMode) "e.g. Home" else "e.g. Hacker News") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = customTarget,
                            onValueChange = { customTarget = it },
                            label = { Text(if (isDialMode) "Phone Number" else "Website URL") },
                            placeholder = { Text(if (isDialMode) "+1 555 0199" else "https://news.ycombinator.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (customTarget.isNotBlank()) {
                                    onAssign(
                                        if (isDialMode) SlotActionType.DIAL_CONTACT else SlotActionType.URL,
                                        customLabel.ifBlank { if (isDialMode) "Call" else "Link" },
                                        customTarget.trim(),
                                        if (isDialMode) "DIAL" else "WEB",
                                        if (isDialMode) 0xFF34D399L else 0xFFA78BFAL
                                    )
                                }
                            },
                            enabled = customTarget.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Shortcut")
                        }
                    }
                }

                3 -> {
                    if (otherPads.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Create a second Pad first to link it as a nested Sub-Pad.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(otherPads, key = { it.pad.id }) { target ->
                                Surface(
                                    onClick = {
                                        onAssign(
                                            SlotActionType.SUB_PAD,
                                            target.pad.name,
                                            target.pad.id.toString(),
                                            "SUB_PAD",
                                            target.pad.accentColorHex
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(Color(target.pad.accentColorHex))
                                        )
                                        Column {
                                            Text(
                                                text = target.pad.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${target.pad.rows}×${target.pad.columns} • ${target.slots.size} slots",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

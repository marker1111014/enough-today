package app.finitude.ledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.finitude.ledger.data.local.ProjectCategory
import app.finitude.ledger.data.local.ProjectEntity
import app.finitude.ledger.data.local.TaskBucket
import app.finitude.ledger.data.local.TaskEntity
import app.finitude.ledger.domain.FinitudeRules
import app.finitude.ledger.ui.FinitudeUiState
import app.finitude.ledger.ui.components.BoundaryBanner

@Composable
fun LimitsScreen(
    uiState: FinitudeUiState,
    onOpenSettings: () -> Unit,
    onAddClosedTask: (String) -> Unit,
    onAddOpenTask: (String) -> Unit,
    onAddWaitingTask: (String) -> Unit,
    onCompleteClosedTask: (Long) -> Unit,
    onMoveTask: (Long, TaskBucket) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onAddProject: (String, ProjectCategory, Boolean) -> Unit,
    onActivateProject: (Long) -> Unit,
    onCompleteProject: (Long) -> Unit,
    onDeferProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var closedInput by rememberSaveable { mutableStateOf("") }
    var openInput by rememberSaveable { mutableStateOf("") }
    var waitingInput by rememberSaveable { mutableStateOf("") }

    var showDeferredProjects by rememberSaveable { mutableStateOf(false) }
    var showWaitingSection by rememberSaveable { mutableStateOf(false) }
    var showOpenSection by rememberSaveable { mutableStateOf(false) }
    var showNewProjectDialog by rememberSaveable { mutableStateOf(false) }

    val closedCount = uiState.closedTasks.size
    val isClosedFull = closedCount >= FinitudeRules.MAX_CLOSED_LIST_SIZE

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Time Boundary Banner
        item(key = "boundary_banner") {
            BoundaryBanner(
                snapshot = uiState.boundarySnapshot,
                onAdjustBoundaryClick = onOpenSettings
            )
        }

        // 2. Serializing Active Projects (Max 1 Work + 1 Life)
        item(key = "active_projects") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "按部就班：大計畫一次做一個",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "最多同時推進 1 個工作計畫 ＋ 1 個生活計畫",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showNewProjectDialog = true }) {
                            Text("+ 新計畫")
                        }
                    }

                    ActiveProjectSlotCard(
                        categoryLabel = "工作主線 (1/1)",
                        project = uiState.activeWorkProject,
                        onComplete = { uiState.activeWorkProject?.let { onCompleteProject(it.id) } },
                        onDefer = { uiState.activeWorkProject?.let { onDeferProject(it.id) } },
                        onPickFromBacklog = { showDeferredProjects = true }
                    )

                    ActiveProjectSlotCard(
                        categoryLabel = "生活主線 (1/1)",
                        project = uiState.activeLifeProject,
                        onComplete = { uiState.activeLifeProject?.let { onCompleteProject(it.id) } },
                        onDefer = { uiState.activeLifeProject?.let { onDeferProject(it.id) } },
                        onPickFromBacklog = { showDeferredProjects = true }
                    )

                    // Collapsible Deferred Projects (Backlog)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDeferredProjects = !showDeferredProjects }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "刻意拖延的大計畫庫（${uiState.deferredProjects.size}）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showDeferredProjects) {
                                    Icons.Filled.KeyboardArrowUp
                                } else {
                                    Icons.Filled.KeyboardArrowDown
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (showDeferredProjects) {
                        if (uiState.deferredProjects.isEmpty()) {
                            Text(
                                text = "目前沒有延後中的大計畫。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.deferredProjects.forEach { proj ->
                                    DeferredProjectRow(
                                        project = proj,
                                        onActivate = { onActivateProject(proj.id) },
                                        onDelete = { onDeleteProject(proj.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Closed List Header & Add Bar (Max 10)
        item(key = "closed_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "限制清單 Closed List",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isClosedFull) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = "$closedCount / ${FinitudeRules.MAX_CLOSED_LIST_SIZE} 定額",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // 10-slot visual capacity meter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(FinitudeRules.MAX_CLOSED_LIST_SIZE) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (index < closedCount) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    }
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = closedInput,
                        onValueChange = { closedInput = it },
                        placeholder = {
                            Text(
                                text = if (isClosedFull) "已滿 10 項，建議先放入開放清單" else "加入定額限制任務...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (closedInput.isNotBlank()) {
                                    onAddClosedTask(closedInput)
                                    closedInput = ""
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (closedInput.isNotBlank()) {
                                onAddClosedTask(closedInput)
                                closedInput = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "新增限制任務",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isClosedFull) {
                    Text(
                        text = "你無法做完所有事。已達 10 項上限時，請先完成一項或將雜事放進下方「開放清單」。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Closed List Items
        if (uiState.closedTasks.isEmpty()) {
            item(key = "closed_empty") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "目前限制清單是空的。可從下方「開放清單」挑選幾件你真心在意的事放進來。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.closedTasks, key = { "closed_${it.id}" }) { task ->
                ClosedTaskRow(
                    task = task,
                    onComplete = { onCompleteClosedTask(task.id) },
                    onMoveToOpen = { onMoveTask(task.id, TaskBucket.OPEN) },
                    onMoveToWaiting = { onMoveTask(task.id, TaskBucket.WAITING) },
                    onDelete = { onDeleteTask(task.id) }
                )
            }
        }

        // 4. Waiting / Observation List (Collapsible)
        item(key = "waiting_section") {
            CollapsibleBucketCard(
                title = "觀察清單（配合他人進度 · ${uiState.waitingTasks.size}）",
                subtitle = "不佔用 10 項執行定額，用來追蹤等待回覆或他人處理中的事項。",
                expanded = showWaitingSection,
                onToggleExpand = { showWaitingSection = !showWaitingSection }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = waitingInput,
                            onValueChange = { waitingInput = it },
                            placeholder = { Text("例如：等廠商報價確認", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                if (waitingInput.isNotBlank()) {
                                    onAddWaitingTask(waitingInput)
                                    waitingInput = ""
                                }
                            }
                        ) {
                            Text("加入")
                        }
                    }

                    uiState.waitingTasks.forEach { task ->
                        SecondaryTaskRow(
                            task = task,
                            primaryActionLabel = "轉入限制",
                            onPrimaryAction = { onMoveTask(task.id, TaskBucket.CLOSED) },
                            secondaryActionLabel = "已完工",
                            onSecondaryAction = { onCompleteClosedTask(task.id) },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }

        // 5. Open List (Collapsed by default to shield against anxiety)
        item(key = "open_section") {
            CollapsibleBucketCard(
                title = "開放清單 Open List（平時收合 · ${uiState.openTasks.size}）",
                subtitle = "列出手邊所有的大小事。你永遠做不完這張清單，也永遠不必做完，只需挑出項目放進限制清單。",
                expanded = showOpenSection,
                onToggleExpand = { showOpenSection = !showOpenSection }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = openInput,
                            onValueChange = { openInput = it },
                            placeholder = { Text("先丟進開放倉庫，不急著馬上做...", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                if (openInput.isNotBlank()) {
                                    onAddOpenTask(openInput)
                                    openInput = ""
                                }
                            }
                        ) {
                            Text("暫存")
                        }
                    }

                    uiState.openTasks.forEach { task ->
                        SecondaryTaskRow(
                            task = task,
                            primaryActionLabel = "+ 放入限制",
                            onPrimaryAction = { onMoveTask(task.id, TaskBucket.CLOSED) },
                            secondaryActionLabel = "轉觀察",
                            onSecondaryAction = { onMoveTask(task.id, TaskBucket.WAITING) },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onConfirm = { title, category, activateNow ->
                onAddProject(title, category, activateNow)
                showNewProjectDialog = false
            }
        )
    }
}

@Composable
private fun ActiveProjectSlotCard(
    categoryLabel: String,
    project: ProjectEntity?,
    onComplete: () -> Unit,
    onDefer: () -> Unit,
    onPickFromBacklog: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (project == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "尚未指定目前主線",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onPickFromBacklog) {
                        Text("從拖延庫挑選")
                    }
                }
            } else {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onComplete) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("完成此大計畫", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onDefer) {
                        Text("暫放拖延庫", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeferredProjectRow(
    project: ProjectEntity,
    onActivate: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (project.category == ProjectCategory.WORK) "工作" else "生活",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onActivate) {
                    Text("設為主線", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onDelete) {
                    Text("刪除", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ClosedTaskRow(
    task: TaskEntity,
    onComplete: () -> Unit,
    onMoveToOpen: () -> Unit,
    onMoveToWaiting: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onComplete)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                // Empty calm square waiting to be checked off
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "更多操作",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("標記完成（記入今日完工）") },
                        onClick = {
                            menuExpanded = false
                            onComplete()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("退回開放清單") },
                        onClick = {
                            menuExpanded = false
                            onMoveToOpen()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("移至觀察清單（等他人）") },
                        onClick = {
                            menuExpanded = false
                            onMoveToWaiting()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("直接刪除") },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryTaskRow(
    task: TaskEntity,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String,
    onSecondaryAction: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = task.title, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onPrimaryAction) {
                    Text(primaryActionLabel, style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onSecondaryAction) {
                    Text(secondaryActionLabel, style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onDelete) {
                    Text("刪除", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun CollapsibleBucketCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                content()
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, ProjectCategory, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProjectCategory.WORK) }
    var activateNow by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增大計畫", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("計畫名稱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = category == ProjectCategory.WORK,
                        onClick = { category = ProjectCategory.WORK },
                        label = { Text("工作計畫") }
                    )
                    FilterChip(
                        selected = category == ProjectCategory.LIFE,
                        onClick = { category = ProjectCategory.LIFE },
                        label = { Text("生活／個人") }
                    )
                }
                FilterChip(
                    selected = activateNow,
                    onClick = { activateNow = !activateNow },
                    label = {
                        Text(
                            if (activateNow) "立即取代目前主線（舊計畫放入拖延庫）" else "先放入刻意拖延庫，之後再做"
                        )
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(title, category, activateNow)
                    }
                }
            ) {
                Text("建立")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

package dev.breakmode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.breakmode.session.AppBucket
import dev.breakmode.session.StudyTask
import dev.breakmode.session.TaskPriority

@Composable
internal fun TasksTab(
    tasks: List<StudyTask>,
    buckets: List<AppBucket>,
    selectedTaskId: String?,
    onSelectTask: (String?) -> Unit,
    onAddTask: (StudyTask) -> Unit,
    onUpdateTask: (StudyTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleCompleted: (String) -> Unit,
    onFocusTask: (StudyTask) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var editingTask by remember { mutableStateOf<StudyTask?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    val activeTasks = remember(tasks) { tasks.filterNot { it.completed } }
    val completedTasks = remember(tasks) { tasks.filter { it.completed } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Tasks",
                    style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
                )
                Text(
                    text = if (activeTasks.isEmpty()) {
                        "Track study goals & launch straight into focus"
                    } else {
                        "${activeTasks.size} to do · tap Focus to start"
                    },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .glass(14.dp, active = true)
                        .clickable {
                            isCreating = true
                            editingTask = StudyTask(
                                title = "",
                                targetMinutes = 60,
                                priority = TaskPriority.MEDIUM,
                                bucketId = buckets.firstOrNull { it.id == "study" }?.id
                                    ?: buckets.firstOrNull()?.id,
                            )
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add task", tint = colors.primary, modifier = Modifier.size(16.dp))
                        Text("Add", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary)
                    }
                }
                SettingsIconButton(onOpenSettings)
            }
        }

        if (tasks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(24.dp)
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Study with clear goals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Add subjects, assignments, or reading goals. Every focus session automatically logs time onto your chosen task.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        isCreating = true
                        editingTask = StudyTask(
                            title = "",
                            targetMinutes = 60,
                            priority = TaskPriority.HIGH,
                            bucketId = buckets.firstOrNull { it.id == "study" }?.id
                                ?: buckets.firstOrNull()?.id,
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Create first task")
                }
            }
        } else {
            activeTasks.forEach { task ->
                StudyTaskCard(
                    task = task,
                    bucketName = buckets.firstOrNull { it.id == task.bucketId }?.name ?: "Default",
                    isSelected = task.id == selectedTaskId,
                    onSelect = { onSelectTask(if (task.id == selectedTaskId) null else task.id) },
                    onToggleDone = { onToggleCompleted(task.id) },
                    onEdit = {
                        isCreating = false
                        editingTask = task
                    },
                    onFocus = { onFocusTask(task) },
                )
            }

            if (completedTasks.isNotEmpty()) {
                Text(
                    text = "COMPLETED (${completedTasks.size})",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.4.sp,
                    color = colors.onSurfaceVariant,
                )
                completedTasks.forEach { task ->
                    StudyTaskCard(
                        task = task,
                        bucketName = buckets.firstOrNull { it.id == task.bucketId }?.name ?: "Default",
                        isSelected = false,
                        onSelect = {},
                        onToggleDone = { onToggleCompleted(task.id) },
                        onEdit = {
                            isCreating = false
                            editingTask = task
                        },
                        onFocus = { onFocusTask(task) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    editingTask?.let { target ->
        TaskEditorDialog(
            initial = target,
            buckets = buckets,
            isNew = isCreating,
            onDismiss = { editingTask = null },
            onDelete = if (!isCreating) {
                {
                    onDeleteTask(target.id)
                    editingTask = null
                }
            } else {
                null
            },
            onSave = { saved ->
                if (isCreating) onAddTask(saved) else onUpdateTask(saved)
                editingTask = null
            },
        )
    }
}

@Composable
private fun StudyTaskCard(
    task: StudyTask,
    bucketName: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onFocus: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val progress = (task.loggedMinutes.toFloat() / task.targetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> Color(0xFFFF7A7A)
        TaskPriority.MEDIUM -> Color(0xFFFFCF70)
        TaskPriority.LOW -> Color(0xFF8BE0B0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (task.completed) 0.62f else 1f)
            .glass(22.dp, active = isSelected && !task.completed)
            .clickable(onClick = onEdit)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (task.completed) colors.primary else colors.surfaceVariant)
                    .clickable(onClick = onToggleDone),
                contentAlignment = Alignment.Center,
            ) {
                if (task.completed) {
                    Icon(Icons.Default.Check, contentDescription = "Done", tint = colors.onPrimary, modifier = Modifier.size(14.dp))
                }
            }

            Column(Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(priorityColor),
                    )
                    Text(
                        text = "${task.priority.title} · $bucketName",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            if (!task.completed) {
                Button(
                    onClick = onFocus,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    modifier = Modifier.height(34.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Focus", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Tracked time bar + progress text
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surfaceVariant.copy(alpha = 0.6f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceAtLeast(if (task.loggedMinutes > 0) 0.05f else 0f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.primary),
                )
            }
            Text(
                text = "${formatMinutes(task.loggedMinutes)} / ${formatMinutes(task.targetMinutes)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (task.loggedMinutes >= task.targetMinutes) colors.primary else colors.onSurfaceVariant,
            )
            if (!task.completed) {
                Text(
                    text = if (isSelected) "Active" else "Select",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onSelect),
                )
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    initial: StudyTask,
    buckets: List<AppBucket>,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (StudyTask) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var targetMinutes by remember(initial.id) { mutableIntStateOf(initial.targetMinutes) }
    var priority by remember(initial.id) { mutableStateOf(initial.priority) }
    var bucketId by remember(initial.id) { mutableStateOf(initial.bucketId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New study task" else "Edit task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(48) },
                    label = { Text("Task name") },
                    placeholder = { Text("e.g. Finish lab report") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Target time", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h", 240 to "4h").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = targetMinutes == mins,
                            onClick = { targetMinutes = mins },
                            label = { Text(lbl) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.title) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }

                Text("App bag", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    buckets.forEach { b ->
                        FilterChip(
                            selected = bucketId == b.id,
                            onClick = { bucketId = b.id },
                            label = { Text(b.name) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            targetMinutes = targetMinutes,
                            priority = priority,
                            bucketId = bucketId,
                        ),
                    )
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = colors.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

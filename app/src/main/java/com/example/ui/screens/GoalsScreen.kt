package com.example.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CompanionCatalog
import com.example.data.CompanionId
import com.example.data.ProjectCategory
import com.example.data.ProjectStatus
import com.example.data.ReminderItem
import com.example.data.ReminderType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WellnessProject
import com.example.notifications.SayoriNotificationHelper
import com.example.ui.components.CozyErrorCard
import com.example.ui.components.CozyLoadingBlock
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.widget.SayoriWidgetProvider
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(
    selectedCompanionId: CompanionId,
    profileState: UiState<UserProfile?>,
    projectsState: UiState<List<WellnessProject>>,
    remindersState: UiState<List<ReminderItem>>,
    onAddProject: (String, String, ProjectCategory, Int) -> Unit,
    onStepProject: (WellnessProject, Int) -> Unit,
    onToggleProjectPaused: (WellnessProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onUpdateDailyMotivation: (Boolean, Long) -> Unit,
    onAddReminder: (String, String, ReminderType, Int, Int) -> Unit,
    onToggleReminder: (ReminderItem, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activeSpec = CompanionCatalog.get(selectedCompanionId)
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Proyectos, 1=Recordatorios
    var showAddProject by remember { mutableStateOf(false) }
    var showAddReminder by remember { mutableStateOf(false) }
    var hasNotifPerm by remember {
        mutableStateOf(SayoriNotificationHelper.hasNotificationPermission(context))
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            onShowMessage("¡Listo! ${activeSpec.name} ya puede enviarte mensajitos.")
        } else {
            onShowMessage("Sin permiso de notificaciones no podremos mostrarte alertas.")
        }
    }

    val profile = (profileState as? UiState.Success)?.data

    if (showAddProject) {
        NewProjectSheet(
            onDismiss = { showAddProject = false },
            onSave = { title, desc, cat, steps ->
                showAddProject = false
                onAddProject(title, desc, cat, steps)
            }
        )
    }

    if (showAddReminder) {
        NewReminderSheet(
            companionName = activeSpec.name,
            onDismiss = { showAddReminder = false },
            onSave = { title, msg, type, hour, minute ->
                showAddReminder = false
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onAddReminder(title, msg, type, hour, minute)
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Proyectos y recordatorios",
                        subtitle = "Avanza pasito a pasito y configura tus notificaciones y widget."
                    )
                }

                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("goals_tab_projects")
                        ) {
                            Text("Proyectos")
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("goals_tab_reminders")
                        ) {
                            Text("Alertas y widget")
                        }
                    }
                }

                if (selectedTab == 0) {
                    when (projectsState) {
                        is UiState.Loading -> item { CozyLoadingBlock("Cargando tus proyectos...") }
                        is UiState.Error -> item { CozyErrorCard(message = projectsState.message) }
                        is UiState.Success -> {
                            val projects = projectsState.data
                            if (projects.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        emoji = "🌱",
                                        title = "Empieza con una meta pequeña",
                                        subtitle = "Toca “Nuevo proyecto” para dividir tus ideas en pasitos sencillos y celebrar cada avance."
                                    )
                                }
                            } else {
                                items(projects, key = { it.id.ifEmpty { it.hashCode().toString() } }) { project ->
                                    ProjectCard(
                                        project = project,
                                        onStep = { delta -> onStepProject(project, delta) },
                                        onTogglePause = { onToggleProjectPaused(project) },
                                        onDelete = { onDeleteProject(project.id) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        WidgetAndMotivationCard(
                            dailyEnabled = profile?.dailyMessagesEnabled ?: true,
                            frequencyHours = (profile?.motivationFrequencyHours ?: 4L).toInt(),
                            hasNotificationPermission = hasNotifPerm,
                            onRequestPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onUpdateDaily = { enabled, hours ->
                                if (enabled && !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onUpdateDailyMotivation(enabled, hours.toLong())
                            },
                            onSendTestNotification = {
                                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    SayoriNotificationHelper.sendInstantMotivationTest(context, activeSpec.name)
                                    onShowMessage("¡Notificación de ${activeSpec.name} enviada! Revisa tu barra superior.")
                                }
                            },
                            onPinWidget = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    val manager = context.getSystemService(AppWidgetManager::class.java)
                                    val provider = ComponentName(context, SayoriWidgetProvider::class.java)
                                    if (manager != null && manager.isRequestPinAppWidgetSupported) {
                                        manager.requestPinAppWidget(provider, null, null)
                                    } else {
                                        onShowMessage("Mantén pulsada tu pantalla de inicio → Widgets → Rincón Alba.")
                                    }
                                } else {
                                    onShowMessage("Mantén pulsada tu pantalla de inicio → Widgets → Rincón Alba.")
                                }
                            }
                        )
                    }

                    when (remindersState) {
                        is UiState.Loading -> item { CozyLoadingBlock("Cargando recordatorios...") }
                        is UiState.Error -> item { CozyErrorCard(message = remindersState.message) }
                        is UiState.Success -> {
                            val list = remindersState.data
                            if (list.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        emoji = "⏰",
                                        title = "Sin recordatorios aún",
                                        subtitle = "Crea recordatorios cálidos para tomar agua, escribir tu diario o avanzar en un proyecto."
                                    )
                                }
                            } else {
                                items(list, key = { it.id.ifEmpty { it.hashCode().toString() } }) { item ->
                                    ReminderCard(
                                        item = item,
                                        onToggle = { enabled -> onToggleReminder(item, enabled) },
                                        onDelete = { onDeleteReminder(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                if (selectedTab == 0) showAddProject = true else showAddReminder = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(if (selectedTab == 0) "Nuevo proyecto" else "Recordatorio") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .testTag("goals_add_fab")
        )
    }
}

@Composable
private fun ProjectCard(
    project: WellnessProject,
    onStep: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit
) {
    val category = ProjectCategory.fromRaw(project.category)
    val status = ProjectStatus.fromRaw(project.status)
    val progress = (project.progress / 100f).coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (status == ProjectStatus.COMPLETADO)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${category.labelEs} · ${status.labelEs}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (status == ProjectStatus.COMPLETADO)
                            MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    if (status != ProjectStatus.COMPLETADO) {
                        IconButton(onClick = onTogglePause) {
                            Icon(
                                imageVector = if (status == ProjectStatus.PAUSADO)
                                    Icons.Rounded.PlayCircleOutline
                                else Icons.Rounded.PauseCircleOutline,
                                contentDescription = if (status == ProjectStatus.PAUSADO) "Reanudar" else "Pausar"
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar proyecto"
                        )
                    }
                }
            }

            if (!project.description.isNullOrBlank()) {
                Text(
                    text = project.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape),
                color = if (status == ProjectStatus.COMPLETADO)
                    MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${project.completedSteps} / ${project.totalSteps} pasos · ${project.progress}%",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { onStep(-1) },
                        enabled = project.completedSteps > 0L
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Restar paso")
                    }
                    FilledTonalIconButton(
                        onClick = { onStep(1) },
                        enabled = project.completedSteps < project.totalSteps
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Avanzar paso")
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetAndMotivationCard(
    dailyEnabled: Boolean,
    frequencyHours: Int,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onUpdateDaily: (Boolean, Int) -> Unit,
    onSendTestNotification: () -> Unit,
    onPinWidget: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Mensajes durante el día",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (dailyEnabled) "Activos cada $frequencyHours h aprox."
                            else "Pausados por ahora",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = dailyEnabled,
                    onCheckedChange = { onUpdateDaily(it, frequencyHours) }
                )
            }

            if (dailyEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 4, 6, 8).forEach { hours ->
                        FilterChip(
                            selected = frequencyHours == hours,
                            onClick = { onUpdateDaily(true, hours) },
                            label = { Text("${hours}h") }
                        )
                    }
                }
            }

            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Permitir notificaciones")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("send_test_notification_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("Probar alerta", maxLines = 1)
                }
                Button(
                    onClick = onPinWidget,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pin_widget_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Fijar widget", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    item: ReminderItem,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val type = ReminderType.fromRaw(item.reminderType)
    val timeLabel = "%02d:%02d".format(item.hour.toInt(), item.minute.toInt())

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.title} · ${type.labelEs}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(checked = item.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Eliminar recordatorio"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewProjectSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, ProjectCategory, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProjectCategory.PERSONAL) }
    var totalSteps by remember { mutableFloatStateOf(5f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Nuevo proyecto", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("¿Qué quieres lograr?") },
                placeholder = { Text("Ej. Leer un libro, ordenar mi cuarto...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(400) },
                label = { Text("Nota o motivación (opcional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProjectCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.labelEs) }
                    )
                }
            }
            Column {
                Text(
                    text = "Dividir en ${totalSteps.roundToInt()} pasitos",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = totalSteps,
                    onValueChange = { totalSteps = it },
                    valueRange = 1f..20f
                )
            }
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, description, category, totalSteps.roundToInt())
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Crear proyecto")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewReminderSheet(
    companionName: String,
    onDismiss: () -> Unit,
    onSave: (String, String, ReminderType, Int, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("Pausa de cariño") }
    var message by remember { mutableStateOf(ReminderType.MOTIVACION.defaultMessage) }
    var type by remember { mutableStateOf(ReminderType.MOTIVACION) }
    var hour by remember { mutableFloatStateOf(9f) }
    var minute by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Nuevo recordatorio", style = MaterialTheme.typography.headlineSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReminderType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = {
                            type = t
                            title = t.labelEs
                            message = t.defaultMessage
                        },
                        label = { Text(t.labelEs) }
                    )
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("Título") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
            OutlinedTextField(
                value = message,
                onValueChange = { message = it.take(280) },
                label = { Text("Mensaje de $companionName") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium
            )
            Column {
                Text(
                    text = "Hora diaria: %02d:%02d".format(hour.roundToInt(), minute.roundToInt()),
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = hour,
                    onValueChange = { hour = it },
                    valueRange = 0f..23f
                )
                Slider(
                    value = minute,
                    onValueChange = { minute = it },
                    valueRange = 0f..55f,
                    steps = 10
                )
            }
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, message, type, hour.roundToInt(), minute.roundToInt())
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Guardar recordatorio")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

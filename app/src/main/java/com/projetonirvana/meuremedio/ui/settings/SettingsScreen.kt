package com.projetonirvana.meuremedio.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.projetonirvana.meuremedio.AppContainer
import com.projetonirvana.meuremedio.alarm.Notifications
import com.projetonirvana.meuremedio.data.AppSettings
import com.projetonirvana.meuremedio.data.ThemeMode
import com.projetonirvana.meuremedio.ui.appViewModelFactory
import com.projetonirvana.meuremedio.ui.components.AppCard
import com.projetonirvana.meuremedio.ui.components.SmallCaps
import com.projetonirvana.meuremedio.ui.components.TimePickerDialog
import com.projetonirvana.meuremedio.ui.theme.AppTheme
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { c.settings.setTheme(mode) }
    fun setFirstReminder(min: Int) = viewModelScope.launch { c.settings.setFirstReminder(min); c.repository.rescheduleAll() }
    fun setSecondReminder(min: Int) = viewModelScope.launch { c.settings.setSecondReminder(min); c.repository.rescheduleAll() }
    fun setFirstDose(t: LocalTime) = viewModelScope.launch { c.settings.setDefaultFirstDose(t) }
    fun setAvoidNight(v: Boolean) = viewModelScope.launch { c.settings.setAvoidNight(v) }

    fun permissions() = Triple(c.notifications.canPostNotifications(), c.scheduler.canScheduleExact(), c.notifications.canUseFullScreen())

    companion object {
        val Factory = appViewModelFactory { SettingsViewModel(it) }
    }
}

private val REMINDER_OPTIONS = listOf(1, 2, 3, 5, 10, 15)

@Composable
fun SettingsScreen(vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pickFirstDose by remember { mutableStateOf(false) }
    var reminderDialog by remember { mutableIntStateOf(0) }
    var perms by remember { mutableStateOf(vm.permissions()) }

    // Atualiza o status das permissões quando o usuário volta dos ajustes do sistema.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { perms = vm.permissions() }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium)

        Section("Aparência") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val options = listOf(ThemeMode.SYSTEM to "Sistema", ThemeMode.LIGHT to "Claro", ThemeMode.DARK to "Escuro")
                options.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = s.theme == mode,
                        onClick = { vm.setTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    ) { Text(label) }
                }
            }
        }

        Section("Alarme e lembretes") {
            AppCard(contentPadding = PaddingValues(0.dp)) {
                ValueRow("Som e vibração do alarme", "Ajustar") { openChannelSettings(context) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ValueRow("1º reaviso", "+${s.firstReminderMin} min") { reminderDialog = 1 }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ValueRow("2º reaviso", "+${s.secondReminderMin} min") { reminderDialog = 2 }
            }
            Text(
                "Exemplo: dose às 14:00 → avisos às 14:00, ${exampleTime(s.firstReminderMin)} e ${exampleTime(s.firstReminderMin + s.secondReminderMin)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Section("Horários sugeridos") {
            AppCard(contentPadding = PaddingValues(0.dp)) {
                ValueRow("Primeira dose padrão", s.defaultFirstDose.format(Fmt.time)) { pickFirstDose = true }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow("Evitar madrugada (22h–06h)", s.avoidNight) { vm.setAvoidNight(it) }
            }
        }

        Section("Permissões do Android") {
            val (notif, exact, full) = perms
            AppCard(contentPadding = PaddingValues(0.dp)) {
                PermissionRow("Notificações", notif) { openAppNotificationSettings(context) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PermissionRow("Alarmes no horário exato", exact) { openExactAlarmSettings(context) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PermissionRow("Alarme em tela cheia", full) { openFullScreenSettings(context) }
            }
            if (!notif || !exact) {
                Text(
                    "Sem essas permissões o alarme pode atrasar ou não aparecer. Toque para liberar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.extra.danger,
                )
            }
        }

        Text(
            "O Meu Remédio é uma ferramenta de lembrete e não substitui orientação médica.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (pickFirstDose) {
        TimePickerDialog(s.defaultFirstDose, "Primeira dose padrão", onDismiss = { pickFirstDose = false }) {
            vm.setFirstDose(it); pickFirstDose = false
        }
    }
    if (reminderDialog != 0) {
        val current = if (reminderDialog == 1) s.firstReminderMin else s.secondReminderMin
        ReminderDialog(
            title = if (reminderDialog == 1) "1º reaviso" else "2º reaviso",
            current = current,
            onDismiss = { reminderDialog = 0 },
            onSelect = { min ->
                if (reminderDialog == 1) vm.setFirstReminder(min) else vm.setSecondReminder(min)
                reminderDialog = 0
            },
        )
    }
}

private fun exampleTime(plusMin: Int) = LocalTime.of(14, 0).plusMinutes(plusMin.toLong()).format(Fmt.time)

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallCaps(title)
        content()
    }
}

@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onClick: () -> Unit) {
    val color: Color = if (granted) AppTheme.extra.ok else AppTheme.extra.danger
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(if (granted) "✓ Permitido" else "Liberar", color = color, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReminderDialog(title: String, current: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                REMINDER_OPTIONS.forEach { min ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(min) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(selected = min == current, onClick = { onSelect(min) })
                        Text("+$min min depois do aviso anterior")
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

private fun Context.startSafely(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun openChannelSettings(context: Context) = context.startSafely(
    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, Notifications.CHANNEL_ALARM),
)

private fun openAppNotificationSettings(context: Context) = context.startSafely(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
)

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.startSafely(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
    }
}

private fun openFullScreenSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= 34) {
        context.startSafely(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
    }
}

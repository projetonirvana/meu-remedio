package com.projetonirvana.meuremedio.ui.medication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.projetonirvana.meuremedio.data.MedRepository
import com.projetonirvana.meuremedio.data.SettingsRepository
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.domain.DoseUnit
import com.projetonirvana.meuremedio.domain.Schedule
import com.projetonirvana.meuremedio.domain.timeList
import com.projetonirvana.meuremedio.ui.appViewModelFactory
import com.projetonirvana.meuremedio.ui.components.AppCard
import com.projetonirvana.meuremedio.ui.components.DatePickerDialogField
import com.projetonirvana.meuremedio.ui.components.Stepper
import com.projetonirvana.meuremedio.ui.components.TimePickerDialog
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

enum class TimesMode { SUGGESTED, CUSTOM }

data class MedForm(
    val loaded: Boolean = false,
    val id: Long = 0,
    val personId: Long = 0,
    val personLabel: String = "",
    val name: String = "",
    val amount: String = "",
    val unit: DoseUnit = DoseUnit.ML,
    val timesPerDay: Int = 3,
    val durationDays: Int = 7,
    val start: LocalDate = LocalDate.now(),
    val mode: TimesMode = TimesMode.SUGGESTED,
    val firstDose: LocalTime = LocalTime.of(8, 0),
    val times: List<LocalTime> = emptyList(),
    val notes: String = "",
    val alarmEnabled: Boolean = true,
    val avoidNight: Boolean = false,
    val firstReminderMin: Int = 3,
    val secondReminderMin: Int = 5,
    val createdAt: Long = System.currentTimeMillis(),
    val saving: Boolean = false,
    val done: Boolean = false,
) {
    val end: LocalDate get() = start.plusDays((durationDays - 1).toLong())
    val nameError get() = name.isBlank()
    val amountError get() = amount.replace(',', '.').toDoubleOrNull()?.let { it <= 0 } ?: true
    val timesError get() = times.distinct().size != timesPerDay
    val valid get() = !nameError && !amountError && !timesError
}

class MedicationEditViewModel(
    private val repo: MedRepository,
    private val settings: SettingsRepository,
    personId: Long,
    medicationId: Long?,
) : ViewModel() {
    private val _form = MutableStateFlow(MedForm(personId = personId))
    val form: StateFlow<MedForm> = _form.asStateFlow()

    init {
        viewModelScope.launch {
            val s = settings.current()
            val person = repo.getPerson(personId)
            val label = person?.let { "para ${it.name} · ${Fmt.age(LocalDate.ofEpochDay(it.birthEpochDay))}" } ?: ""
            val med = medicationId?.let { repo.getMedication(it) }
            _form.value = if (med != null) {
                val times = med.timeList()
                val suggested = Schedule.suggestTimes(med.timesPerDay, times.first(), s.avoidNight)
                MedForm(
                    loaded = true, id = med.id, personId = med.personId, personLabel = label,
                    name = med.name, amount = med.doseAmount, unit = DoseUnit.from(med.doseUnit),
                    timesPerDay = med.timesPerDay, durationDays = med.durationDays,
                    start = LocalDate.ofEpochDay(med.startEpochDay),
                    mode = if (suggested == times) TimesMode.SUGGESTED else TimesMode.CUSTOM,
                    firstDose = times.first(), times = times, notes = med.notes.orEmpty(),
                    alarmEnabled = med.alarmEnabled, avoidNight = s.avoidNight,
                    firstReminderMin = s.firstReminderMin, secondReminderMin = s.secondReminderMin,
                    createdAt = med.createdAt,
                )
            } else {
                MedForm(
                    loaded = true, personId = personId, personLabel = label,
                    firstDose = s.defaultFirstDose, avoidNight = s.avoidNight,
                    times = Schedule.suggestTimes(3, s.defaultFirstDose, s.avoidNight),
                    firstReminderMin = s.firstReminderMin, secondReminderMin = s.secondReminderMin,
                )
            }
        }
    }

    fun update(block: (MedForm) -> MedForm) = _form.update(block)

    fun setTimesPerDay(n: Int) = _form.update { f ->
        val count = n.coerceIn(1, 12)
        val times = if (f.mode == TimesMode.SUGGESTED) {
            Schedule.suggestTimes(count, f.firstDose, f.avoidNight)
        } else {
            val gap = 24L * 60 / count
            when {
                count > f.times.size -> f.times + (f.times.size until count).map { f.times.last().plusMinutes(gap * (it - f.times.size + 1)) }
                else -> f.times.take(count)
            }
        }
        f.copy(timesPerDay = count, times = times)
    }

    fun setFirstDose(t: LocalTime) = _form.update {
        it.copy(firstDose = t, times = Schedule.suggestTimes(it.timesPerDay, t, it.avoidNight), mode = TimesMode.SUGGESTED)
    }

    fun setMode(mode: TimesMode) = _form.update {
        if (mode == TimesMode.SUGGESTED) it.copy(mode = mode, times = Schedule.suggestTimes(it.timesPerDay, it.firstDose, it.avoidNight))
        else it.copy(mode = mode)
    }

    fun setTime(index: Int, t: LocalTime) = _form.update {
        val times = it.times.toMutableList().also { list -> list[index] = t }
        it.copy(times = times, mode = TimesMode.CUSTOM, firstDose = if (index == 0) t else it.firstDose)
    }

    fun save() {
        val f = _form.value
        if (!f.valid || f.saving) return
        _form.update { it.copy(saving = true) }
        viewModelScope.launch {
            repo.saveMedication(
                MedicationEntity(
                    id = f.id,
                    personId = f.personId,
                    name = f.name.trim(),
                    doseAmount = f.amount.trim(),
                    doseUnit = f.unit.name,
                    timesPerDay = f.timesPerDay,
                    durationDays = f.durationDays,
                    startEpochDay = f.start.toEpochDay(),
                    times = Schedule.formatTimes(Schedule.orderFromFirst(f.times)),
                    notes = f.notes.trim().ifBlank { null },
                    alarmEnabled = f.alarmEnabled,
                    createdAt = f.createdAt,
                ),
            )
            _form.update { it.copy(saving = false, done = true) }
        }
    }

    companion object {
        fun factory(personId: Long, medicationId: Long?) =
            appViewModelFactory { MedicationEditViewModel(it.repository, it.settings, personId, medicationId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicationEditScreen(
    personId: Long,
    medicationId: Long?,
    onDone: () -> Unit,
    vm: MedicationEditViewModel = viewModel(
        key = "med-edit-$personId-$medicationId",
        factory = MedicationEditViewModel.factory(personId, medicationId),
    ),
) {
    val form by vm.form.collectAsStateWithLifecycle()
    var triedSave by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var pickFirst by remember { mutableStateOf(false) }
    var editTimeIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(form.done) { if (form.done) onDone() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (form.id == 0L) "Novo remédio" else "Editar remédio", style = MaterialTheme.typography.titleLarge)
                        Text(form.personLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Rounded.Close, contentDescription = "Fechar") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Button(
                    onClick = { triedSave = true; vm.save() },
                    enabled = !form.saving,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) { Text("Salvar remédio") }
            }
        },
    ) { padding ->
        if (!form.loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = form.name,
                onValueChange = { v -> vm.update { it.copy(name = v) } },
                label = { Text("Nome do remédio") },
                placeholder = { Text("Ex.: Paracetamol 200 mg/ml") },
                singleLine = true,
                isError = triedSave && form.nameError,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dosagem", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = form.amount,
                        onValueChange = { v -> vm.update { it.copy(amount = v.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(6)) } },
                        singleLine = true,
                        isError = triedSave && form.amountError,
                        placeholder = { Text("5") },
                        textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(84.dp),
                        shape = MaterialTheme.shapes.medium,
                    )
                    SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                        DoseUnit.entries.forEachIndexed { i, unit ->
                            SegmentedButton(
                                selected = form.unit == unit,
                                onClick = { vm.update { it.copy(unit = unit) } },
                                shape = SegmentedButtonDefaults.itemShape(i, DoseUnit.entries.size),
                                icon = {},
                            ) { Text(unit.short, maxLines = 1, fontSize = 13.sp) }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper(
                    label = "Vezes ao dia",
                    value = form.timesPerDay,
                    caption = Schedule.intervalLabel(form.timesPerDay),
                    onDecrease = { vm.setTimesPerDay(form.timesPerDay - 1) },
                    onIncrease = { vm.setTimesPerDay(form.timesPerDay + 1) },
                    modifier = Modifier.weight(1f),
                )
                Stepper(
                    label = "Quantidade de dias",
                    value = form.durationDays,
                    caption = "${form.durationDays * form.timesPerDay} doses no total",
                    onDecrease = { vm.update { it.copy(durationDays = (it.durationDays - 1).coerceAtLeast(1)) } },
                    onIncrease = { vm.update { it.copy(durationDays = (it.durationDays + 1).coerceAtMost(365)) } },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClickableField(
                    value = form.start.format(Fmt.date),
                    label = "Início",
                    onClick = { pickStart = true },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = form.end.format(Fmt.date),
                    onValueChange = {},
                    enabled = false,
                    label = { Text("Término") },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                )
            }

            AppCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Horários", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = form.mode == TimesMode.SUGGESTED,
                            onClick = { vm.setMode(TimesMode.SUGGESTED) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            icon = {},
                        ) { Text("Sugeridos", fontSize = 12.sp) }
                        SegmentedButton(
                            selected = form.mode == TimesMode.CUSTOM,
                            onClick = { vm.setMode(TimesMode.CUSTOM) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            icon = {},
                        ) { Text("Personalizar", fontSize = 12.sp) }
                    }
                }
                if (form.mode == TimesMode.SUGGESTED) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Primeira dose do dia", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(
                            onClick = { pickFirst = true },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(form.firstDose.format(Fmt.time), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 4) {
                    form.times.forEachIndexed { i, t ->
                        Surface(
                            onClick = { editTimeIndex = i },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(t.format(Fmt.time), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                Text("${i + 1}ª dose", fontSize = 10.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (triedSave && form.timesError) "Há horários repetidos. Ajuste para que cada dose tenha um horário diferente."
                    else if (form.mode == TimesMode.SUGGESTED) "Sugestão: intervalos iguais a partir da primeira dose. Toque num horário para ajustar."
                    else "Toque num horário para alterar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (triedSave && form.timesError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AppCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Tocar alarme", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Switch(checked = form.alarmEnabled, onCheckedChange = { v -> vm.update { it.copy(alarmEnabled = v) } })
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Se a dose não for confirmada, avisa de novo após ${form.firstReminderMin} min e depois de mais ${form.secondReminderMin} min.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = form.notes,
                onValueChange = { v -> vm.update { it.copy(notes = v) } },
                label = { Text("Observações (opcional)") },
                placeholder = { Text("Ex.: dar após o almoço") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickStart) {
        DatePickerDialogField(form.start, onDismiss = { pickStart = false }) { d -> vm.update { it.copy(start = d) }; pickStart = false }
    }
    if (pickFirst) {
        TimePickerDialog(form.firstDose, "Primeira dose do dia", onDismiss = { pickFirst = false }) { vm.setFirstDose(it); pickFirst = false }
    }
    editTimeIndex?.let { i ->
        TimePickerDialog(form.times[i], "Horário da ${i + 1}ª dose", onDismiss = { editTimeIndex = null }) { vm.setTime(i, it); editTimeIndex = null }
    }
}

@Composable
fun ClickableField(value: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    LaunchedEffect(source) {
        source.interactions.collect { if (it is PressInteraction.Release) onClick() }
    }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
        interactionSource = source,
        singleLine = true,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
    )
}

package com.projetonirvana.meuremedio.ui.medication

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.projetonirvana.meuremedio.data.MedRepository
import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.domain.DoseStatus
import com.projetonirvana.meuremedio.domain.Schedule
import com.projetonirvana.meuremedio.domain.canConfirm
import com.projetonirvana.meuremedio.domain.doseText
import com.projetonirvana.meuremedio.domain.status
import com.projetonirvana.meuremedio.ui.appViewModelFactory
import com.projetonirvana.meuremedio.ui.clockTicker
import com.projetonirvana.meuremedio.ui.components.AppCard
import com.projetonirvana.meuremedio.ui.components.ConfirmDialog
import com.projetonirvana.meuremedio.ui.components.Pill
import com.projetonirvana.meuremedio.ui.components.SectionHeader
import com.projetonirvana.meuremedio.ui.components.SmallCaps
import com.projetonirvana.meuremedio.ui.components.style
import com.projetonirvana.meuremedio.ui.theme.AppTheme
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.time.LocalDate

enum class DayState { COMPLETE, INCOMPLETE, CURRENT, FUTURE }

data class DayCell(val date: LocalDate, val taken: Int, val total: Int, val state: DayState)

data class DoseRow(val dose: DoseEntity, val status: DoseStatus, val canConfirm: Boolean, val note: String)

data class DayGroup(val label: String, val rows: List<DoseRow>)

data class MedDetailState(
    val med: MedicationEntity? = null,
    val person: PersonEntity? = null,
    val deleted: Boolean = false,
    val currentDay: Int = 0,
    val daysDone: Int = 0,
    val daysLeft: Int = 0,
    val taken: Int = 0,
    val missed: Int = 0,
    val remaining: Int = 0,
    val days: List<DayCell> = emptyList(),
    val groups: List<DayGroup> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class MedicationDetailViewModel(private val repo: MedRepository, medicationId: Long) : ViewModel() {
    val state: StateFlow<MedDetailState> = repo.observeMedication(medicationId).flatMapLatest { med ->
        if (med == null) return@flatMapLatest flowOf(MedDetailState(deleted = true))
        combine(repo.observePerson(med.personId), repo.observeDosesOf(med.id), clockTicker()) { person, doses, now ->
            build(med, person, doses, now)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MedDetailState())

    private fun build(med: MedicationEntity, person: PersonEntity?, doses: List<DoseEntity>, now: Long): MedDetailState {
        val today = Fmt.localDate(now)
        val start = LocalDate.ofEpochDay(med.startEpochDay)
        val currentDay = Schedule.currentDay(med, today)
        val active = Schedule.isActive(med, now)
        val daysDone = if (active) (currentDay - 1).coerceAtLeast(0) else if (today.isBefore(start)) 0 else med.durationDays
        val statuses = doses.map { it to it.status(now) }
        val byDay = doses.groupBy { it.dayIndex }
        val days = (0 until med.durationDays).map { i ->
            val list = byDay[i].orEmpty()
            val taken = list.count { it.takenAt != null }
            val date = start.plusDays(i.toLong())
            val state = when {
                i + 1 == currentDay && active -> DayState.CURRENT
                date.isAfter(today) || (i + 1 > currentDay) -> DayState.FUTURE
                taken >= med.timesPerDay || (list.isNotEmpty() && taken == list.size) -> DayState.COMPLETE
                else -> DayState.INCOMPLETE
            }
            DayCell(date, taken, med.timesPerDay, state)
        }
        val groups = statuses
            .filter { (d, _) -> d.scheduledAt <= now + 24 * 60 * 60_000L }
            .sortedByDescending { it.first.scheduledAt }
            .groupBy { Fmt.localDate(it.first.scheduledAt) }
            .map { (date, list) ->
                DayGroup(
                    Fmt.dayLabel(date, today),
                    list.map { (d, s) ->
                        val note = when (s) {
                            DoseStatus.TAKEN -> "confirmada às ${Fmt.time(d.takenAt!!)}"
                            DoseStatus.MISSED -> "sem confirmação"
                            DoseStatus.DUE -> "aguardando confirmação"
                            DoseStatus.SCHEDULED -> Fmt.relative(d.scheduledAt, now)
                        }
                        DoseRow(d, s, d.canConfirm(now), note)
                    },
                )
            }
        return MedDetailState(
            med = med,
            person = person,
            currentDay = currentDay,
            daysDone = daysDone,
            daysLeft = med.durationDays - daysDone,
            taken = statuses.count { it.second == DoseStatus.TAKEN },
            missed = statuses.count { it.second == DoseStatus.MISSED },
            remaining = statuses.count { it.second == DoseStatus.DUE || it.second == DoseStatus.SCHEDULED },
            days = days,
            groups = groups,
        )
    }

    fun confirm(doseId: Long) {
        viewModelScope.launch { repo.markTaken(doseId) }
    }

    fun delete() {
        val med = state.value.med ?: return
        viewModelScope.launch { repo.deleteMedication(med) }
    }

    companion object {
        fun factory(id: Long) = appViewModelFactory { MedicationDetailViewModel(it.repository, id) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationDetailScreen(
    medicationId: Long,
    onBack: () -> Unit,
    onEdit: (personId: Long, medId: Long) -> Unit,
    vm: MedicationDetailViewModel = viewModel(key = "med-$medicationId", factory = MedicationDetailViewModel.factory(medicationId)),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }
    val med = state.med

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    if (med != null) {
                        Column {
                            Text(med.name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                            Text(
                                listOfNotNull(
                                    state.person?.name,
                                    med.doseText(),
                                    "${med.timesPerDay}x ao dia",
                                    "${LocalDate.ofEpochDay(med.startEpochDay).format(Fmt.dayMonth)} a ${Schedule.endDate(med).format(Fmt.dayMonth)}",
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar") } },
                actions = {
                    if (med != null) {
                        IconButton(onClick = { onEdit(med.personId, med.id) }) { Icon(Icons.Rounded.Edit, contentDescription = "Editar remédio") }
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Excluir remédio") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        if (med == null) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { DaysDashboard(state) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val x = AppTheme.extra
                    StatTile("${state.taken}", if (state.taken == 1) "dada" else "dadas", x.ok, x.okSoft, Modifier.weight(1f))
                    StatTile("${state.missed}", if (state.missed == 1) "não dada" else "não dadas", x.danger, x.dangerSoft, Modifier.weight(1f))
                    StatTile("${state.remaining}", "restantes", x.neutral, x.neutralSoft, Modifier.weight(1f))
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Doses por dia", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.days) { DayCellView(it) }
                    }
                }
            }
            med.notes?.let { notes ->
                item { AppCard { Text("Obs.: $notes", style = MaterialTheme.typography.bodyMedium) } }
            }
            item { SectionHeader("Registro de doses") }
            if (state.groups.isEmpty()) {
                item { Text("As doses aparecem aqui a partir do início do tratamento.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            state.groups.forEach { group ->
                item(key = group.label) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallCaps(group.label)
                        AppCard(contentPadding = PaddingValues(0.dp)) {
                            group.rows.forEachIndexed { i, row ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                DoseRowView(row, onConfirm = { vm.confirm(row.dose.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && med != null) {
        ConfirmDialog(
            title = "Excluir ${med.name}?",
            text = "O remédio, os alarmes e o registro de doses dele serão apagados. Não dá para desfazer.",
            confirmLabel = "Excluir",
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; vm.delete() },
        )
    }
}

@Composable
private fun DaysDashboard(state: MedDetailState) {
    val med = state.med ?: return
    val track = MaterialTheme.colorScheme.surfaceVariant
    val progress = MaterialTheme.colorScheme.primary
    val fraction = if (med.durationDays == 0) 0f else state.daysDone.toFloat() / med.durationDays
    AppCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(96.dp).semantics { contentDescription = "${state.daysDone} de ${med.durationDays} dias concluídos" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(96.dp)) {
                    val stroke = 10.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    drawArc(progress, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${state.currentDay}/${med.durationDays}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("dia atual", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text("${state.daysDone} ${if (state.daysDone == 1) "dia" else "dias"}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("concluídos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column {
                    Text("${state.daysLeft} ${if (state.daysLeft == 1) "dia" else "dias"}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (state.daysLeft > 0) "faltam (contando hoje)" else "tratamento encerrado", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, fg: Color, bg: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(bg).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(value, color = fg, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DayCellView(cell: DayCell) {
    val x = AppTheme.extra
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (cell.state) {
        DayState.COMPLETE -> x.okSoft to x.ok
        DayState.INCOMPLETE -> x.warnSoft to x.warn
        DayState.CURRENT -> scheme.primaryContainer to scheme.onPrimaryContainer
        DayState.FUTURE -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier
                .size(width = 44.dp, height = 40.dp)
                .clip(MaterialTheme.shapes.small)
                .background(bg)
                .then(if (cell.state == DayState.CURRENT) Modifier.border(BorderStroke(2.dp, scheme.primary), MaterialTheme.shapes.small) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Text("${cell.taken}/${cell.total}", color = fg, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
        Text(cell.date.format(Fmt.dayMonth), fontSize = 10.sp, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun DoseRowView(row: DoseRow, onConfirm: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(Fmt.time(row.dose.scheduledAt), style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(52.dp))
        Text(row.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (row.canConfirm) {
            Button(onClick = onConfirm, contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.height(36.dp)) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Dei a dose", fontSize = 13.sp)
            }
        } else {
            val s = row.status.style()
            Pill(s.label, s.fg, s.bg)
        }
    }
}

package com.projetonirvana.meuremedio.ui.person

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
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
import com.projetonirvana.meuremedio.ui.components.EmptyState
import com.projetonirvana.meuremedio.ui.components.PersonAvatar
import com.projetonirvana.meuremedio.ui.components.Pill
import com.projetonirvana.meuremedio.ui.components.ProgressBar
import com.projetonirvana.meuremedio.ui.components.SectionHeader
import com.projetonirvana.meuremedio.ui.components.style
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayDose(val dose: DoseEntity, val med: MedicationEntity, val status: DoseStatus, val canConfirm: Boolean)

data class ActiveMed(val med: MedicationEntity, val day: Int, val progress: Float)

data class PersonState(
    val person: PersonEntity? = null,
    val now: Long = System.currentTimeMillis(),
    val today: List<TodayDose> = emptyList(),
    val active: List<ActiveMed> = emptyList(),
    val finishedCount: Int = 0,
)

class PersonViewModel(private val repo: MedRepository, personId: Long) : ViewModel() {
    val state: StateFlow<PersonState> = combine(
        repo.observePerson(personId),
        repo.observeMedicationsOf(personId),
        repo.observeDosesOfPerson(personId),
        clockTicker(),
    ) { person, meds, doses, now ->
        val medById = meds.associateBy { it.id }
        val today = Fmt.localDate(now)
        val start = Fmt.startOfDay(today)
        val end = Fmt.startOfDay(today.plusDays(1))
        val active = meds.filter { Schedule.isActive(it, now) }
        PersonState(
            person = person,
            now = now,
            today = doses.filter { it.scheduledAt in start until end }.mapNotNull { d ->
                medById[d.medicationId]?.let { TodayDose(d, it, d.status(now), d.canConfirm(now)) }
            },
            active = active.map { med ->
                val list = Schedule.planFor(med)
                val passed = list.count { it.scheduledAt <= now }
                ActiveMed(med, Schedule.currentDay(med, today), if (list.isEmpty()) 0f else passed.toFloat() / list.size)
            },
            finishedCount = meds.size - active.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PersonState())

    fun confirm(doseId: Long) {
        viewModelScope.launch { repo.markTaken(doseId) }
    }

    companion object {
        fun factory(personId: Long) = appViewModelFactory { PersonViewModel(it.repository, personId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(
    personId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddMedication: () -> Unit,
    onOpenMedication: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    vm: PersonViewModel = viewModel(key = "person-$personId", factory = PersonViewModel.factory(personId)),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val person = state.person
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar") } },
                actions = { IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Editar pessoa") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Button(onClick = onAddMedication, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.medium) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Adicionar remédio")
                }
            }
        },
    ) { padding ->
        if (person == null) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PersonAvatar(person.name, person.colorIndex, size = 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(person.name, style = MaterialTheme.typography.headlineSmall)
                        val birth = LocalDate.ofEpochDay(person.birthEpochDay)
                        Text(
                            listOfNotNull(person.relation, Fmt.age(birth, withMonths = true), "nasc. ${birth.format(Fmt.date)}").joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                SectionHeader("Hoje") {
                    if (state.today.isNotEmpty()) {
                        Text(
                            "${state.today.count { it.status == DoseStatus.TAKEN }} de ${state.today.size} doses",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                if (state.today.isEmpty()) {
                    AppCard { Text("Nenhuma dose para hoje.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    AppCard(contentPadding = PaddingValues(0.dp)) {
                        state.today.forEachIndexed { i, item ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            TodayDoseRow(item, state.now, onConfirm = { vm.confirm(item.dose.id) })
                        }
                    }
                }
            }
            item {
                SectionHeader("Remédios em uso") {
                    TextButton(onClick = onOpenHistory) { Text("Ver histórico") }
                }
            }
            if (state.active.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nenhum remédio em uso",
                        text = if (state.finishedCount > 0) "Os tratamentos anteriores estão no histórico." else "Toque em \"Adicionar remédio\" para cadastrar o primeiro.",
                    )
                }
            }
            items(state.active, key = { it.med.id }) { item -> ActiveMedCard(item, onClick = { onOpenMedication(item.med.id) }) }
        }
    }
}

@Composable
private fun TodayDoseRow(item: TodayDose, now: Long, onConfirm: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(Fmt.time(item.dose.scheduledAt), style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(52.dp))
        Column(Modifier.weight(1f)) {
            Text(item.med.name, style = MaterialTheme.typography.bodyMedium)
            val detail = when {
                item.canConfirm && item.status == DoseStatus.SCHEDULED -> "${item.med.doseText()} · ${Fmt.relative(item.dose.scheduledAt, now)}"
                else -> item.med.doseText()
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (item.canConfirm) {
            Button(onClick = onConfirm, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Dei a dose")
            }
        } else {
            val style = item.status.style()
            val label = if (item.status == DoseStatus.TAKEN) "✓ Dada ${Fmt.time(item.dose.takenAt!!)}" else style.label
            Pill(label, style.fg, style.bg)
        }
    }
}

@Composable
private fun ActiveMedCard(item: ActiveMed, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Medication, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.med.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${item.med.doseText()} · ${item.med.timesPerDay}x ao dia · ${item.med.times.replace(",", ", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("Dia ${item.day} de ${item.med.durationDays}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(item.progress, height = 6.dp)
    }
}

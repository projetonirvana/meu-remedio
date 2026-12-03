package com.projetonirvana.meuremedio.ui.home

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.projetonirvana.meuremedio.R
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
import com.projetonirvana.meuremedio.ui.components.ProgressBar
import com.projetonirvana.meuremedio.ui.components.SectionHeader
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PersonSummary(val person: PersonEntity, val activeMeds: Int, val nextDoseAt: Long?)

data class NextDose(val dose: DoseEntity, val med: MedicationEntity, val person: PersonEntity, val canConfirm: Boolean, val due: Boolean)

data class HomeState(
    val loading: Boolean = true,
    val now: Long = System.currentTimeMillis(),
    val people: List<PersonSummary> = emptyList(),
    val next: NextDose? = null,
    val todayTaken: Int = 0,
    val todayTotal: Int = 0,
)

class HomeViewModel(private val repo: MedRepository) : ViewModel() {
    private val today = LocalDate.now()
    private val windowStart = Fmt.startOfDay(today.minusDays(1))
    private val windowEnd = Fmt.startOfDay(today.plusDays(30))

    val state: StateFlow<HomeState> = combine(
        repo.observePeople(),
        repo.observeMedications(),
        repo.observeDosesBetween(windowStart, windowEnd),
        clockTicker(),
    ) { people, meds, doses, now ->
        val medById = meds.associateBy { it.id }
        val personById = people.associateBy { it.id }
        val todayDate = Fmt.localDate(now)
        val todayStart = Fmt.startOfDay(todayDate)
        val todayEnd = Fmt.startOfDay(todayDate.plusDays(1))
        val todays = doses.filter { it.scheduledAt in todayStart until todayEnd }
        val open = doses.filter { val s = it.status(now); s == DoseStatus.DUE || s == DoseStatus.SCHEDULED }

        val next = open.firstOrNull()?.let { d ->
            val med = medById[d.medicationId] ?: return@let null
            val person = personById[med.personId] ?: return@let null
            NextDose(d, med, person, d.canConfirm(now), d.status(now) == DoseStatus.DUE)
        }
        HomeState(
            loading = false,
            now = now,
            people = people.map { p ->
                val personMeds = meds.filter { it.personId == p.id }
                val personMedIds = personMeds.map { it.id }.toSet()
                PersonSummary(
                    person = p,
                    activeMeds = personMeds.count { Schedule.isActive(it, now) },
                    nextDoseAt = open.firstOrNull { it.medicationId in personMedIds }?.scheduledAt,
                )
            },
            next = next,
            todayTaken = todays.count { it.takenAt != null },
            todayTotal = todays.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun confirm(doseId: Long) {
        viewModelScope.launch { repo.markTaken(doseId) }
    }

    companion object {
        val Factory = appViewModelFactory { HomeViewModel(it.repository) }
    }
}

@Composable
fun HomeScreen(
    onOpenPerson: (Long) -> Unit,
    onAddPerson: () -> Unit,
    vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(Fmt.longDay(Fmt.localDate(state.now)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Família", style = MaterialTheme.typography.headlineMedium)
                }
            }
            state.next?.let { next -> item { NextDoseCard(next, state.now, onConfirm = { vm.confirm(next.dose.id) }) } }
            if (state.todayTotal > 0) {
                item {
                    AppCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Doses de hoje", style = MaterialTheme.typography.titleSmall)
                            Text("${state.todayTaken} de ${state.todayTotal} dadas", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(10.dp))
                        ProgressBar(state.todayTaken.toFloat() / state.todayTotal)
                    }
                }
            }
            if (!state.loading && state.people.isEmpty()) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Image(painterResource(R.drawable.logo), contentDescription = null, modifier = Modifier.size(140.dp).padding(top = 24.dp))
                        EmptyState(
                            title = "Bem-vindo ao Meu Remédio",
                            text = "Comece cadastrando uma pessoa da família. Depois é só adicionar os remédios dela.",
                        )
                    }
                }
            }
            if (state.people.isNotEmpty()) {
                item {
                    SectionHeader("Pessoas") {
                        Text("${state.people.size} cadastrada${if (state.people.size == 1) "" else "s"}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            items(state.people, key = { it.person.id }) { summary -> PersonRow(summary, state.now, onClick = { onOpenPerson(summary.person.id) }) }
        }
        ExtendedFloatingActionButton(
            onClick = onAddPerson,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Pessoa") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
}

@Composable
private fun NextDoseCard(next: NextDose, now: Long, onConfirm: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = scheme.primary, contentColor = scheme.onPrimary) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val label = if (next.due) "DOSE PENDENTE" else "PRÓXIMA DOSE · ${Fmt.relative(next.dose.scheduledAt, now).uppercase()}"
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Fmt.time(next.dose.scheduledAt), fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(12.dp))
                Text("${next.med.name} · ${next.med.doseText()}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("para ${next.person.name}", style = MaterialTheme.typography.titleSmall)
                if (next.canConfirm) {
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.onPrimary, contentColor = scheme.primary),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dei a dose")
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonRow(summary: PersonSummary, now: Long, onClick: () -> Unit) {
    val p = summary.person
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(p.name, p.colorIndex)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                val parts = listOfNotNull(
                    p.relation,
                    Fmt.age(LocalDate.ofEpochDay(p.birthEpochDay)),
                    when (summary.activeMeds) {
                        0 -> "nenhum em uso"
                        1 -> "1 remédio em uso"
                        else -> "${summary.activeMeds} remédios em uso"
                    },
                )
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (summary.nextDoseAt != null) {
                    Text(if (summary.nextDoseAt <= now) "pendente" else "próxima", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Fmt.time(summary.nextDoseAt), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                } else {
                    Text("—", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

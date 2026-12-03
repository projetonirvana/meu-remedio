package com.projetonirvana.meuremedio.ui.history

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.projetonirvana.meuremedio.domain.DoseUnit
import com.projetonirvana.meuremedio.ui.components.AppCard
import com.projetonirvana.meuremedio.ui.components.DatePickerDialogField
import com.projetonirvana.meuremedio.ui.components.EmptyState
import com.projetonirvana.meuremedio.ui.components.PersonAvatar
import com.projetonirvana.meuremedio.ui.components.Pill
import com.projetonirvana.meuremedio.ui.medication.ClickableField
import com.projetonirvana.meuremedio.ui.theme.AppTheme
import com.projetonirvana.meuremedio.util.Fmt
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    initialPersonId: Long?,
    vm: HistoryViewModel = viewModel(key = "history-$initialPersonId", factory = HistoryViewModel.factory(initialPersonId)),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showFilters by remember { mutableStateOf(false) }
    val f = state.filters

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Histórico", style = MaterialTheme.typography.headlineMedium)
                if (state.person != null) {
                    OutlinedButton(onClick = { vm.exportPdf(context)?.let(context::startActivity) }) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                }
            }
        }
        if (state.people.isEmpty()) {
            item { EmptyState("Nada por aqui ainda", "Cadastre uma pessoa e os remédios dela para ver o histórico.") }
            return@LazyColumn
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.people, key = { it.id }) { p ->
                    FilterChip(
                        selected = p.id == state.person?.id,
                        onClick = { vm.selectPerson(p.id) },
                        label = { Text(p.name, fontWeight = FontWeight.Bold) },
                        leadingIcon = { PersonAvatar(p.name, p.colorIndex, size = 26.dp) },
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = f.query,
                onValueChange = { q -> vm.updateFilters { it.copy(query = q) } },
                placeholder = { Text("Buscar remédio") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showFilters = true }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (f.activeCount > 0) "Filtros · ${f.activeCount}" else "Filtros")
                }
                if (f.names.isNotEmpty()) {
                    RemovableChip(f.names.joinToString()) { vm.updateFilters { it.copy(names = emptySet()) } }
                }
                if (f.from != null || f.to != null) {
                    RemovableChip("${f.from?.format(Fmt.dateShortYear) ?: "…"} – ${f.to?.format(Fmt.dateShortYear) ?: "hoje"}") {
                        vm.updateFilters { it.copy(from = null, to = null) }
                    }
                }
                if (f.ageMin != null || f.ageMax != null) {
                    RemovableChip("${f.ageMin ?: 0} a ${f.ageMax?.toString() ?: "+"} anos") { vm.updateFilters { it.copy(ageMin = null, ageMax = null) } }
                }
                if (f.units.isNotEmpty() || f.frequencies.isNotEmpty()) {
                    val label = (f.units.map { it.plural } + f.frequencies.sorted().map { if (it == 4) "4x+" else "${it}x" }).joinToString()
                    RemovableChip(label) { vm.updateFilters { it.copy(units = emptySet(), frequencies = emptySet()) } }
                }
            }
        }
        item {
            Text(
                "${state.rows.size} ${if (state.rows.size == 1) "tratamento" else "tratamentos"} · mais recentes primeiro",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.rows.isEmpty()) {
            item {
                EmptyState(
                    if (state.total == 0) "Nenhum remédio cadastrado" else "Nenhum resultado",
                    if (state.total == 0) "Os tratamentos de ${state.person?.name ?: "cada pessoa"} aparecem aqui." else "Tente remover algum filtro.",
                )
            }
        }
        items(state.rows, key = { it.med.id }) { TreatmentCard(it) }
    }

    if (showFilters) {
        FiltersSheet(
            initial = f,
            names = state.availableNames,
            countFor = { draft -> state.allRows.count { draft.matches(it) } },
            onDismiss = { showFilters = false },
            onApply = { vm.setFilters(it); showFilters = false },
        )
    }
}

@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label, maxLines = 1) },
        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remover filtro", modifier = Modifier.size(16.dp)) },
    )
}

@Composable
private fun TreatmentCard(row: TreatmentRow) {
    val x = AppTheme.extra
    val scheme = MaterialTheme.colorScheme
    val (fg, bg) = when (row.status) {
        TreatmentStatus.IN_PROGRESS -> scheme.onPrimaryContainer to scheme.primaryContainer
        TreatmentStatus.NOT_STARTED -> x.neutral to x.neutralSoft
        TreatmentStatus.COMPLETE -> x.ok to x.okSoft
        TreatmentStatus.WITH_MISSED -> x.warn to x.warnSoft
    }
    AppCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(row.med.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Pill(row.statusLabel(), fg, bg)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("PERÍODO", "${row.start.format(Fmt.dateShortYear)} – ${row.end.format(Fmt.dateShortYear)}", Modifier.weight(1.6f))
            Field("IDADE", row.ageText, Modifier.weight(0.8f))
            Field("DOSAGEM", row.dose, Modifier.weight(1.3f))
        }
    }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FiltersSheet(
    initial: HistoryFilters,
    names: List<String>,
    countFor: (HistoryFilters) -> Int,
    onDismiss: () -> Unit,
    onApply: (HistoryFilters) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var pickFrom by remember { mutableStateOf(false) }
    var pickTo by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Filtros", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = { draft = HistoryFilters(query = draft.query) }) { Text("Limpar tudo") }
            }

            FilterGroup("Nome do remédio") {
                FilterChip(
                    selected = draft.names.isEmpty(),
                    onClick = { draft = draft.copy(names = emptySet()) },
                    label = { Text("Todos") },
                )
                names.forEach { n ->
                    FilterChip(
                        selected = n in draft.names,
                        onClick = { draft = draft.copy(names = draft.names.toggle(n)) },
                        label = { Text(n) },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Período (início / fim)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClickableField(draft.from?.format(Fmt.date) ?: "", "De", onClick = { pickFrom = true }, modifier = Modifier.weight(1f))
                    ClickableField(draft.to?.format(Fmt.date) ?: "", "Até", onClick = { pickTo = true }, modifier = Modifier.weight(1f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Idade na época (anos)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AgeField(draft.ageMin, "de", Modifier.weight(1f)) { draft = draft.copy(ageMin = it) }
                    AgeField(draft.ageMax, "até", Modifier.weight(1f)) { draft = draft.copy(ageMax = it) }
                }
            }

            FilterGroup("Dosagem — unidade") {
                DoseUnit.entries.forEach { u ->
                    FilterChip(
                        selected = u in draft.units,
                        onClick = { draft = draft.copy(units = draft.units.toggle(u)) },
                        label = { Text(u.plural) },
                    )
                }
            }
            FilterGroup("Dosagem — vezes ao dia") {
                FREQUENCY_OPTIONS.forEach { n ->
                    FilterChip(
                        selected = n in draft.frequencies,
                        onClick = { draft = draft.copy(frequencies = draft.frequencies.toggle(n)) },
                        label = { Text(if (n == 4) "4x/dia ou +" else "${n}x/dia") },
                    )
                }
            }

            val count = countFor(draft)
            Button(onClick = { onApply(draft) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.medium) {
                Text("Mostrar $count ${if (count == 1) "tratamento" else "tratamentos"}")
            }
        }
    }
    if (pickFrom) {
        DatePickerDialogField(draft.from ?: LocalDate.now(), onDismiss = { pickFrom = false }) { draft = draft.copy(from = it); pickFrom = false }
    }
    if (pickTo) {
        DatePickerDialogField(draft.to ?: LocalDate.now(), onDismiss = { pickTo = false }) { draft = draft.copy(to = it); pickTo = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun AgeField(value: Int?, label: String, modifier: Modifier, onChange: (Int?) -> Unit) {
    OutlinedTextField(
        value = value?.toString() ?: "",
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(3).toIntOrNull()) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
    )
}

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

package com.projetonirvana.meuremedio.ui.person

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.projetonirvana.meuremedio.data.MedRepository
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.ui.appViewModelFactory
import com.projetonirvana.meuremedio.ui.components.ConfirmDialog
import com.projetonirvana.meuremedio.ui.components.DatePickerDialogField
import com.projetonirvana.meuremedio.ui.components.PersonAvatar
import com.projetonirvana.meuremedio.ui.theme.AppTheme
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

val RELATIONS = listOf("Filho(a)", "Mãe / Pai", "Avó / Avô", "Cônjuge", "Outro")

data class PersonForm(
    val loaded: Boolean = false,
    val id: Long = 0,
    val name: String = "",
    val birth: LocalDate? = null,
    val relation: String? = null,
    val colorIndex: Int = 0,
    val saving: Boolean = false,
    val done: Boolean = false,
    val deleted: Boolean = false,
) {
    val nameError get() = name.isBlank()
    val birthError get() = birth == null || birth.isAfter(LocalDate.now())
    val valid get() = !nameError && !birthError
}

class PersonEditViewModel(private val repo: MedRepository, private val personId: Long?) : ViewModel() {
    private val _form = MutableStateFlow(PersonForm())
    val form: StateFlow<PersonForm> = _form.asStateFlow()

    init {
        viewModelScope.launch {
            val p = personId?.let { repo.getPerson(it) }
            _form.value = if (p != null) {
                PersonForm(true, p.id, p.name, LocalDate.ofEpochDay(p.birthEpochDay), p.relation, p.colorIndex)
            } else {
                PersonForm(loaded = true, colorIndex = (0..5).random())
            }
        }
    }

    fun update(block: (PersonForm) -> PersonForm) = _form.update(block)

    fun save() {
        val f = _form.value
        if (!f.valid || f.saving) return
        _form.update { it.copy(saving = true) }
        viewModelScope.launch {
            repo.savePerson(PersonEntity(f.id, f.name.trim(), f.birth!!.toEpochDay(), f.relation, f.colorIndex))
            _form.update { it.copy(saving = false, done = true) }
        }
    }

    fun delete() {
        viewModelScope.launch {
            repo.getPerson(_form.value.id)?.let { repo.deletePerson(it) }
            _form.update { it.copy(deleted = true) }
        }
    }

    companion object {
        fun factory(personId: Long?) = appViewModelFactory { PersonEditViewModel(it.repository, personId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonEditScreen(
    personId: Long?,
    onDone: () -> Unit,
    onDeleted: () -> Unit,
    vm: PersonEditViewModel = viewModel(key = "person-edit-$personId", factory = PersonEditViewModel.factory(personId)),
) {
    val form by vm.form.collectAsStateWithLifecycle()
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var triedSave by remember { mutableStateOf(false) }

    LaunchedEffect(form.done) { if (form.done) onDone() }
    LaunchedEffect(form.deleted) { if (form.deleted) onDeleted() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (form.id == 0L) "Nova pessoa" else "Editar pessoa", style = MaterialTheme.typography.titleLarge) },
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
                ) { Text("Salvar pessoa") }
            }
        },
    ) { padding ->
        if (!form.loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PersonAvatar(form.name.ifBlank { "?" }, form.colorIndex, size = 88.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTheme.extra.people.forEachIndexed { i, (fg, _) ->
                        val selected = i == form.colorIndex
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(BorderStroke(3.dp, if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.background), CircleShape)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(fg)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { vm.update { it.copy(colorIndex = i) } }),
                        )
                    }
                }
            }
            OutlinedTextField(
                value = form.name,
                onValueChange = { v -> vm.update { it.copy(name = v) } },
                label = { Text("Nome") },
                singleLine = true,
                isError = triedSave && form.nameError,
                supportingText = if (triedSave && form.nameError) ({ Text("Informe o nome") }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = form.birth?.format(Fmt.date) ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text("Data de nascimento") },
                trailingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                isError = triedSave && form.birthError,
                supportingText = {
                    when {
                        form.birth != null && !form.birthError -> Text("Idade: ${Fmt.age(form.birth!!, withMonths = true)} (calculada automaticamente)", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        triedSave -> Text("Informe uma data válida")
                        else -> {}
                    }
                },
                interactionSource = remember { MutableInteractionSource() }.also { source ->
                    LaunchedEffect(source) {
                        source.interactions.collect { if (it is PressInteraction.Release) showDate = true }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Parentesco (opcional)", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RELATIONS.forEach { r ->
                        FilterChip(
                            selected = form.relation == r,
                            onClick = { vm.update { it.copy(relation = if (it.relation == r) null else r) } },
                            label = { Text(r) },
                        )
                    }
                }
            }
            if (form.id != 0L) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text("  Excluir pessoa", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showDate) {
        DatePickerDialogField(
            initial = form.birth,
            onDismiss = { showDate = false },
            onConfirm = { d -> vm.update { it.copy(birth = d) }; showDate = false },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Excluir ${form.name}?",
            text = "Os remédios e todo o histórico desta pessoa também serão apagados. Não dá para desfazer.",
            confirmLabel = "Excluir",
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; vm.delete() },
        )
    }
}

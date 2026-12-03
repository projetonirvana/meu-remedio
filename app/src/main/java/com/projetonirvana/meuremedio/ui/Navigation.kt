package com.projetonirvana.meuremedio.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.projetonirvana.meuremedio.AppContainer
import com.projetonirvana.meuremedio.MeuRemedioApp
import com.projetonirvana.meuremedio.ui.history.HistoryScreen
import com.projetonirvana.meuremedio.ui.home.HomeScreen
import com.projetonirvana.meuremedio.ui.medication.MedicationDetailScreen
import com.projetonirvana.meuremedio.ui.medication.MedicationEditScreen
import com.projetonirvana.meuremedio.ui.person.PersonEditScreen
import com.projetonirvana.meuremedio.ui.person.PersonScreen
import com.projetonirvana.meuremedio.ui.settings.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Cria a fábrica de ViewModel com acesso às dependências do app. */
inline fun <reified VM : ViewModel> appViewModelFactory(crossinline create: (AppContainer) -> VM): ViewModelProvider.Factory =
    viewModelFactory {
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MeuRemedioApp
            create(app.container)
        }
    }

/** Emite a hora atual a cada 30 s, para atualizar status como "Pendente" e "em 25 min". */
fun clockTicker(periodMillis: Long = 30_000L): Flow<Long> = flow {
    while (true) {
        emit(System.currentTimeMillis())
        delay(periodMillis)
    }
}

object Routes {
    const val HOME = "home"
    const val HISTORY = "history?personId={personId}"
    const val SETTINGS = "settings"
    const val PERSON = "person/{personId}"
    const val PERSON_EDIT = "personEdit?personId={personId}"
    const val MED_EDIT = "medEdit/{personId}?medId={medId}"
    const val MED_DETAIL = "medDetail/{medId}"

    fun history(personId: Long? = null) = "history?personId=${personId ?: -1}"
    fun person(id: Long) = "person/$id"
    fun personEdit(id: Long? = null) = "personEdit?personId=${id ?: -1}"
    fun medEdit(personId: Long, medId: Long? = null) = "medEdit/$personId?medId=${medId ?: -1}"
    fun medDetail(id: Long) = "medDetail/$id"
}

private data class TopLevel(val route: String, val navigateTo: String, val label: String, val icon: ImageVector)

private val topLevels = listOf(
    TopLevel(Routes.HOME, Routes.HOME, "Família", Icons.Rounded.Groups),
    TopLevel(Routes.HISTORY, Routes.history(), "Histórico", Icons.AutoMirrored.Rounded.FormatListBulleted),
    TopLevel(Routes.SETTINGS, Routes.SETTINGS, "Ajustes", Icons.Rounded.Tune),
)

@Composable
fun MeuRemedioNavHost(navController: NavHostController = rememberNavController()) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = topLevels.any { it.route == currentRoute }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    topLevels.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.navigateTo) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val longArg = { name: String -> navArgument(name) { type = NavType.LongType; defaultValue = -1L } }
        NavHost(navController, startDestination = Routes.HOME, modifier = Modifier.padding(padding)) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenPerson = { navController.navigate(Routes.person(it)) },
                    onAddPerson = { navController.navigate(Routes.personEdit()) },
                )
            }
            composable(Routes.HISTORY, arguments = listOf(longArg("personId"))) {
                HistoryScreen(initialPersonId = it.arguments?.getLong("personId")?.takeIf { id -> id > 0 })
            }
            composable(Routes.SETTINGS) { SettingsScreen() }
            composable(Routes.PERSON, arguments = listOf(longArg("personId"))) {
                val personId = it.arguments!!.getLong("personId")
                PersonScreen(
                    personId = personId,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(Routes.personEdit(personId)) },
                    onAddMedication = { navController.navigate(Routes.medEdit(personId)) },
                    onOpenMedication = { medId -> navController.navigate(Routes.medDetail(medId)) },
                    onOpenHistory = { navController.navigate(Routes.history(personId)) },
                )
            }
            composable(Routes.PERSON_EDIT, arguments = listOf(longArg("personId"))) {
                PersonEditScreen(
                    personId = it.arguments?.getLong("personId")?.takeIf { id -> id > 0 },
                    onDone = { navController.popBackStack() },
                    onDeleted = { navController.popBackStack(Routes.HOME, inclusive = false) },
                )
            }
            composable(Routes.MED_EDIT, arguments = listOf(longArg("personId"), longArg("medId"))) {
                MedicationEditScreen(
                    personId = it.arguments!!.getLong("personId"),
                    medicationId = it.arguments?.getLong("medId")?.takeIf { id -> id > 0 },
                    onDone = { navController.popBackStack() },
                )
            }
            composable(Routes.MED_DETAIL, arguments = listOf(longArg("medId"))) {
                MedicationDetailScreen(
                    medicationId = it.arguments!!.getLong("medId"),
                    onBack = { navController.popBackStack() },
                    onEdit = { personId, medId -> navController.navigate(Routes.medEdit(personId, medId)) },
                )
            }
        }
    }
}

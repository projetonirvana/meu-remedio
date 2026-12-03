package com.projetonirvana.meuremedio.ui.alarm

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.projetonirvana.meuremedio.MeuRemedioApp
import com.projetonirvana.meuremedio.data.AppSettings
import com.projetonirvana.meuremedio.data.db.DoseEntity
import com.projetonirvana.meuremedio.data.db.MedicationEntity
import com.projetonirvana.meuremedio.data.db.PersonEntity
import com.projetonirvana.meuremedio.domain.Schedule
import com.projetonirvana.meuremedio.domain.doseText
import com.projetonirvana.meuremedio.ui.theme.AppTheme
import com.projetonirvana.meuremedio.ui.theme.MeuRemedioTheme
import com.projetonirvana.meuremedio.util.Fmt
import kotlinx.coroutines.launch

/** Tela cheia do alarme: aparece por cima da tela de bloqueio no horário da dose. */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(intent: Intent) {
        val doseId = intent.getLongExtra(EXTRA_DOSE_ID, -1)
        val container = (application as MeuRemedioApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            var data by remember(doseId) { mutableStateOf<AlarmData?>(null) }
            var loaded by remember(doseId) { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(doseId) {
                val repo = container.repository
                val dose = repo.getDose(doseId)
                val med = dose?.let { repo.getMedication(it.medicationId) }
                val person = med?.let { repo.getPerson(it.personId) }
                data = if (dose != null && med != null && person != null) AlarmData(dose, med, person) else null
                loaded = true
            }
            MeuRemedioTheme(settings.theme) {
                when {
                    !loaded -> Box(Modifier.fillMaxSize().background(AppTheme.extra.alarmBackground))
                    data == null || data!!.dose.takenAt != null -> {
                        LaunchedEffect(Unit) { container.notifications.cancel(doseId); finish() }
                    }
                    else -> AlarmContent(
                        data = data!!,
                        settings = settings,
                        onTaken = {
                            scope.launch {
                                container.repository.markTaken(doseId)
                                finish()
                            }
                        },
                        onSilence = {
                            container.repository.silence(doseId)
                            finish()
                        },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_DOSE_ID = "dose_id"

        fun intent(context: Context, doseId: Long): Intent =
            Intent(context, AlarmActivity::class.java)
                .putExtra(EXTRA_DOSE_ID, doseId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

private data class AlarmData(val dose: DoseEntity, val med: MedicationEntity, val person: PersonEntity)

@Composable
private fun AlarmContent(data: AlarmData, settings: AppSettings, onTaken: () -> Unit, onSilence: () -> Unit) {
    val x = AppTheme.extra
    val stages = Schedule.stageTimes(data.dose.scheduledAt, settings.firstReminderMin, settings.secondReminderMin)
    val now = System.currentTimeMillis()
    val upcoming = stages.drop(1).filter { it > now }.map { Fmt.time(it) }
    Column(
        Modifier.fillMaxSize().background(x.alarmBackground).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("LEMBRETE DE REMÉDIO", color = x.alarmSubtle, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(168.dp).clip(CircleShape).background(x.alarmRing.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Box(Modifier.size(124.dp).clip(CircleShape).background(x.alarmRing), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(84.dp).clip(CircleShape).background(x.alarmButton), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Medication, contentDescription = null, tint = x.alarmOnButton, modifier = Modifier.size(42.dp))
                    }
                }
            }
            Text(Fmt.time(data.dose.scheduledAt), color = x.alarmOnBackground, fontSize = 72.sp, fontWeight = FontWeight.ExtraBold)
            Text("Hora do remédio de ${data.person.name}", color = x.alarmOnBackground, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text("${data.med.name} · ${data.med.doseText()}", color = x.alarmSubtle, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            data.med.notes?.let {
                Text(
                    "Obs.: $it",
                    color = x.alarmOnBackground,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).background(x.alarmRing).padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
        Button(
            onClick = onTaken,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(containerColor = x.alarmButton, contentColor = x.alarmOnButton),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text("Dei a dose", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSilence,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(2.dp, x.alarmSubtle),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = x.alarmOnBackground),
        ) { Text("Silenciar alarme", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        if (upcoming.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Sem confirmação, aviso de novo às ${upcoming.joinToString(" e ")}",
                color = x.alarmSubtle,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

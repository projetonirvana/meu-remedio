package com.projetonirvana.meuremedio.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.projetonirvana.meuremedio.MeuRemedioApp
import com.projetonirvana.meuremedio.data.AppSettings
import com.projetonirvana.meuremedio.ui.theme.MeuRemedioTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MeuRemedioApp).container

        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null && !container.notifications.canPostNotifications()) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            MeuRemedioTheme(mode = settings.theme) {
                MeuRemedioNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // A permissão de alarme exato pode ter mudado nos ajustes do sistema.
        val repo = (application as MeuRemedioApp).container.repository
        lifecycleScope.launch { repo.rescheduleAll() }
    }
}

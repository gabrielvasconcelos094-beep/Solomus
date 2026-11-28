package com.solomus.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.solomus.app.data.settings.AppSettings
import com.solomus.app.ui.SolomusRoot
import com.solomus.app.ui.theme.SolomusTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** Intent ainda não tratada (compartilhamento, seleção de texto, toque no widget). */
    private val pendingIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) pendingIntent.value = intent
        val container = (application as SolomusApp).container
        setContent {
            val settings by container.settings.settings.collectAsState(initial = null)
            val incoming by pendingIntent.collectAsState()
            val s = settings
            // Evita um "piscar" de tema: aguarda a leitura das preferências (milissegundos).
            if (s != null) {
                SolomusTheme(s) {
                    SolomusRoot(
                        container = container,
                        incomingIntent = incoming,
                        onIntentHandled = { pendingIntent.value = null },
                    )
                }
            } else {
                SolomusTheme(AppSettings()) { }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntent.value = intent
    }
}

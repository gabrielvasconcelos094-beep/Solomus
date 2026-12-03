package com.solomus.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.solomus.app.SolomusApp
import com.solomus.app.data.db.WidgetConfigEntity
import com.solomus.app.data.settings.AppSettings
import com.solomus.app.ui.components.FolioHeader
import com.solomus.app.ui.components.InkButton
import com.solomus.app.ui.components.RoundAction
import com.solomus.app.ui.components.notebookPage
import com.solomus.app.ui.theme.SolomusTheme
import com.solomus.app.ui.widgetconfig.WidgetConfigForm
import com.solomus.app.ui.widgetconfig.WidgetForm
import kotlinx.coroutines.launch

/**
 * Configuração de um widget: aberta ao adicioná-lo à tela inicial e, no Android 12+,
 * ao reconfigurá-lo (toque longo → configurar). Também acessível pelos ajustes do app.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Se o usuário sair sem confirmar, o sistema descarta o widget recém-adicionado.
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish(); return
        }
        val container = (application as SolomusApp).container

        setContent {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            val languages by container.library.observeLanguages().collectAsState(initial = emptyList())
            val collections by container.library.observeCollections().collectAsState(initial = emptyList())
            val words by container.library.observeWords().collectAsState(initial = emptyList())
            var config by remember { mutableStateOf<WidgetConfigEntity?>(null) }
            var form by remember { mutableStateOf<WidgetForm?>(null) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(widgetId) {
                val c = container.widgetUpdater.ensureConfig(widgetId)
                config = c
                form = WidgetForm.from(c)
            }

            SolomusTheme(settings) {
                Column(Modifier.fillMaxSize().notebookPage()) {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundAction(Icons.Outlined.Close, "Cancelar", { finish() })
                    }
                    val f = form ?: return@Column
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding()) {
                        FolioHeader("Widget", "Palavras na tela inicial", subtitle = "Escolha como as palavras aparecem e com que frequência mudam.")
                        Spacer(Modifier.height(22.dp))
                        val sample = words.firstOrNull()
                        WidgetConfigForm(
                            form = f, onChange = { form = it },
                            languages = languages, collections = collections,
                            sampleWord = sample?.word?.text ?: "Komorebi",
                            sampleLanguage = sample?.language?.name ?: "Japonês",
                        )
                        Spacer(Modifier.height(28.dp))
                        InkButton("Salvar widget", {
                            val base = config ?: return@InkButton
                            scope.launch {
                                container.widgetUpdater.saveConfig(f.applyTo(base))
                                setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                                finish()
                            }
                        }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Check)
                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

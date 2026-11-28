package com.solomus.app.ui

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solomus.app.AppContainer
import com.solomus.app.SolomusApp
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.WordEntity
import com.solomus.app.tts.SpeakResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Ações globais disponíveis a todas as telas (mensagens, pronúncia, cadastro rápido). */
class AppActions(
    val container: AppContainer,
    private val snackbar: SnackbarHostState,
    private val scope: CoroutineScope,
    val openQuickAdd: (prefill: String?) -> Unit,
) {
    fun message(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
        }
    }

    fun speak(word: WordEntity, language: LanguageEntity?) {
        scope.launch {
            val s = container.settings.current()
            val text = if (s.speakOriginalScript && !word.originalScript.isNullOrBlank()) word.originalScript else word.text
            val result = container.pronunciation.speak(
                text = text,
                languageTag = language?.code,
                languageName = language?.name,
                rate = s.speechRate,
                pitch = s.speechPitch,
                engine = s.ttsEngine,
            )
            when (result) {
                is SpeakResult.Spoken -> if (result.needsNetwork) message("Esta voz depende de conexão com a internet.")
                is SpeakResult.LanguageUnavailable -> message(
                    if (result.languageName != null) "Não há voz instalada para ${result.languageName.lowercase()}."
                    else "Não há voz instalada para este idioma.",
                )
                SpeakResult.EngineUnavailable -> message("A síntese de voz não está disponível neste aparelho.")
            }
        }
    }
}

val LocalActions = staticCompositionLocalOf<AppActions> { error("AppActions não fornecido") }

fun Context.container(): AppContainer = (applicationContext as SolomusApp).container

/** Cria um ViewModel com acesso ao contêiner de dependências. */
@Composable
inline fun <reified VM : ViewModel> solomusViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = LocalContext.current.container()
    val factory: ViewModelProvider.Factory = viewModelFactory { initializer { create(container) } }
    return viewModel(key = key, factory = factory)
}

package com.solomus.app.data.repo

import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.WordDraft
import kotlinx.coroutines.flow.first

/**
 * Pequeno conjunto de palavras reais, inserido apenas quando o usuário escolhe
 * "Começar com palavras de exemplo" na biblioteca vazia. Podem ser editadas ou excluídas.
 */
object SampleLibrary {

    private data class Sample(
        val text: String,
        val language: String,
        val original: String = "",
        val translit: String = "",
        val ipa: String = "",
        val definition: String,
        val translation: String,
        val categories: List<String>,
        val collection: Int,
    )

    private val samples = listOf(
        Sample("Komorebi", "Japonês", "木漏れ日", "komorebi", "ko̞mo̞ɾe̞bi",
            "A luz do sol que se filtra através das folhas das árvores.", "luz entre as folhas", listOf("natureza", "luz"), 0),
        Sample("Waldeinsamkeit", "Alemão", ipa = "ˈvaltˌʔaɪ̯nzaːmkaɪ̯t",
            definition = "A sensação de estar sozinho na floresta, entre a solidão e a comunhão com a natureza.",
            translation = "solidão da floresta", categories = listOf("natureza", "solidão"), collection = 0),
        Sample("Petrichor", "Inglês", ipa = "ˈpɛtrɪkɔː",
            definition = "O cheiro característico da terra seca quando começa a chover.",
            translation = "cheiro de chuva sobre a terra", categories = listOf("natureza"), collection = 0),
        Sample("Sehnsucht", "Alemão", ipa = "ˈzeːnˌzʊxt",
            definition = "Anseio intenso e melancólico por algo distante, indefinido ou inalcançável.",
            translation = "anseio, nostalgia", categories = listOf("desejo", "nostalgia"), collection = 1),
        Sample("Saudade", "Português", ipa = "sawˈdadʒi",
            definition = "Lembrança nostálgica e afetuosa de alguém ou de algo ausente, acompanhada do desejo de revê-lo.",
            translation = "saudade", categories = listOf("nostalgia"), collection = 1),
        Sample("Meraki", "Grego", "μεράκι", "meráki", "meˈraci",
            "Fazer algo com alma, criatividade e amor, deixando na obra um pouco de si.", "dedicação de alma",
            listOf("sentimentos"), 1),
    )

    suspend fun install(repo: LibraryRepository) {
        val languages: List<LanguageEntity> = repo.observeLanguages().first()
        fun lang(name: String) = languages.firstOrNull { it.name == name }?.id
        val nature = repo.saveCollection(null, "Palavras da natureza", "Luz, chuva, floresta: o mundo vegetal na língua.", "moss", "leaf")
        val feelings = repo.saveCollection(null, "Palavras sobre sentimentos", "O que sentimos e quase não sabemos dizer.", "wine", "moon")
        val collections = listOf(nature, feelings)
        val ids = samples.associate { s ->
            s.text to repo.saveWord(
                WordDraft(
                    text = s.text,
                    languageId = lang(s.language),
                    originalScript = s.original,
                    transliteration = s.translit,
                    ipa = s.ipa,
                    definition = s.definition,
                    translation = s.translation,
                    categories = s.categories,
                    collectionIds = setOf(collections[s.collection]),
                ),
            )
        }
        repo.addRelation(ids.getValue("Komorebi"), ids.getValue("Petrichor"), RelationType.THEME, "natureza")
        repo.addRelation(ids.getValue("Komorebi"), ids.getValue("Waldeinsamkeit"), RelationType.THEME, "natureza")
        repo.addRelation(ids.getValue("Sehnsucht"), ids.getValue("Saudade"), RelationType.MEANING, "desejo e nostalgia")
    }
}

package com.solomus.app.data.repo

import androidx.room.withTransaction
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.CollectionWithCount
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.RelatedWordRow
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.db.WordCategoryCrossRef
import com.solomus.app.data.db.WordCollectionCrossRef
import com.solomus.app.data.db.WordEntity
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.db.WordRelationEntity
import com.solomus.app.data.images.ImageStore
import com.solomus.app.domain.ImageFrame
import com.solomus.app.domain.RelationType
import com.solomus.app.domain.WordImage
import com.solomus.app.domain.TextNormalizer
import com.solomus.app.domain.WordDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Ponto único de acesso à biblioteca: palavras, idiomas, categorias, coleções e relações.
 * Todas as operações compostas acontecem dentro de transações para preservar a integridade.
 */
class LibraryRepository(
    private val db: SolomusDatabase,
    private val images: ImageStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Escopo do app: quando presente, todas as telas compartilham uma única observação da biblioteca. */
    private val scope: CoroutineScope? = null,
) {
    private val words = db.wordDao()
    private val languages = db.languageDao()
    private val categories = db.categoryDao()
    private val collections = db.collectionDao()
    private val relations = db.relationDao()

    // ---------- Palavras ----------

    private val sharedWords: Flow<List<WordFull>> =
        scope?.let { words.observeAll().shareIn(it, SharingStarted.WhileSubscribed(5_000), replay = 1) } ?: words.observeAll()

    /** A biblioteca completa. Com escopo, uma só consulta atende a todas as telas abertas. */
    fun observeWords(): Flow<List<WordFull>> = sharedWords
    fun observeWord(id: Long): Flow<WordFull?> = words.observeById(id)
    fun observeCount(): Flow<Int> = words.observeCount()

    /** Mapa id → número de catálogo (1 = primeira palavra guardada). */
    fun observeCatalogNumbers(): Flow<Map<Long, Int>> =
        words.observeIdsInCatalogOrder().map { ids -> ids.withIndex().associate { it.value to it.index + 1 } }

    suspend fun getWordFull(id: Long): WordFull? = words.getFull(id)

    suspend fun draftFor(id: Long): WordDraft? {
        val full = words.getFull(id) ?: return null
        val w = full.word
        return WordDraft(
            id = w.id,
            text = w.text,
            languageId = w.languageId,
            originalScript = w.originalScript.orEmpty(),
            transliteration = w.transliteration.orEmpty(),
            ipa = w.ipa.orEmpty(),
            definition = w.definition.orEmpty(),
            translation = w.translation.orEmpty(),
            note = w.note.orEmpty(),
            example = w.example.orEmpty(),
            foundSentence = w.foundSentence.orEmpty(),
            source = w.source.orEmpty(),
            favorite = w.favorite,
            image = w.imageFile?.let { f ->
                WordImage(f, w.imageWidth ?: 0, w.imageHeight ?: 0, w.imageCaption.orEmpty(), ImageFrame.fromKey(w.imageStyle))
            },
            categories = full.categories.map { it.name },
            collectionIds = full.collections.map { it.id }.toSet(),
        )
    }

    /**
     * Cria ou atualiza uma palavra. Apenas o texto é obrigatório.
     * @return o id da palavra salva.
     * @throws IllegalArgumentException se o texto estiver vazio.
     */
    suspend fun saveWord(draft: WordDraft): Long {
        val text = draft.text.trim()
        require(text.isNotEmpty()) { "A palavra não pode ficar vazia." }
        val now = clock()
        var replacedImage: String? = null
        val savedId = db.withTransaction {
            val existing = draft.id?.let { words.getById(it) }
            if (existing?.imageFile != null && existing.imageFile != draft.image?.file) replacedImage = existing.imageFile
            val entity = WordEntity(
                id = existing?.id ?: 0,
                uid = existing?.uid ?: UUID.randomUUID().toString(),
                text = text,
                languageId = draft.languageId,
                originalScript = TextNormalizer.orNull(draft.originalScript),
                transliteration = TextNormalizer.orNull(draft.transliteration),
                ipa = TextNormalizer.orNull(draft.ipa),
                definition = TextNormalizer.orNull(draft.definition),
                translation = TextNormalizer.orNull(draft.translation),
                note = TextNormalizer.orNull(draft.note),
                example = TextNormalizer.orNull(draft.example),
                foundSentence = TextNormalizer.orNull(draft.foundSentence),
                source = TextNormalizer.orNull(draft.source),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                favorite = draft.favorite,
                imageFile = draft.image?.file,
                imageCaption = draft.image?.caption?.let(TextNormalizer::orNull),
                imageStyle = draft.image?.frame?.key,
                imageWidth = draft.image?.width,
                imageHeight = draft.image?.height,
            )
            val id = if (existing == null) words.insert(entity) else {
                words.update(entity); entity.id
            }
            setCategoriesInternal(id, draft.categories)
            collections.clearForWord(id)
            if (draft.collectionIds.isNotEmpty()) {
                collections.link(draft.collectionIds.map { WordCollectionCrossRef(id, it, now) })
            }
            id
        }
        // O arquivo antigo só é apagado depois que a troca foi gravada com sucesso.
        replacedImage?.let { images?.delete(it) }
        return savedId
    }

    /** Cadastro rápido: só a palavra e, opcionalmente, o idioma. */
    suspend fun quickAdd(text: String, languageId: Long?, collectionId: Long? = null): Long =
        saveWord(WordDraft(text = text, languageId = languageId, collectionIds = setOfNotNull(collectionId)))

    private suspend fun setCategoriesInternal(wordId: Long, names: List<String>) {
        categories.clearForWord(wordId)
        val clean = names.map(TextNormalizer::categoryName).filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        val ids = clean.map { name ->
            categories.findByName(name)?.id ?: categories.insert(CategoryEntity(name = name, sortOrder = categories.nextOrder()))
        }
        // Categorias sem palavras são mantidas: são do usuário, que decide quando excluí-las.
        if (ids.isNotEmpty()) categories.link(ids.map { WordCategoryCrossRef(wordId, it) })
    }

    suspend fun deleteWord(id: Long) {
        val image = words.getById(id)?.imageFile
        words.delete(id)
        images?.delete(image)
    }

    /** Apaga arquivos de imagem que nenhuma palavra referencia. */
    suspend fun sweepImages(): Int = images?.sweepOrphans(words.imageFiles().toSet()) ?: 0

    suspend fun setFavorite(id: Long, favorite: Boolean) = words.setFavorite(id, favorite, clock())

    /** Palavras com o mesmo texto (sem diferenciar maiúsculas), para avisar sobre duplicatas. */
    suspend fun findDuplicates(text: String, excludeId: Long?): List<WordEntity> =
        words.findByText(text.trim()).filter { it.id != excludeId }

    // ---------- Idiomas ----------

    fun observeLanguages(): Flow<List<LanguageEntity>> = languages.observeAll()

    suspend fun addLanguage(name: String, code: String?): Long {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Informe o nome do idioma." }
        languages.findByName(clean)?.let { return it.id }
        return languages.insert(LanguageEntity(name = clean, code = TextNormalizer.orNull(code), builtin = false))
    }

    suspend fun updateLanguage(language: LanguageEntity) = languages.update(language)
    suspend fun deleteLanguage(id: Long) = languages.deleteCustom(id)

    // ---------- Categorias ----------

    fun observeCategories(): Flow<List<CategoryEntity>> = categories.observeAll()
    fun observeCategoryUsage() = categories.observeUsage()

    // ---------- Coleções ----------

    fun observeCollections(): Flow<List<CollectionWithCount>> = collections.observeWithCounts()
    fun observeCollection(id: Long): Flow<CollectionEntity?> = collections.observeById(id)
    fun observeCollectionWords(id: Long): Flow<List<WordFull>> = collections.observeWords(id)

    suspend fun saveCollection(
        id: Long?,
        name: String,
        description: String?,
        colorKey: String,
        symbolKey: String?,
    ): Long {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Dê um nome à coleção." }
        val existing = id?.let { collections.getById(it) }
        return if (existing == null) {
            collections.insert(
                CollectionEntity(
                    uid = UUID.randomUUID().toString(),
                    name = clean,
                    description = TextNormalizer.orNull(description),
                    colorKey = colorKey,
                    symbolKey = symbolKey,
                    createdAt = clock(),
                    sortOrder = collections.nextOrder(),
                ),
            )
        } else {
            collections.update(
                existing.copy(
                    name = clean,
                    description = TextNormalizer.orNull(description),
                    colorKey = colorKey,
                    symbolKey = symbolKey,
                ),
            )
            existing.id
        }
    }

    /** Exclui a coleção; as palavras permanecem na biblioteca. */
    suspend fun deleteCollection(id: Long) = collections.delete(id)

    suspend fun addToCollection(collectionId: Long, wordIds: Collection<Long>) {
        val now = clock()
        collections.link(wordIds.map { WordCollectionCrossRef(it, collectionId, now) })
    }

    suspend fun removeFromCollection(collectionId: Long, wordId: Long) = collections.unlink(wordId, collectionId)

    // ---------- Relações ----------

    fun observeRelations(wordId: Long): Flow<List<RelatedWordRow>> = relations.observeFor(wordId)

    fun observeRelationTypes() = db.relationTypeDao().observeAll()

    suspend fun addRelation(wordId: Long, otherId: Long, type: RelationType, note: String?): Boolean =
        addRelation(wordId, otherId, type.key, note)

    suspend fun addRelation(wordId: Long, otherId: Long, typeKey: String, note: String?): Boolean {
        if (wordId == otherId) return false
        val (a, b) = if (wordId < otherId) wordId to otherId else otherId to wordId
        val id = relations.insert(
            WordRelationEntity(wordAId = a, wordBId = b, type = typeKey, note = TextNormalizer.orNull(note), createdAt = clock()),
        )
        return id != -1L
    }

    suspend fun deleteRelation(id: Long) = relations.delete(id)
}

package com.solomus.app.data.repo

import androidx.room.withTransaction
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.IdUsage
import com.solomus.app.data.db.KeyUsage
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.RelationTypeEntity
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.domain.TextNormalizer
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Organização da biblioteca: idiomas, categorias, ordem das coleções e tipos de relação.
 *
 * Integridade:
 * - As palavras guardam o id do idioma/categoria, nunca o nome: renomear não rompe nenhum vínculo.
 * - Excluir nunca apaga palavras. Um idioma em uso só sai depois de suas palavras serem levadas a outro
 *   idioma (ou ficarem sem idioma); uma categoria em uso pode ser mesclada em outra.
 * - Cada operação composta roda em uma transação.
 */
class OrganizerRepository(private val db: SolomusDatabase) {
    private val languages = db.languageDao()
    private val categories = db.categoryDao()
    private val collections = db.collectionDao()
    private val relations = db.relationDao()
    private val types = db.relationTypeDao()

    sealed interface Result {
        data object Ok : Result
        /** Já existe outro item com esse nome; a interface pode oferecer a mesclagem. */
        data class NameTaken(val otherId: Long, val otherName: String) : Result
        data class Invalid(val message: String) : Result
    }

    // ---------------------------------------------------------------- idiomas

    fun observeLanguageUsage(): Flow<List<IdUsage>> = languages.observeUsage()

    suspend fun saveLanguage(id: Long?, name: String, code: String?): Result = db.withTransaction {
        val clean = TextNormalizer.categoryName(name)
        if (clean.isEmpty()) return@withTransaction Result.Invalid("Informe o nome do idioma.")
        val other = languages.findByName(clean)
        if (other != null && other.id != id) return@withTransaction Result.NameTaken(other.id, other.name)
        val codeClean = TextNormalizer.orNull(code)?.lowercase()
        if (id == null) {
            val order = (languages.getAll().maxOfOrNull { it.sortOrder } ?: -1) + 1
            languages.insert(LanguageEntity(name = clean, code = codeClean, builtin = false, sortOrder = order))
        } else {
            val current = languages.getById(id) ?: return@withTransaction Result.Invalid("Idioma não encontrado.")
            languages.update(current.copy(name = clean, code = codeClean))
        }
        Result.Ok
    }

    /** Exclui um idioma; suas palavras passam para [reassignTo] (ou ficam sem idioma, se nulo). */
    suspend fun deleteLanguage(id: Long, reassignTo: Long?) = db.withTransaction {
        require(reassignTo != id)
        languages.reassignWords(id, reassignTo)
        languages.delete(id)
    }

    suspend fun moveLanguage(id: Long, delta: Int) = db.withTransaction {
        reorder(languages.getAll().map { it.id }, id, delta) { lid, order -> languages.setOrder(lid, order) }
    }

    // ---------------------------------------------------------------- categorias

    fun observeCategoryCounts(): Flow<List<IdUsage>> = categories.observeLinkCounts()

    suspend fun saveCategory(id: Long?, name: String, colorKey: String?, symbolKey: String?): Result = db.withTransaction {
        val clean = TextNormalizer.categoryName(name)
        if (clean.isEmpty()) return@withTransaction Result.Invalid("Dê um nome à categoria.")
        val other = categories.findByName(clean)
        if (other != null && other.id != id) return@withTransaction Result.NameTaken(other.id, other.name)
        if (id == null) {
            categories.insert(CategoryEntity(name = clean, colorKey = colorKey, symbolKey = symbolKey, sortOrder = categories.nextOrder()))
        } else {
            val current = categories.getById(id) ?: return@withTransaction Result.Invalid("Categoria não encontrada.")
            categories.update(current.copy(name = clean, colorKey = colorKey, symbolKey = symbolKey))
        }
        Result.Ok
    }

    /** Mescla [from] em [to]: as palavras de [from] passam a [to], sem duplicar vínculos. */
    suspend fun mergeCategories(from: Long, to: Long) = db.withTransaction {
        require(from != to)
        categories.copyLinks(from, to)
        categories.delete(from)
    }

    /** Exclui a categoria; as palavras continuam na biblioteca, apenas sem ela. */
    suspend fun deleteCategory(id: Long) = categories.delete(id)

    suspend fun moveCategory(id: Long, delta: Int) = db.withTransaction {
        reorder(categories.getAll().map { it.id }, id, delta) { cid, order -> categories.setOrder(cid, order) }
    }

    // ---------------------------------------------------------------- coleções (ordem dos capítulos)

    suspend fun moveCollection(id: Long, delta: Int) = db.withTransaction {
        reorder(collections.getAll().map { it.id }, id, delta) { cid, order -> collections.setOrder(cid, order) }
    }

    // ---------------------------------------------------------------- tipos de relação

    fun observeRelationTypes(): Flow<List<RelationTypeEntity>> = types.observeAll()
    fun observeRelationTypeUsage(): Flow<List<KeyUsage>> = relations.observeTypeUsage()

    suspend fun saveRelationType(key: String?, label: String): Result = db.withTransaction {
        val clean = TextNormalizer.categoryName(label)
        if (clean.isEmpty()) return@withTransaction Result.Invalid("Dê um nome ao tipo de relação.")
        val all = types.getAll()
        if (all.any { it.key != key && it.label.equals(clean, ignoreCase = true) }) {
            return@withTransaction Result.Invalid("Já existe um tipo com esse nome.")
        }
        if (key == null) {
            types.insert(RelationTypeEntity("custom-${UUID.randomUUID()}", clean, types.nextOrder(), builtin = false))
        } else {
            all.firstOrNull { it.key == key }?.let { types.update(it.copy(label = clean)) }
        }
        Result.Ok
    }

    /**
     * Exclui um tipo. As relações dele passam para [reassignTo] ou, se nulo, são removidas.
     * O último tipo restante não pode ser excluído.
     */
    suspend fun deleteRelationType(key: String, reassignTo: String?): Result = db.withTransaction {
        if (types.getAll().size <= 1) return@withTransaction Result.Invalid("É preciso manter ao menos um tipo de relação.")
        if (reassignTo != null && reassignTo != key) relations.retype(key, reassignTo)
        relations.deleteByType(key)
        types.delete(key)
        Result.Ok
    }

    suspend fun moveRelationType(key: String, delta: Int) = db.withTransaction {
        val keys = types.getAll().map { it.key }
        val i = keys.indexOf(key)
        val j = (i + delta).coerceIn(0, keys.lastIndex)
        if (i < 0 || i == j) return@withTransaction
        val list = keys.toMutableList().apply { add(j, removeAt(i)) }
        list.forEachIndexed { order, k -> types.setOrder(k, order) }
    }

    private suspend fun reorder(ids: List<Long>, id: Long, delta: Int, write: suspend (Long, Int) -> Unit) {
        val i = ids.indexOf(id)
        val j = (i + delta).coerceIn(0, ids.lastIndex)
        if (i < 0 || i == j) return
        val list = ids.toMutableList().apply { add(j, removeAt(i)) }
        list.forEachIndexed { order, x -> write(x, order) }
    }
}

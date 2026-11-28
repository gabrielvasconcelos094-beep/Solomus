package com.solomus.app.data.backup

import androidx.room.withTransaction
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.DailyWordEntity
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.db.WordCategoryCrossRef
import com.solomus.app.data.db.WordCollectionCrossRef
import com.solomus.app.data.db.WordEntity
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.db.WordRelationEntity
import com.solomus.app.domain.TextNormalizer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ImportMode(val label: String, val description: String) {
    MERGE_SKIP("Mesclar, mantendo as minhas", "Adiciona as palavras novas. Duplicadas ficam como estão na sua biblioteca."),
    MERGE_UPDATE("Mesclar, atualizando duplicadas", "Adiciona as novas e atualiza as duplicadas com os dados do arquivo."),
    REPLACE("Substituir a biblioteca", "Apaga a biblioteca atual e restaura exatamente o conteúdo do arquivo. Uma cópia de segurança é criada antes."),
}

data class ImportPreview(
    val backup: BackupFile,
    val warnings: List<String>,
    val totalWords: Int,
    val newWords: Int,
    val duplicates: List<String>,
    val collections: Int,
    val relations: Int,
    val languages: Int,
    val exportedAt: Long,
)

data class ImportReport(val added: Int, val updated: Int, val skipped: Int)

class BackupManager(
    private val db: SolomusDatabase,
    private val backupDir: File,
    private val appVersion: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    // ---------- Exportação ----------

    suspend fun snapshot(): BackupFile = db.withTransaction {
        val words = db.wordDao().getAllFull()
        val collections = db.collectionDao().getAll()
        val collectionUid = collections.associate { it.id to it.uid }
        val wordUid = words.associate { it.word.id to it.word.uid }
        val usedLanguages = db.languageDao().getAll()
        BackupFile(
            exportedAt = clock(),
            appVersion = appVersion,
            languages = usedLanguages.map { BackupLanguage(it.name, it.code) },
            collections = collections.map {
                BackupCollection(it.uid, it.name, it.description, it.colorKey, it.symbolKey, it.createdAt)
            },
            words = words.map { it.toBackup(collectionUid) },
            relations = db.relationDao().getAll().mapNotNull { r ->
                val a = wordUid[r.wordAId] ?: return@mapNotNull null
                val b = wordUid[r.wordBId] ?: return@mapNotNull null
                BackupRelation(a, b, r.type, r.note)
            },
            dailyHistory = db.dailyWordDao().getAll().mapNotNull { d ->
                wordUid[d.wordId]?.let { BackupDaily(d.day, it) }
            },
        )
    }

    suspend fun exportJson(): String = BackupCodec.encode(snapshot())

    suspend fun exportCsv(): String = CsvExporter.export(db.wordDao().getAllFull())

    // ---------- Importação ----------

    suspend fun preview(text: String): Result<ImportPreview> {
        return when (val decoded = BackupCodec.decode(text, clock())) {
            is DecodeResult.Failure -> Result.failure(ImportException(decoded.message))
            is DecodeResult.Success -> {
                val backup = decoded.backup
                val existing = db.wordDao().getAllFull()
                val index = DuplicateIndex(existing)
                val duplicates = backup.words.filter { index.match(it) != null }.map { it.text }
                Result.success(
                    ImportPreview(
                        backup = backup,
                        warnings = decoded.warnings,
                        totalWords = backup.words.size,
                        newWords = backup.words.size - duplicates.size,
                        duplicates = duplicates,
                        collections = backup.collections.size,
                        relations = backup.relations.size,
                        languages = backup.languages.size,
                        exportedAt = backup.exportedAt,
                    ),
                )
            }
        }
    }

    /**
     * Aplica um backup já validado. Toda a operação ocorre em uma única transação:
     * se qualquer passo falhar, nada é alterado na biblioteca.
     */
    suspend fun apply(backup: BackupFile, mode: ImportMode): ImportReport {
        if (mode == ImportMode.REPLACE) writeSafetyCopy()
        return db.withTransaction {
            if (mode == ImportMode.REPLACE) {
                db.dailyWordDao().deleteAll()
                db.wordDao().deleteAll()
                db.collectionDao().deleteAll()
                db.categoryDao().deleteAll()
                db.languageDao().deleteAllCustom()
            }
            val languageIds = resolveLanguages(backup)
            val collectionIds = resolveCollections(backup.collections)
            val index = DuplicateIndex(db.wordDao().getAllFull())
            val uidToId = mutableMapOf<String, Long>()
            var added = 0
            var updated = 0
            var skipped = 0
            for (bw in backup.words) {
                val match = if (mode == ImportMode.REPLACE) null else index.match(bw)
                val languageId = bw.language?.let { languageIds[it.lowercase()] }
                if (match != null) {
                    uidToId[bw.uid] = match.id
                    if (mode == ImportMode.MERGE_UPDATE) {
                        db.wordDao().update(bw.toEntity(match.id, match.uid, languageId, match.createdAt))
                        linkCategories(match.id, bw.categories, replace = true)
                        linkCollections(match.id, bw.collections.mapNotNull { collectionIds[it] })
                        updated++
                    } else {
                        // Mantém a palavra existente, mas acrescenta coleções do arquivo.
                        linkCollections(match.id, bw.collections.mapNotNull { collectionIds[it] })
                        skipped++
                    }
                } else {
                    val uid = if (db.wordDao().findByUid(bw.uid) == null) bw.uid else java.util.UUID.randomUUID().toString()
                    val id = db.wordDao().insert(bw.toEntity(0, uid, languageId, bw.createdAt))
                    uidToId[bw.uid] = id
                    linkCategories(id, bw.categories, replace = false)
                    linkCollections(id, bw.collections.mapNotNull { collectionIds[it] })
                    added++
                }
            }
            for (r in backup.relations) {
                val a = uidToId[r.a] ?: continue
                val b = uidToId[r.b] ?: continue
                if (a == b) continue
                db.relationDao().insert(
                    WordRelationEntity(
                        wordAId = minOf(a, b), wordBId = maxOf(a, b), type = r.type, note = r.note, createdAt = clock(),
                    ),
                )
            }
            for (d in backup.dailyHistory) {
                val id = uidToId[d.word] ?: continue
                if (mode == ImportMode.REPLACE || db.dailyWordDao().get(d.day) == null) {
                    db.dailyWordDao().upsert(DailyWordEntity(d.day, id, clock()))
                }
            }
            db.categoryDao().pruneUnused()
            ImportReport(added, updated, skipped)
        }
    }

    private suspend fun resolveLanguages(backup: BackupFile): Map<String, Long> {
        val dao = db.languageDao()
        val names = (backup.languages.map { it.name to it.code } +
            backup.words.mapNotNull { w -> w.language?.let { it to null } })
            .distinctBy { it.first.lowercase() }
        val result = mutableMapOf<String, Long>()
        for ((name, code) in names) {
            val id = dao.findByName(name)?.id ?: dao.insert(LanguageEntity(name = name, code = code))
            if (id > 0) result[name.lowercase()] = id
        }
        return result
    }

    private suspend fun resolveCollections(list: List<BackupCollection>): Map<String, Long> {
        val dao = db.collectionDao()
        val result = mutableMapOf<String, Long>()
        for (c in list) {
            val existing = dao.findByUid(c.uid) ?: dao.findByName(c.name)
            result[c.uid] = existing?.id ?: dao.insert(
                CollectionEntity(
                    uid = c.uid, name = c.name, description = c.description,
                    colorKey = c.color, symbolKey = c.symbol, createdAt = c.createdAt,
                ),
            )
        }
        return result
    }

    private suspend fun linkCategories(wordId: Long, names: List<String>, replace: Boolean) {
        val dao = db.categoryDao()
        if (replace) dao.clearForWord(wordId)
        val ids = names.map { n -> dao.findByName(n)?.id ?: dao.insert(CategoryEntity(name = n)) }.filter { it > 0 }
        if (ids.isNotEmpty()) dao.link(ids.map { WordCategoryCrossRef(wordId, it) })
    }

    private suspend fun linkCollections(wordId: Long, collectionIds: List<Long>) {
        if (collectionIds.isEmpty()) return
        val now = clock()
        db.collectionDao().link(collectionIds.map { WordCollectionCrossRef(wordId, it, now) })
    }

    // ---------- Cópias de segurança automáticas ----------

    data class SafetyCopy(val file: File, val createdAt: Long, val sizeBytes: Long)

    suspend fun writeSafetyCopy(): File? {
        if (db.wordDao().count() == 0) return null
        backupDir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(clock()))
        val file = File(backupDir, "solomus-auto-$stamp.json")
        file.writeText(exportJson())
        backupDir.listFiles { f -> f.name.startsWith("solomus-auto-") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_SAFETY_COPIES)
            ?.forEach { it.delete() }
        return file
    }

    fun listSafetyCopies(): List<SafetyCopy> =
        backupDir.listFiles { f -> f.name.startsWith("solomus-auto-") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { SafetyCopy(it, it.lastModified(), it.length()) }
            .orEmpty()

    companion object {
        const val MAX_SAFETY_COPIES = 5
    }
}

class ImportException(message: String) : Exception(message)

/** Localiza duplicatas por uid e, em seguida, por texto + idioma (sem diferenciar acentos/maiúsculas). */
private class DuplicateIndex(existing: List<WordFull>) {
    private val byUid = existing.associate { it.word.uid to it.word }
    private val byKey = existing.associate { key(it.word.text, it.language?.name) to it.word }

    fun match(w: BackupWord): WordEntity? = byUid[w.uid] ?: byKey[key(w.text, w.language)]

    private fun key(text: String, language: String?) =
        TextNormalizer.fold(text.trim()) + "|" + TextNormalizer.fold(language.orEmpty().trim())
}

private fun WordFull.toBackup(collectionUid: Map<Long, String>) = BackupWord(
    uid = word.uid,
    text = word.text,
    language = language?.name,
    originalScript = word.originalScript,
    transliteration = word.transliteration,
    ipa = word.ipa,
    definition = word.definition,
    translation = word.translation,
    note = word.note,
    example = word.example,
    foundSentence = word.foundSentence,
    source = word.source,
    createdAt = word.createdAt,
    updatedAt = word.updatedAt,
    favorite = word.favorite,
    categories = categories.map { it.name },
    collections = collections.mapNotNull { collectionUid[it.id] },
)

private fun BackupWord.toEntity(id: Long, uid: String, languageId: Long?, createdAt: Long) = WordEntity(
    id = id,
    uid = uid,
    text = text,
    languageId = languageId,
    originalScript = TextNormalizer.orNull(originalScript),
    transliteration = TextNormalizer.orNull(transliteration),
    ipa = TextNormalizer.orNull(ipa),
    definition = TextNormalizer.orNull(definition),
    translation = TextNormalizer.orNull(translation),
    note = TextNormalizer.orNull(note),
    example = TextNormalizer.orNull(example),
    foundSentence = TextNormalizer.orNull(foundSentence),
    source = TextNormalizer.orNull(source),
    createdAt = createdAt,
    updatedAt = maxOf(updatedAt, createdAt),
    favorite = favorite,
)

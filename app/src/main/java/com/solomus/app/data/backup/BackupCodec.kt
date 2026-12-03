package com.solomus.app.data.backup

import com.solomus.app.data.images.ImageStore
import com.solomus.app.domain.RelationType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

const val BACKUP_FORMAT = "solomus-backup"

/**
 * Compatibilidade do formato:
 * - [BACKUP_VERSION] é a versão mínima de leitor exigida pelo arquivo. Só muda quando um campo
 *   existente muda de significado; leitores antigos recusam arquivos com versão maior.
 * - [BACKUP_REVISION] cresce a cada acréscimo compatível (campos novos e opcionais). Leitores antigos
 *   ignoram campos desconhecidos, então um arquivo de revisão maior continua legível por eles.
 */
const val BACKUP_VERSION = 2
const val BACKUP_REVISION = 3

@Serializable
data class BackupFile(
    val format: String = BACKUP_FORMAT,
    val version: Int = BACKUP_VERSION,
    /** Ausente em arquivos antigos (= 0). Exportações novas gravam [BACKUP_REVISION]. */
    val revision: Int = 0,
    val exportedAt: Long = 0,
    val appVersion: String? = null,
    val languages: List<BackupLanguage> = emptyList(),
    val collections: List<BackupCollection> = emptyList(),
    val words: List<BackupWord> = emptyList(),
    val relations: List<BackupRelation> = emptyList(),
    @SerialName("dailyHistory") val dailyHistory: List<BackupDaily> = emptyList(),
    /** Revisão 3: categorias com cor, símbolo e ordem (inclui as que não têm palavras). */
    val categories: List<BackupCategory> = emptyList(),
    /** Revisão 3: tipos de relação (os embutidos, renomeados ou não, e os criados pela pessoa). */
    val relationTypes: List<BackupRelationType> = emptyList(),
    /** Revisão 3: preferências portáveis do app (tema, leitura, livro...). Chave → valor em texto. */
    val settings: Map<String, String> = emptyMap(),
)

/** Ponte com as preferências do app, para o backup não depender de Android/DataStore. */
interface SettingsPort {
    suspend fun exportPortable(): Map<String, String>
    suspend fun importPortable(values: Map<String, String>): Int
}

@Serializable
data class BackupLanguage(val name: String, val code: String? = null, val order: Int? = null)

@Serializable
data class BackupCategory(val name: String, val color: String? = null, val symbol: String? = null, val order: Int = 0)

@Serializable
data class BackupRelationType(val key: String, val label: String, val order: Int = 0, val builtin: Boolean = false)

@Serializable
data class BackupCollection(
    val uid: String = "",
    val name: String,
    val description: String? = null,
    val color: String = "moss",
    val symbol: String? = null,
    val createdAt: Long = 0,
    val order: Int? = null,
)

@Serializable
data class BackupWord(
    val uid: String = "",
    val text: String,
    val language: String? = null,
    val originalScript: String? = null,
    val transliteration: String? = null,
    val ipa: String? = null,
    val definition: String? = null,
    val translation: String? = null,
    val note: String? = null,
    val example: String? = null,
    val foundSentence: String? = null,
    val source: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val favorite: Boolean = false,
    val categories: List<String> = emptyList(),
    val collections: List<String> = emptyList(),
    /** Presente apenas no backup completo (.zip); o arquivo fica em images/<file>. */
    val image: BackupImage? = null,
)

@Serializable
data class BackupImage(
    val file: String,
    val width: Int = 0,
    val height: Int = 0,
    val caption: String? = null,
    val frame: String? = null,
    val sha256: String? = null,
)

@Serializable
data class BackupRelation(val a: String, val b: String, val type: String, val note: String? = null)

@Serializable
data class BackupDaily(val day: String, val word: String)

sealed interface DecodeResult {
    data class Success(val backup: BackupFile, val warnings: List<String>) : DecodeResult
    data class Failure(val message: String) : DecodeResult
}

/**
 * Serialização e validação de backups. A decodificação nunca toca o banco: um arquivo
 * inválido é rejeitado aqui, antes de qualquer escrita.
 */
object BackupCodec {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(backup: BackupFile): String = json.encodeToString(BackupFile.serializer(), backup)

    fun decode(text: String, now: Long = System.currentTimeMillis()): DecodeResult {
        if (text.isBlank()) return DecodeResult.Failure("O arquivo está vazio.")
        val raw = try {
            json.decodeFromString(BackupFile.serializer(), text.trimStart('\uFEFF'))
        } catch (e: SerializationException) {
            return DecodeResult.Failure("O arquivo não é um backup válido do Solomus (JSON ilegível ou campos ausentes).")
        } catch (e: IllegalArgumentException) {
            return DecodeResult.Failure("O arquivo não é um backup válido do Solomus.")
        }
        if (raw.format != BACKUP_FORMAT) {
            return DecodeResult.Failure("Este arquivo não parece ser um backup do Solomus.")
        }
        if (raw.version > BACKUP_VERSION || raw.version < 1) {
            return DecodeResult.Failure("Backup criado por uma versão mais nova do Solomus (formato ${raw.version}).")
        }
        val (clean, warnings) = sanitize(raw, now)
        return DecodeResult.Success(clean, warnings)
    }

    /** Corrige ou descarta entradas problemáticas, registrando avisos legíveis. */
    private fun sanitize(raw: BackupFile, now: Long): Pair<BackupFile, List<String>> {
        val warnings = mutableListOf<String>()

        val languages = raw.languages
            .map { it.copy(name = it.name.trim(), code = it.code?.trim()?.ifEmpty { null }) }
            .filter { it.name.isNotEmpty() }
            .distinctBy { it.name.lowercase() }

        val collectionUids = mutableSetOf<String>()
        val collections = raw.collections.mapNotNull { c ->
            val name = c.name.trim()
            if (name.isEmpty()) {
                warnings += "Uma coleção sem nome foi ignorada."; return@mapNotNull null
            }
            val uid = c.uid.trim().ifEmpty { UUID.randomUUID().toString() }
            if (!collectionUids.add(uid)) {
                warnings += "Coleção duplicada \"$name\" ignorada."; return@mapNotNull null
            }
            c.copy(uid = uid, name = name, createdAt = c.createdAt.takeIf { it > 0 } ?: now)
        }

        val wordUids = mutableSetOf<String>()
        var emptyWords = 0
        val words = raw.words.mapNotNull { w ->
            val text = w.text.trim()
            if (text.isEmpty()) {
                emptyWords++; return@mapNotNull null
            }
            var uid = w.uid.trim().ifEmpty { UUID.randomUUID().toString() }
            if (!wordUids.add(uid)) {
                uid = UUID.randomUUID().toString(); wordUids.add(uid)
            }
            val created = w.createdAt.takeIf { it > 0 } ?: now
            w.copy(
                uid = uid,
                text = text,
                language = w.language?.trim()?.ifEmpty { null },
                createdAt = created,
                updatedAt = w.updatedAt.takeIf { it >= created } ?: created,
                collections = w.collections.filter { it in collectionUids }.distinct(),
                image = w.image?.takeIf { ImageStore.isSafeName(it.file) },
                categories = w.categories.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() },
            )
        }
        if (emptyWords > 0) warnings += "$emptyWords registro(s) sem palavra foram ignorados."

        // Tipos de relação: os definidos no arquivo, mais os embutidos. Um tipo desconhecido
        // (arquivo antigo ou editado à mão) vira "Associação pessoal".
        val builtinKeys = RelationType.entries.map { it.key }.toSet()
        val relationTypes = raw.relationTypes
            .map { it.copy(key = it.key.trim(), label = it.label.trim().take(60), builtin = it.key.trim() in builtinKeys) }
            .filter { it.key.isNotEmpty() && it.key.length <= 80 && it.label.isNotEmpty() }
            .distinctBy { it.key }
        val knownTypes = builtinKeys + relationTypes.map { it.key }

        val categories = raw.categories
            .map { it.copy(name = it.name.trim().take(80)) }
            .filter { it.name.isNotEmpty() }
            .distinctBy { it.name.lowercase() }

        var badRelations = 0
        val relations = raw.relations.filter { r ->
            val ok = r.a in wordUids && r.b in wordUids && r.a != r.b
            if (!ok) badRelations++
            ok
        }.map { if (it.type in knownTypes) it else it.copy(type = RelationType.PERSONAL.key) }
            .distinctBy { Triple(minOf(it.a, it.b), maxOf(it.a, it.b), it.type) }
        if (badRelations > 0) warnings += "$badRelations relação(ões) com palavras inexistentes foram ignoradas."

        val daily = raw.dailyHistory.filter { d ->
            d.word in wordUids && try {
                LocalDate.parse(d.day); true
            } catch (e: DateTimeParseException) {
                false
            }
        }.distinctBy { it.day }

        return BackupFile(
            format = raw.format,
            version = raw.version,
            revision = raw.revision,
            exportedAt = raw.exportedAt,
            appVersion = raw.appVersion,
            languages = languages,
            collections = collections,
            words = words,
            relations = relations,
            dailyHistory = daily,
            categories = categories,
            relationTypes = relationTypes,
            settings = raw.settings.filterKeys { it.length <= 64 }.filterValues { it.length <= 2000 },
        ) to warnings
    }
}

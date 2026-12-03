package com.solomus.app.data.backup

import androidx.room.withTransaction
import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.DailyWordEntity
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.RelationTypeEntity
import com.solomus.app.domain.RelationType
import com.solomus.app.data.db.SolomusDatabase
import com.solomus.app.data.db.WordCategoryCrossRef
import com.solomus.app.data.db.WordCollectionCrossRef
import com.solomus.app.data.db.WordEntity
import com.solomus.app.data.db.WordFull
import com.solomus.app.data.db.WordRelationEntity
import com.solomus.app.domain.TextNormalizer
import com.solomus.app.data.images.ImageStore
import com.solomus.app.data.images.StoredImage
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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
    /** Imagens citadas no arquivo e quantas passaram na verificação (existem, hash confere, decodificam). */
    val imagesInFile: Int = 0,
    val imagesValid: Int = 0,
    val isFullBackup: Boolean = false,
    /** Quantas preferências do app o arquivo traz (0 em backups antigos). */
    val settingsCount: Int = 0,
    val categories: Int = 0,
    internal val staged: Map<String, File> = emptyMap(),
    internal val stagingDir: File? = null,
)

data class ImportReport(val added: Int, val updated: Int, val skipped: Int, val images: Int = 0, val settings: Int = 0)

data class ExportReport(val words: Int, val images: Int, val missingImages: Int, val bytes: Long)

class BackupManager(
    private val db: SolomusDatabase,
    private val backupDir: File,
    private val appVersion: String,
    private val images: ImageStore? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val settings: SettingsPort? = null,
) {
    /** Só para testes: chamado a cada palavra gravada, permite simular uma falha no meio da restauração. */
    internal var onWordApplied: ((Int) -> Unit)? = null

    private val stagingRoot = File(backupDir.parentFile ?: backupDir, "import-staging")

    // ---------- Exportação ----------

    /**
     * Retrato completo da biblioteca. Com [withImages], cada palavra com imagem leva os metadados
     * e o SHA-256 do arquivo, que vai junto no .zip (ver [exportZip]).
     */
    suspend fun snapshot(withImages: Boolean = false): BackupFile {
        val base = textSnapshot()
        if (!withImages || images == null) return base.copy(words = base.words.map { it.copy(image = null) })
        return base.copy(
            words = base.words.map { w ->
                val img = w.image ?: return@map w
                val file = images.file(img.file)
                if (images.exists(img.file)) w.copy(image = img.copy(sha256 = ImageStore.sha256(file))) else w.copy(image = null)
            },
        )
    }

    private suspend fun textSnapshot(): BackupFile = db.withTransaction {
        val words = db.wordDao().getAllFull()
        val collections = db.collectionDao().getAll()
        val collectionUid = collections.associate { it.id to it.uid }
        val wordUid = words.associate { it.word.id to it.word.uid }
        val languages = db.languageDao().getAll()
        BackupFile(
            revision = BACKUP_REVISION,
            exportedAt = clock(),
            appVersion = appVersion,
            languages = languages.map { BackupLanguage(it.name, it.code, it.sortOrder) },
            collections = collections.map {
                BackupCollection(it.uid, it.name, it.description, it.colorKey, it.symbolKey, it.createdAt, it.sortOrder)
            },
            categories = db.categoryDao().getAll().map { BackupCategory(it.name, it.colorKey, it.symbolKey, it.sortOrder) },
            relationTypes = db.relationTypeDao().getAll().map { BackupRelationType(it.key, it.label, it.sortOrder, it.builtin) },
            settings = settings?.let { runCatching { it.exportPortable() }.getOrNull() }.orEmpty(),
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

    /** Somente texto: todos os dados, sem os arquivos de imagem. */
    suspend fun exportJson(): String = BackupCodec.encode(snapshot(withImages = false))

    /**
     * Backup completo: um .zip com backup.json e a pasta images/ (as imagens como estão guardadas
     * no app, já reduzidas a no máximo 2048 px — sem recompressão adicional).
     */
    suspend fun exportZip(out: OutputStream): ExportReport {
        val snap = snapshot(withImages = true)
        val referenced = db.wordDao().imageFiles().size
        val counting = CountingStream(out)
        var written = 0
        ZipOutputStream(counting).use { zip ->
            zip.putNextEntry(ZipEntry(JSON_ENTRY))
            zip.write(BackupCodec.encode(snap).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            snap.words.mapNotNull { it.image }.distinctBy { it.file }.forEach { img ->
                val f = images?.file(img.file) ?: return@forEach
                zip.putNextEntry(ZipEntry(IMAGES_PREFIX + img.file).apply { method = ZipEntry.STORED; size = f.length(); compressedSize = f.length(); crc = crc32(f) })
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                written++
            }
        }
        return ExportReport(snap.words.size, written, (referenced - written).coerceAtLeast(0), counting.count)
    }

    suspend fun exportCsv(): String = CsvExporter.export(db.wordDao().getAllFull())

    // ---------- Importação ----------

    /** Lê um backup (.zip completo ou .json) de um fluxo, validando tudo antes de qualquer escrita. */
    suspend fun previewStream(input: InputStream): Result<ImportPreview> = runCatching {
        val buffered = BufferedInputStream(input)
        buffered.mark(4)
        val magic = ByteArray(2).also { buffered.read(it) }
        buffered.reset()
        if (magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()) {
            stageZip(buffered)
        } else {
            val bytes = readBounded(buffered, MAX_JSON_BYTES) ?: throw ImportException("Arquivo grande demais para um backup do Solomus.")
            preview(bytes.toString(Charsets.UTF_8)).getOrThrow()
        }
    }

    private suspend fun stageZip(input: InputStream): ImportPreview {
        val dir = File(stagingRoot, UUID.randomUUID().toString()).apply { mkdirs() }
        try {
            var json: String? = null
            var entries = 0
            ZipInputStream(input).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (++entries > MAX_ENTRIES) throw ImportException("O arquivo tem itens demais para um backup do Solomus.")
                    val name = e.name.replace('\\', '/')
                    when {
                        e.isDirectory -> Unit
                        name == JSON_ENTRY -> json = readBounded(zip, MAX_JSON_BYTES)?.toString(Charsets.UTF_8)
                            ?: throw ImportException("backup.json grande demais.")
                        name.startsWith(IMAGES_PREFIX) -> {
                            // Só nomes simples e seguros (sem “../”): protege contra arquivos maliciosos.
                            val file = name.removePrefix(IMAGES_PREFIX)
                            if (ImageStore.isSafeName(file)) {
                                // Copiado direto para o disco, sem carregar a imagem inteira na memória.
                                val target = File(dir, file)
                                if (!copyBounded(zip, target, MAX_IMAGE_BYTES)) target.delete()
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            val text = json ?: throw ImportException("Este .zip não contém um backup do Solomus (backup.json ausente).")
            val base = preview(text).getOrThrow()
            val warnings = base.warnings.toMutableList()
            val staged = mutableMapOf<String, File>()
            var cited = 0
            for (w in base.backup.words) {
                val img = w.image ?: continue
                cited++
                val f = File(dir, img.file)
                val ok = f.isFile && ImageStore.probe(f) != null && (img.sha256 == null || ImageStore.sha256(f) == img.sha256)
                if (ok) staged[w.uid] = f else warnings += "A imagem de “${w.text}” está ausente ou corrompida; a palavra será restaurada sem ela."
            }
            return base.copy(
                warnings = warnings, imagesInFile = cited, imagesValid = staged.size,
                isFullBackup = true, staged = staged, stagingDir = dir,
            )
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw if (t is ImportException) t else ImportException("Não foi possível ler este arquivo .zip.")
        }
    }

    /**
     * Remove restos de importações interrompidas (o app fechado com uma pré-visualização aberta).
     * Chamado na abertura do app, quando nenhuma importação pode estar em andamento.
     */
    fun cleanStaging() {
        stagingRoot.listFiles()?.forEach { it.deleteRecursively() }
    }

    /** Descarta uma pré-visualização sem aplicá-la (apaga os arquivos temporários). */
    fun discard(preview: ImportPreview) {
        preview.stagingDir?.deleteRecursively()
    }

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
                        settingsCount = backup.settings.size,
                        categories = (backup.categories.map { it.name.lowercase() } +
                            backup.words.flatMap { w -> w.categories.map { it.lowercase() } }).distinct().size,
                    ),
                )
            }
        }
    }

    suspend fun apply(backup: BackupFile, mode: ImportMode, restoreSettings: Boolean = false): ImportReport =
        apply(ImportPreview(backup, emptyList(), backup.words.size, 0, emptyList(), 0, 0, 0, 0), mode, restoreSettings)

    /**
     * Aplica um backup já validado. As imagens válidas são copiadas para o app antes;
     * em seguida, todos os dados são gravados em uma única transação. Se algo falhar,
     * nada muda na biblioteca e as cópias novas são descartadas. Arquivos antigos só são
     * apagados depois do sucesso.
     */
    suspend fun apply(preview: ImportPreview, mode: ImportMode, restoreSettings: Boolean = false): ImportReport {
        val backup = preview.backup
        try {
            if (mode == ImportMode.REPLACE) writeSafetyCopy()
            val oldImages = if (mode == ImportMode.REPLACE) db.wordDao().imageFiles() else emptyList()
            val adopted = mutableMapOf<String, StoredImage>()
            if (images != null) {
                preview.staged.forEach { (uid, f) -> runCatching { images!!.adopt(f) }.onSuccess { adopted[uid] = it } }
            }
            val used = mutableSetOf<String>()
            val replaced = mutableListOf<String>()
            val report = try {
                db.withTransaction { applyInTransaction(backup, mode, adopted, used, replaced) }
            } catch (t: Throwable) {
                adopted.values.forEach { images?.delete(it.file) }
                throw t
            }
            adopted.values.filter { it.file !in used }.forEach { images?.delete(it.file) }
            (oldImages + replaced).forEach { images?.delete(it) }
            // Preferências só depois que os dados entraram; uma falha aqui não desfaz a restauração.
            val port = settings
            val restored = if (restoreSettings && backup.settings.isNotEmpty() && port != null) {
                runCatching { port.importPortable(backup.settings) }.getOrDefault(0)
            } else 0
            return report.copy(settings = restored)
        } finally {
            preview.stagingDir?.deleteRecursively()
        }
    }

    private suspend fun applyInTransaction(
        backup: BackupFile,
        mode: ImportMode,
        adopted: Map<String, StoredImage>,
        used: MutableSet<String>,
        replaced: MutableList<String>,
    ): ImportReport {
        if (mode == ImportMode.REPLACE) {
            db.dailyWordDao().deleteAll()
            db.wordDao().deleteAll()
            db.collectionDao().deleteAll()
            db.categoryDao().deleteAll()
            db.languageDao().deleteAllCustom()
        }
        val languageIds = resolveLanguages(backup, mode)
        val collectionIds = resolveCollections(backup.collections, mode)
        resolveCategories(backup.categories, mode)
        resolveRelationTypes(backup, mode)
        val index = DuplicateIndex(db.wordDao().getAllFull())
        val uidToId = mutableMapOf<String, Long>()
        var added = 0
        var updated = 0
        var skipped = 0
        var restoredImages = 0
        for (bw in backup.words) {
            val match = if (mode == ImportMode.REPLACE) null else index.match(bw)
            val languageId = bw.language?.let { languageIds[it.lowercase()] }
            val image = adopted[bw.uid]
            if (match != null) {
                uidToId[bw.uid] = match.id
                if (mode == ImportMode.MERGE_UPDATE) {
                    var entity = bw.toEntity(match.id, match.uid, languageId, match.createdAt)
                    entity = if (image != null) {
                        match.imageFile?.let { replaced += it }
                        used += image.file; restoredImages++
                        entity.withImage(image, bw.image)
                    } else {
                        // Backup sem imagem (ex.: só texto) não apaga a imagem que já existe.
                        entity.copy(
                            imageFile = match.imageFile, imageCaption = match.imageCaption, imageStyle = match.imageStyle,
                            imageWidth = match.imageWidth, imageHeight = match.imageHeight,
                        )
                    }
                    db.wordDao().update(entity)
                    linkCategories(match.id, bw.categories, replace = true)
                    linkCollections(match.id, bw.collections.mapNotNull { collectionIds[it] })
                    updated++
                } else {
                    // Mantém a palavra existente; acrescenta coleções e a imagem, se ela não tiver uma.
                    if (image != null && match.imageFile == null) {
                        db.wordDao().update(match.withImage(image, bw.image))
                        used += image.file; restoredImages++
                    }
                    linkCollections(match.id, bw.collections.mapNotNull { collectionIds[it] })
                    skipped++
                }
            } else {
                val uid = if (db.wordDao().findByUid(bw.uid) == null) bw.uid else UUID.randomUUID().toString()
                var entity = bw.toEntity(0, uid, languageId, bw.createdAt)
                if (image != null) {
                    entity = entity.withImage(image, bw.image); used += image.file; restoredImages++
                }
                val id = db.wordDao().insert(entity)
                uidToId[bw.uid] = id
                linkCategories(id, bw.categories, replace = false)
                linkCollections(id, bw.collections.mapNotNull { collectionIds[it] })
                added++
            }
            onWordApplied?.invoke(added + updated + skipped)
        }
        val validTypes = db.relationTypeDao().getAll().map { it.key }.toSet()
        for (r in backup.relations) {
            val a = uidToId[r.a] ?: continue
            val b = uidToId[r.b] ?: continue
            if (a == b) continue
            val type = if (r.type in validTypes) r.type else ensureType(RelationType.PERSONAL)
            db.relationDao().insert(
                WordRelationEntity(wordAId = minOf(a, b), wordBId = maxOf(a, b), type = type, note = r.note, createdAt = clock()),
            )
        }
        for (d in backup.dailyHistory) {
            val id = uidToId[d.word] ?: continue
            if (mode == ImportMode.REPLACE || db.dailyWordDao().get(d.day) == null) {
                db.dailyWordDao().upsert(DailyWordEntity(d.day, id, clock()))
            }
        }
        return ImportReport(added, updated, skipped, restoredImages)
    }

    private suspend fun resolveLanguages(backup: BackupFile, mode: ImportMode): Map<String, Long> {
        val dao = db.languageDao()
        val names = (backup.languages.map { Triple(it.name, it.code, it.order) } +
            backup.words.mapNotNull { w -> w.language?.let { Triple(it, null, null) } })
            .distinctBy { it.first.lowercase() }
        val result = mutableMapOf<String, Long>()
        for ((name, code, order) in names) {
            val existing = dao.findByName(name)
            val id = when {
                existing == null -> dao.insert(LanguageEntity(name = name, code = code, sortOrder = order ?: 100))
                else -> {
                    // Na substituição, a ordem do arquivo vale também para os idiomas embutidos.
                    if (mode == ImportMode.REPLACE && order != null) dao.setOrder(existing.id, order)
                    existing.id
                }
            }
            if (id > 0) result[name.lowercase()] = id
        }
        return result
    }

    private suspend fun resolveCollections(list: List<BackupCollection>, mode: ImportMode): Map<String, Long> {
        val dao = db.collectionDao()
        val result = mutableMapOf<String, Long>()
        for (c in list) {
            val existing = dao.findByUid(c.uid) ?: dao.findByName(c.name)
            result[c.uid] = when {
                existing == null -> dao.insert(
                    CollectionEntity(
                        uid = c.uid, name = c.name, description = c.description,
                        colorKey = c.color, symbolKey = c.symbol, createdAt = c.createdAt,
                        sortOrder = c.order ?: dao.nextOrder(),
                    ),
                )
                mode == ImportMode.MERGE_UPDATE -> {
                    dao.update(existing.copy(name = c.name, description = c.description, colorKey = c.color, symbolKey = c.symbol))
                    existing.id
                }
                else -> existing.id
            }
        }
        return result
    }

    /** Categorias com cor, símbolo e ordem; as que não existem são criadas, mesmo sem palavras. */
    private suspend fun resolveCategories(list: List<BackupCategory>, mode: ImportMode) {
        val dao = db.categoryDao()
        for (c in list) {
            val existing = dao.findByName(c.name)
            when {
                existing == null -> dao.insert(
                    CategoryEntity(name = c.name, colorKey = c.color, symbolKey = c.symbol,
                        sortOrder = if (mode == ImportMode.REPLACE) c.order else dao.nextOrder()),
                )
                mode == ImportMode.MERGE_UPDATE -> dao.update(existing.copy(colorKey = c.color, symbolKey = c.symbol))
                // Mesclar mantendo: só completa o que a categoria local ainda não tem.
                else -> if (existing.colorKey == null && existing.symbolKey == null && (c.color != null || c.symbol != null)) {
                    dao.update(existing.copy(colorKey = c.color, symbolKey = c.symbol))
                }
            }
        }
    }

    private suspend fun resolveRelationTypes(backup: BackupFile, mode: ImportMode) {
        val dao = db.relationTypeDao()
        if (mode == ImportMode.REPLACE && backup.relationTypes.isNotEmpty()) {
            dao.deleteAll()
            backup.relationTypes.forEach { dao.insert(RelationTypeEntity(it.key, it.label, it.order, it.builtin)) }
            return
        }
        for (t in backup.relationTypes) {
            val inserted = dao.insert(RelationTypeEntity(t.key, t.label, dao.nextOrder(), t.builtin))
            if (inserted == -1L && mode == ImportMode.MERGE_UPDATE) {
                dao.getAll().firstOrNull { it.key == t.key }?.let { dao.update(it.copy(label = t.label)) }
            }
        }
    }

    /** Garante que um tipo embutido exista (pode ter sido apagado pela pessoa) e devolve sua chave. */
    private suspend fun ensureType(t: RelationType): String {
        db.relationTypeDao().insert(RelationTypeEntity(t.key, t.label, db.relationTypeDao().nextOrder(), true))
        return t.key
    }

    private suspend fun linkCategories(wordId: Long, names: List<String>, replace: Boolean) {
        val dao = db.categoryDao()
        if (replace) dao.clearForWord(wordId)
        val ids = names.map { n -> dao.findByName(n)?.id ?: dao.insert(CategoryEntity(name = n, sortOrder = dao.nextOrder())) }.filter { it > 0 }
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
        val file = if (images != null) {
            File(backupDir, "solomus-auto-$stamp.zip").also { f -> f.outputStream().use { exportZip(it) } }
        } else {
            File(backupDir, "solomus-auto-$stamp.json").also { it.writeText(exportJson()) }
        }
        backupDir.listFiles { f -> f.name.startsWith("solomus-auto-") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_SAFETY_COPIES)
            ?.forEach { it.delete() }
        return file
    }

    fun listSafetyCopies(): List<SafetyCopy> =
        backupDir.listFiles { f -> f.name.startsWith("solomus-auto-") && (f.name.endsWith(".json") || f.name.endsWith(".zip")) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { SafetyCopy(it, it.lastModified(), it.length()) }
            .orEmpty()

    companion object {
        const val MAX_SAFETY_COPIES = 5
        const val JSON_ENTRY = "backup.json"
        const val IMAGES_PREFIX = "images/"
        private const val MAX_JSON_BYTES = 30L * 1024 * 1024
        private const val MAX_IMAGE_BYTES = 40L * 1024 * 1024
        private const val MAX_ENTRIES = 50_000

        /** Copia no máximo [max] bytes para [target]; devolve false se o limite for excedido. */
        private fun copyBounded(input: InputStream, target: File, max: Long): Boolean {
            val buf = ByteArray(64 * 1024)
            var total = 0L
            target.outputStream().use { out ->
                while (true) {
                    val n = input.read(buf); if (n <= 0) break
                    total += n
                    if (total > max) return false
                    out.write(buf, 0, n)
                }
            }
            return true
        }

        private fun readBounded(input: InputStream, max: Long): ByteArray? {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf); if (n <= 0) break
                total += n
                if (total > max) return null
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }

        private fun crc32(f: File): Long {
            val crc = CRC32()
            f.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) { val n = input.read(buf); if (n <= 0) break; crc.update(buf, 0, n) }
            }
            return crc.value
        }
    }

    private class CountingStream(private val out: OutputStream) : OutputStream() {
        var count = 0L
        override fun write(b: Int) { out.write(b); count++ }
        override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); count += len }
        override fun flush() = out.flush()
        override fun close() = out.close()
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
    image = word.imageFile?.let { BackupImage(it, word.imageWidth ?: 0, word.imageHeight ?: 0, word.imageCaption, word.imageStyle) },
)

private fun WordEntity.withImage(img: StoredImage, meta: BackupImage?) = copy(
    imageFile = img.file, imageWidth = img.width, imageHeight = img.height,
    imageCaption = TextNormalizer.orNull(meta?.caption), imageStyle = meta?.frame,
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

package com.solomus.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Colunas da palavra com prefixo "w_", usadas nas projeções com @Embedded(prefix = "w_"). */
private const val W_COLUMNS = """
    w.id AS w_id, w.uid AS w_uid, w.text AS w_text, w.languageId AS w_languageId,
    w.originalScript AS w_originalScript, w.transliteration AS w_transliteration, w.ipa AS w_ipa,
    w.definition AS w_definition, w.translation AS w_translation, w.note AS w_note,
    w.example AS w_example, w.foundSentence AS w_foundSentence, w.source AS w_source,
    w.createdAt AS w_createdAt, w.updatedAt AS w_updatedAt, w.favorite AS w_favorite,
    w.imageFile AS w_imageFile, w.imageCaption AS w_imageCaption, w.imageStyle AS w_imageStyle,
    w.imageWidth AS w_imageWidth, w.imageHeight AS w_imageHeight
"""

@Dao
interface WordDao {
    @Transaction
    @Query("SELECT * FROM words ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WordFull>>

    @Transaction
    @Query("SELECT * FROM words WHERE id = :id")
    fun observeById(id: Long): Flow<WordFull?>

    @Transaction
    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun getFull(id: Long): WordFull?

    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun getById(id: Long): WordEntity?

    @Query("SELECT * FROM words ORDER BY createdAt ASC")
    suspend fun getAll(): List<WordEntity>

    @Transaction
    @Query("SELECT * FROM words ORDER BY createdAt ASC")
    suspend fun getAllFull(): List<WordFull>

    @Query("SELECT COUNT(*) FROM words")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM words")
    suspend fun count(): Int

    /**
     * Carimbo barato que muda sempre que palavras, coleções ou vínculos mudam
     * (usado para redesenhar widgets sem carregar a biblioteca inteira).
     */
    @Query(
        """SELECT (SELECT COUNT(*) FROM words) || ':' || (SELECT IFNULL(SUM(updatedAt % 1000003), 0) FROM words) || ':' ||
           (SELECT COUNT(*) FROM word_collections) || ':' || (SELECT COUNT(*) FROM collections)""",
    )
    fun observeChangeStamp(): Flow<String>

    /** Número de catálogo (posição na ordem de recolha) de uma palavra. */
    @Query("SELECT COUNT(*) FROM words WHERE createdAt < :createdAt OR (createdAt = :createdAt AND id <= :id)")
    suspend fun catalogNumber(id: Long, createdAt: Long): Int

    @Query("SELECT id FROM words ORDER BY createdAt ASC, id ASC")
    fun observeIdsInCatalogOrder(): Flow<List<Long>>

    @Insert
    suspend fun insert(word: WordEntity): Long

    @Update
    suspend fun update(word: WordEntity)

    @Query("DELETE FROM words WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE words SET favorite = :favorite, updatedAt = :now WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, now: Long)

    @Query("DELETE FROM words")
    suspend fun deleteAll()

    /**
     * Candidatas para o widget, já filtradas. Ordem sequencial = ordem de catalogação.
     */
    @Query(
        """
        SELECT w.* FROM words w
        WHERE (:favoritesOnly = 0 OR w.favorite = 1)
          AND (:languageId IS NULL OR w.languageId = :languageId)
          AND (:collectionId IS NULL OR EXISTS (
                SELECT 1 FROM word_collections wc WHERE wc.wordId = w.id AND wc.collectionId = :collectionId))
        ORDER BY w.createdAt ASC, w.id ASC
        """,
    )
    suspend fun widgetCandidates(favoritesOnly: Boolean, languageId: Long?, collectionId: Long?): List<WordEntity>

    @Query("SELECT * FROM words WHERE lower(text) = lower(:text)")
    suspend fun findByText(text: String): List<WordEntity>

    @Query("SELECT imageFile FROM words WHERE imageFile IS NOT NULL")
    suspend fun imageFiles(): List<String>

    @Query("SELECT * FROM words WHERE uid = :uid")
    suspend fun findByUid(uid: String): WordEntity?
}

@Dao
interface LanguageDao {
    @Query("SELECT * FROM languages ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<LanguageEntity>>

    @Query("SELECT * FROM languages ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<LanguageEntity>

    @Query("SELECT * FROM languages WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): LanguageEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(language: LanguageEntity): Long

    @Update
    suspend fun update(language: LanguageEntity)

    @Query("DELETE FROM languages WHERE id = :id AND builtin = 0")
    suspend fun deleteCustom(id: Long)

    @Query("DELETE FROM languages WHERE builtin = 0")
    suspend fun deleteAllCustom()

    @Query("SELECT * FROM languages WHERE id = :id")
    suspend fun getById(id: Long): LanguageEntity?

    /** Quantas palavras usam cada idioma (id → total). */
    @Query("SELECT languageId AS id, COUNT(*) AS uses FROM words WHERE languageId IS NOT NULL GROUP BY languageId")
    fun observeUsage(): Flow<List<IdUsage>>

    @Query("SELECT COUNT(*) FROM words WHERE languageId = :id")
    suspend fun countWords(id: Long): Int

    @Query("UPDATE words SET languageId = :to WHERE languageId = :from")
    suspend fun reassignWords(from: Long, to: Long?)

    @Query("DELETE FROM languages WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE languages SET sortOrder = :order WHERE id = :id")
    suspend fun setOrder(id: Long, order: Int)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    /** Move as palavras de uma categoria para outra (sem duplicar vínculos). */
    @Query("INSERT OR IGNORE INTO word_categories (wordId, categoryId) SELECT wordId, :to FROM word_categories WHERE categoryId = :from")
    suspend fun copyLinks(from: Long, to: Long)

    @Query("SELECT categoryId AS id, COUNT(*) AS uses FROM word_categories GROUP BY categoryId")
    fun observeLinkCounts(): Flow<List<IdUsage>>

    @Query("SELECT IFNULL(MAX(sortOrder), -1) + 1 FROM categories")
    suspend fun nextOrder(): Int

    @Query("UPDATE categories SET sortOrder = :order WHERE id = :id")
    suspend fun setOrder(id: Long, order: Int)

    @Query("SELECT * FROM word_categories")
    suspend fun getAllLinks(): List<WordCategoryCrossRef>

    @Query("SELECT * FROM categories WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("DELETE FROM word_categories WHERE wordId = :wordId")
    suspend fun clearForWord(wordId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(refs: List<WordCategoryCrossRef>)

    /** Remove categorias que deixaram de ser usadas, evitando registros soltos. */
    @Query("DELETE FROM categories WHERE id NOT IN (SELECT DISTINCT categoryId FROM word_categories)")
    suspend fun pruneUnused()

    @Query(
        """
        SELECT c.name AS name, COUNT(wc.wordId) AS uses FROM categories c
        JOIN word_categories wc ON wc.categoryId = c.id
        GROUP BY c.id ORDER BY uses DESC, c.name ASC
        """,
    )
    fun observeUsage(): Flow<List<CategoryUsage>>

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface CollectionDao {
    @Query(
        """
        SELECT c.*, (SELECT COUNT(*) FROM word_collections wc WHERE wc.collectionId = c.id) AS wordCount
        FROM collections c ORDER BY c.sortOrder ASC, c.createdAt ASC
        """,
    )
    fun observeWithCounts(): Flow<List<CollectionWithCount>>

    @Query("SELECT * FROM collections ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAll(): List<CollectionEntity>

    @Query("SELECT IFNULL(MAX(sortOrder), -1) + 1 FROM collections")
    suspend fun nextOrder(): Int

    @Query("UPDATE collections SET sortOrder = :order WHERE id = :id")
    suspend fun setOrder(id: Long, order: Int)

    @Query("SELECT * FROM collections WHERE id = :id")
    fun observeById(id: Long): Flow<CollectionEntity?>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun getById(id: Long): CollectionEntity?

    @Query("SELECT * FROM collections WHERE uid = :uid")
    suspend fun findByUid(uid: String): CollectionEntity?

    @Query("SELECT * FROM collections WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): CollectionEntity?

    @Insert
    suspend fun insert(collection: CollectionEntity): Long

    @Update
    suspend fun update(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM collections")
    suspend fun deleteAll()

    @Transaction
    @Query(
        """
        SELECT w.* FROM words w JOIN word_collections wc ON wc.wordId = w.id
        WHERE wc.collectionId = :collectionId ORDER BY wc.addedAt DESC
        """,
    )
    fun observeWords(collectionId: Long): Flow<List<WordFull>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun link(refs: List<WordCollectionCrossRef>)

    @Query("DELETE FROM word_collections WHERE wordId = :wordId AND collectionId = :collectionId")
    suspend fun unlink(wordId: Long, collectionId: Long)

    @Query("DELETE FROM word_collections WHERE wordId = :wordId")
    suspend fun clearForWord(wordId: Long)

    @Query("SELECT * FROM word_collections")
    suspend fun getAllLinks(): List<WordCollectionCrossRef>
}

@Dao
interface RelationDao {
    @Query(
        """
        SELECT r.id AS relationId, r.type AS type, r.note AS note, $W_COLUMNS
        FROM word_relations r JOIN words w ON w.id = CASE WHEN r.wordAId = :wordId THEN r.wordBId ELSE r.wordAId END
        WHERE r.wordAId = :wordId OR r.wordBId = :wordId
        ORDER BY r.type ASC, w.text COLLATE NOCASE ASC
        """,
    )
    fun observeFor(wordId: Long): Flow<List<RelatedWordRow>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(relation: WordRelationEntity): Long

    @Query("DELETE FROM word_relations WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM word_relations")
    suspend fun getAll(): List<WordRelationEntity>

    @Query("SELECT COUNT(*) FROM word_relations")
    fun observeCount(): Flow<Int>

    /** Leva as relações de um tipo para outro; as que colidiriam com uma já existente são descartadas. */
    @Query("UPDATE OR IGNORE word_relations SET type = :to WHERE type = :from")
    suspend fun retype(from: String, to: String)

    @Query("DELETE FROM word_relations WHERE type = :type")
    suspend fun deleteByType(type: String)

    @Query("SELECT type AS `key`, COUNT(*) AS uses FROM word_relations GROUP BY type")
    fun observeTypeUsage(): Flow<List<KeyUsage>>
}

@Dao
interface RelationTypeDao {
    @Query("SELECT * FROM relation_types ORDER BY sortOrder ASC, label ASC")
    fun observeAll(): Flow<List<RelationTypeEntity>>

    @Query("SELECT * FROM relation_types ORDER BY sortOrder ASC, label ASC")
    suspend fun getAll(): List<RelationTypeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(type: RelationTypeEntity): Long

    @Update
    suspend fun update(type: RelationTypeEntity)

    @Query("DELETE FROM relation_types WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("SELECT IFNULL(MAX(sortOrder), -1) + 1 FROM relation_types")
    suspend fun nextOrder(): Int

    @Query("UPDATE relation_types SET sortOrder = :order WHERE `key` = :key")
    suspend fun setOrder(key: String, order: Int)

    @Query("DELETE FROM relation_types")
    suspend fun deleteAll()
}

@Dao
interface DailyWordDao {
    @Query("SELECT * FROM daily_words WHERE day = :day")
    suspend fun get(day: String): DailyWordEntity?

    @Upsert
    suspend fun upsert(entry: DailyWordEntity)

    @Query("SELECT * FROM daily_words ORDER BY day DESC")
    suspend fun getAll(): List<DailyWordEntity>

    @Query(
        """
        SELECT d.day AS day, $W_COLUMNS FROM daily_words d JOIN words w ON w.id = d.wordId
        ORDER BY d.day DESC
        """,
    )
    fun observeHistory(): Flow<List<DailyWordRow>>

    @Query("DELETE FROM daily_words")
    suspend fun deleteAll()
}

@Dao
interface WidgetConfigDao {
    @Query("SELECT * FROM widget_configs WHERE widgetId = :widgetId")
    suspend fun get(widgetId: Int): WidgetConfigEntity?

    @Query("SELECT * FROM widget_configs")
    suspend fun getAll(): List<WidgetConfigEntity>

    @Query("SELECT * FROM widget_configs")
    fun observeAll(): Flow<List<WidgetConfigEntity>>

    @Upsert
    suspend fun upsert(config: WidgetConfigEntity)

    /** Atualiza apenas o estado de rotação, sem tocar nas preferências do usuário. */
    @Query(
        """UPDATE widget_configs SET currentWordId = :currentWordId, position = :position,
           shuffleSeed = :shuffleSeed, lastAdvancedAt = :lastAdvancedAt WHERE widgetId = :widgetId""",
    )
    suspend fun updateRotation(widgetId: Int, currentWordId: Long?, position: Int, shuffleSeed: Long, lastAdvancedAt: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(config: WidgetConfigEntity): Long

    @Query("DELETE FROM widget_configs WHERE widgetId = :widgetId")
    suspend fun delete(widgetId: Int)

    @Delete
    suspend fun delete(config: WidgetConfigEntity)
}

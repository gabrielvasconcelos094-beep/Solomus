package com.solomus.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Idioma. Os idiomas iniciais são semeados na criação do banco (builtin = true);
 * o usuário pode cadastrar outros livremente.
 *
 * @param code etiqueta BCP-47 usada pela síntese de voz (pode ser nula para idiomas sem voz).
 */
@Entity(
    tableName = "languages",
    indices = [Index(value = ["name"], unique = true)],
)
data class LanguageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val code: String?,
    val builtin: Boolean = false,
    val sortOrder: Int = 100,
)

@Entity(
    tableName = "words",
    foreignKeys = [
        ForeignKey(
            entity = LanguageEntity::class,
            parentColumns = ["id"],
            childColumns = ["languageId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("languageId"),
        Index("createdAt"),
        Index(value = ["uid"], unique = true),
    ],
)
data class WordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Identificador estável usado em backups e importações. */
    val uid: String,
    val text: String,
    val languageId: Long? = null,
    val originalScript: String? = null,
    val transliteration: String? = null,
    val ipa: String? = null,
    val definition: String? = null,
    val translation: String? = null,
    val note: String? = null,
    val example: String? = null,
    val foundSentence: String? = null,
    val source: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val favorite: Boolean = false,
    /** Imagem opcional: nome do arquivo em files/images (ver ImageStore). */
    val imageFile: String? = null,
    val imageCaption: String? = null,
    /** Moldura de apresentação: "polaroid" ou "plate" (ver ImageFrame). */
    val imageStyle: String? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    /** Identidade visual opcional (mesmas chaves das coleções). */
    val colorKey: String? = null,
    val symbolKey: String? = null,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
)

@Entity(
    tableName = "word_categories",
    primaryKeys = ["wordId", "categoryId"],
    foreignKeys = [
        ForeignKey(WordEntity::class, ["id"], ["wordId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("categoryId")],
)
data class WordCategoryCrossRef(
    val wordId: Long,
    val categoryId: Long,
)

@Entity(
    tableName = "collections",
    indices = [Index(value = ["uid"], unique = true)],
)
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String,
    val name: String,
    val description: String? = null,
    /** Chave da cor na paleta de coleções (ver CollectionPalette). */
    val colorKey: String,
    /** Chave do símbolo botânico opcional (ver BotanicalSymbol). */
    val symbolKey: String? = null,
    val createdAt: Long,
    /** Ordem dos capítulos (definida pelo usuário). */
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
)

/** Tipo de relação entre palavras: os seis iniciais e os criados pelo usuário. */
@Entity(tableName = "relation_types")
data class RelationTypeEntity(
    @PrimaryKey val key: String,
    val label: String,
    val sortOrder: Int,
    val builtin: Boolean,
)

@Entity(
    tableName = "word_collections",
    primaryKeys = ["wordId", "collectionId"],
    foreignKeys = [
        ForeignKey(WordEntity::class, ["id"], ["wordId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CollectionEntity::class, ["id"], ["collectionId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("collectionId")],
)
data class WordCollectionCrossRef(
    val wordId: Long,
    val collectionId: Long,
    val addedAt: Long,
)

/**
 * Relação não direcionada entre duas palavras. Para evitar duplicatas,
 * o repositório sempre grava com wordAId < wordBId.
 */
@Entity(
    tableName = "word_relations",
    foreignKeys = [
        ForeignKey(WordEntity::class, ["id"], ["wordAId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(WordEntity::class, ["id"], ["wordBId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index("wordBId"),
        Index(value = ["wordAId", "wordBId", "type"], unique = true),
    ],
)
data class WordRelationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordAId: Long,
    val wordBId: Long,
    /** Ver RelationType. */
    val type: String,
    val note: String? = null,
    val createdAt: Long,
)

/** Registro da palavra apresentada em um dia (yyyy-MM-dd). */
@Entity(
    tableName = "daily_words",
    foreignKeys = [
        ForeignKey(WordEntity::class, ["id"], ["wordId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("wordId")],
)
data class DailyWordEntity(
    @PrimaryKey val day: String,
    val wordId: Long,
    val chosenAt: Long,
)

/** Configuração individual de cada widget colocado na tela inicial. */
@Entity(
    tableName = "widget_configs",
    foreignKeys = [
        ForeignKey(CollectionEntity::class, ["id"], ["collectionId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(LanguageEntity::class, ["id"], ["languageId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(WordEntity::class, ["id"], ["currentWordId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("collectionId"), Index("languageId"), Index("currentWordId")],
)
data class WidgetConfigEntity(
    @PrimaryKey val widgetId: Int,
    val style: String,
    val theme: String,
    val intervalMinutes: Int,
    val order: String,
    val favoritesOnly: Boolean,
    val collectionId: Long?,
    val languageId: Long?,
    val showNumber: Boolean,
    val showNextButton: Boolean,
    val currentWordId: Long?,
    val position: Int,
    val shuffleSeed: Long,
    val lastAdvancedAt: Long,
)

// ---------- Projeções ----------

data class WordFull(
    @Embedded val word: WordEntity,
    @Relation(parentColumn = "languageId", entityColumn = "id")
    val language: LanguageEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(WordCategoryCrossRef::class, parentColumn = "wordId", entityColumn = "categoryId"),
    )
    val categories: List<CategoryEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(WordCollectionCrossRef::class, parentColumn = "wordId", entityColumn = "collectionId"),
    )
    val collections: List<CollectionEntity>,
)

data class CollectionWithCount(
    @Embedded val collection: CollectionEntity,
    val wordCount: Int,
)

data class RelatedWordRow(
    val relationId: Long,
    val type: String,
    val note: String?,
    @Embedded(prefix = "w_") val word: WordEntity,
)

data class DailyWordRow(
    val day: String,
    @Embedded(prefix = "w_") val word: WordEntity,
)

data class IdUsage(val id: Long, val uses: Int)

data class KeyUsage(val key: String, val uses: Int)

data class CategoryUsage(
    val name: String,
    val uses: Int,
)

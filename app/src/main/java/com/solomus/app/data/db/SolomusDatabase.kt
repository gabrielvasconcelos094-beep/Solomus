package com.solomus.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LanguageEntity::class,
        WordEntity::class,
        CategoryEntity::class,
        WordCategoryCrossRef::class,
        CollectionEntity::class,
        WordCollectionCrossRef::class,
        WordRelationEntity::class,
        DailyWordEntity::class,
        WidgetConfigEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class SolomusDatabase : RoomDatabase() {
    abstract fun wordDao(): WordDao
    abstract fun languageDao(): LanguageDao
    abstract fun categoryDao(): CategoryDao
    abstract fun collectionDao(): CollectionDao
    abstract fun relationDao(): RelationDao
    abstract fun dailyWordDao(): DailyWordDao
    abstract fun widgetConfigDao(): WidgetConfigDao

    companion object {
        const val NAME = "solomus.db"

        /** Idiomas oferecidos de início. Nome em português, código BCP-47 para a síntese de voz. */
        val BUILTIN_LANGUAGES: List<Pair<String, String?>> = listOf(
            "Português" to "pt-BR",
            "Inglês" to "en",
            "Francês" to "fr",
            "Alemão" to "de",
            "Italiano" to "it",
            "Espanhol" to "es",
            "Japonês" to "ja",
            "Grego" to "el",
            "Latim" to "la",
            "Outros" to null,
        )

        fun seedLanguages(db: SupportSQLiteDatabase) {
            BUILTIN_LANGUAGES.forEachIndexed { index, (name, code) ->
                db.execSQL(
                    "INSERT OR IGNORE INTO languages (name, code, builtin, sortOrder) VALUES (?, ?, 1, ?)",
                    arrayOf<Any?>(name, code, index),
                )
            }
        }

        /** v2: imagens associadas às palavras (apenas colunas novas; nenhum dado é alterado). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE words ADD COLUMN imageFile TEXT")
                db.execSQL("ALTER TABLE words ADD COLUMN imageCaption TEXT")
                db.execSQL("ALTER TABLE words ADD COLUMN imageStyle TEXT")
                db.execSQL("ALTER TABLE words ADD COLUMN imageWidth INTEGER")
                db.execSQL("ALTER TABLE words ADD COLUMN imageHeight INTEGER")
            }
        }

        fun build(context: Context, inMemory: Boolean = false): SolomusDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, SolomusDatabase::class.java)
            } else {
                Room.databaseBuilder(context, SolomusDatabase::class.java, NAME)
            }
            return builder
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        seedLanguages(db)
                    }
                })
                .build()
        }
    }
}

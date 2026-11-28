package com.solomus.app

import com.solomus.app.data.db.CategoryEntity
import com.solomus.app.data.db.CollectionEntity
import com.solomus.app.data.db.LanguageEntity
import com.solomus.app.data.db.WordEntity
import com.solomus.app.data.db.WordFull

object TestData {
    val german = LanguageEntity(id = 4, name = "Alemão", code = "de", builtin = true)
    val japanese = LanguageEntity(id = 7, name = "Japonês", code = "ja", builtin = true)

    fun word(
        id: Long,
        text: String,
        language: LanguageEntity? = null,
        definition: String? = null,
        translation: String? = null,
        note: String? = null,
        favorite: Boolean = false,
        createdAt: Long = id * 1000,
        categories: List<CategoryEntity> = emptyList(),
        collections: List<CollectionEntity> = emptyList(),
        originalScript: String? = null,
    ) = WordFull(
        word = WordEntity(
            id = id, uid = "uid-$id", text = text, languageId = language?.id, definition = definition,
            translation = translation, note = note, favorite = favorite, createdAt = createdAt, updatedAt = createdAt,
            originalScript = originalScript,
        ),
        language = language,
        categories = categories,
        collections = collections,
    )
}

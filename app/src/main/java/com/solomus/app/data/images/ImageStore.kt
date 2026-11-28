package com.solomus.app.data.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

/** Dimensões e nome de uma imagem guardada. */
data class StoredImage(val file: String, val width: Int, val height: Int)

/**
 * Imagens das palavras, guardadas na área privada do app (files/images).
 *
 * - Na importação: corrige a rotação EXIF, reduz para no máximo [MAX_EDGE] px no lado maior
 *   (qualidade suficiente para tela e impressão em A5) e grava em JPEG de alta qualidade.
 *   A proporção original é sempre preservada.
 * - Nomes de arquivo são gerados pelo app (img-<uuid>.jpg); nunca vêm de fora sem validação.
 */
class ImageStore(val dir: File) {

    companion object {
        const val MAX_EDGE = 2048
        const val QUALITY = 90
        private val SAFE_NAME = Regex("^[A-Za-z0-9_-]{1,80}\\.(jpg|jpeg|png|webp)$")

        fun isSafeName(name: String) = SAFE_NAME.matches(name)

        fun sha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf); if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        /** Lê apenas o cabeçalho: devolve (largura, altura) se o arquivo for uma imagem decodificável. */
        fun probe(file: File): Pair<Int, Int>? {
            if (!file.isFile || file.length() == 0L) return null
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, o)
            return if (o.outWidth > 0 && o.outHeight > 0) o.outWidth to o.outHeight else null
        }
    }

    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    init {
        dir.mkdirs()
    }

    fun file(name: String): File = File(dir, name)

    fun exists(name: String?): Boolean = name != null && isSafeName(name) && file(name).isFile

    /** Importa uma imagem escolhida pelo usuário (seletor de fotos). */
    fun importFrom(context: Context, uri: Uri): StoredImage {
        val resolver = context.contentResolver
        val orientation = resolver.openInputStream(uri)?.use { readOrientation(it) } ?: ExifInterface.ORIENTATION_NORMAL
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Não foi possível ler esta imagem." }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Não foi possível ler esta imagem.")
        return save(normalize(decoded, orientation))
    }

    /** Adota um arquivo já validado (ex.: vindo de um backup), com um nome novo e seguro. */
    fun adopt(source: File): StoredImage {
        val (w, h) = probe(source) ?: error("Imagem inválida.")
        val ext = source.extension.lowercase().takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
        val name = "img-${UUID.randomUUID()}.$ext"
        source.copyTo(file(name), overwrite = true)
        return StoredImage(name, w, h)
    }

    private fun readOrientation(input: InputStream): Int =
        runCatching { ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            .getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun normalize(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
        }
        val longEdge = maxOf(src.width, src.height)
        if (longEdge > MAX_EDGE) {
            val k = MAX_EDGE.toFloat() / longEdge
            m.postScale(k, k)
        }
        val out = if (m.isIdentity) src else Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        // JPEG não tem transparência: imagens com alfa (PNG) ganham fundo de papel claro.
        if (!out.hasAlpha()) return out
        val flat = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply { drawColor(Color.rgb(250, 248, 243)); drawBitmap(out, 0f, 0f, null) }
        return flat
    }

    private fun save(bitmap: Bitmap): StoredImage {
        val name = "img-${UUID.randomUUID()}.jpg"
        FileOutputStream(file(name)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        return StoredImage(name, bitmap.width, bitmap.height)
    }

    /** Bitmap reduzido para exibição (cache em memória). */
    fun load(name: String, maxEdge: Int): Bitmap? {
        if (!isSafeName(name)) return null
        val key = "$name@$maxEdge"
        cache.get(key)?.let { return it }
        val f = file(name)
        val (w, h) = probe(f) ?: return null
        var sample = 1
        while (maxOf(w, h) / (sample * 2) >= maxEdge) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        cache.put(key, bmp)
        return bmp
    }

    fun delete(name: String?) {
        if (name == null || !isSafeName(name)) return
        file(name).delete()
        cache.snapshot().keys.filter { it.startsWith("$name@") }.forEach { cache.remove(it) }
    }

    /**
     * Apaga arquivos que nenhuma palavra referencia (edição cancelada, palavra excluída).
     * Arquivos muito recentes são preservados: podem pertencer a uma edição em andamento.
     */
    fun sweepOrphans(referenced: Set<String>, graceMillis: Long = 6 * 60 * 60 * 1000L, now: Long = System.currentTimeMillis()): Int {
        var removed = 0
        dir.listFiles()?.forEach { f ->
            if (f.name !in referenced && now - f.lastModified() > graceMillis) {
                if (f.delete()) removed++
            }
        }
        return removed
    }
}

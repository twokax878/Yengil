package com.yengil.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object GeminiClient {
    var baseUrl = "https://generativelanguage.googleapis.com/v1beta"
    private const val PROMPT =
        "You are a nutrition assistant. Look at the photo. If it does NOT show food or a drink, return is_food=false. " +
        "Otherwise estimate the whole visible portion as ONE entry: dish_name (short, in Uzbek Latin script, e.g. \"Osh\", \"Olma\"), " +
        "grams (total weight of the portion), kcal (total), protein, fat, carbs (grams, total). Numbers only, realistic estimates."

    private fun schema(): JSONObject {
        fun t(x: String) = JSONObject().put("type", x)
        return JSONObject().put("type", "OBJECT").put("properties", JSONObject()
            .put("is_food", t("BOOLEAN")).put("dish_name", t("STRING")).put("grams", t("NUMBER"))
            .put("kcal", t("NUMBER")).put("protein", t("NUMBER")).put("fat", t("NUMBER")).put("carbs", t("NUMBER")))
            .put("required", JSONArray().put("is_food"))
    }

    fun buildBody(jpeg: ByteArray): String = JSONObject()
        .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
            .put(JSONObject().put("text", PROMPT))
            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg")
                .put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)))))))
        .put("generationConfig", JSONObject().put("responseMimeType", "application/json")
            .put("responseSchema", schema()).put("temperature", 0.2))
        .toString()

    const val FALLBACK_MODEL = "gemini-flash-lite-latest"
    val FALLBACKS = listOf(FALLBACK_MODEL, "gemini-3.1-flash-lite", "gemini-3.7-flash", "gemini-3.8-flash")
    var maxTotalMs = 100_000L
    var retryDelayMs = 1500L
    @Volatile var lastModelUsed = ""

    /** Server band (5xx) yoki javob kechiksa — keyingi zaxira modelga o'tadi. */
    var hedgeMs = 4000L

    private fun retryable(r: Analysis) = r is Analysis.Fail && (r.kind == Analysis.Kind.BUSY || r.kind == Analysis.Kind.NO_INTERNET)

    /**
     * Tez natija uchun: birinchi model javob bermasa (hedgeMs) yoki band bo'lsa, darhol keyingisi parallel ishga tushadi.
     * Birinchi muvaffaqiyatli javob olinadi, qolganlari bekor qilinadi.
     */
    suspend fun analyze(jpeg: ByteArray, key: String, model: String, progress: ((Int) -> Unit)? = null): Analysis {
        val chain = (listOf(model) + FALLBACKS).distinct()
        val attempts = chain + chain
        var last: Analysis = Analysis.Fail(Analysis.Kind.OTHER)
        kotlinx.coroutines.withTimeoutOrNull(maxTotalMs) {
            kotlinx.coroutines.coroutineScope {
                val ch = kotlinx.coroutines.channels.Channel<Analysis>(kotlinx.coroutines.channels.Channel.UNLIMITED)
                var started = 0; var finished = 0
                fun launchNext() { val m = attempts[started++]; lastModelUsed = m; progress?.invoke(started); launch { ch.send(analyzeOnce(jpeg, key, m)) } }
                launchNext()
                while (finished < started) {
                    val r = kotlinx.coroutines.withTimeoutOrNull(if (started < attempts.size) hedgeMs else Long.MAX_VALUE) { ch.receive() }
                    if (r == null) { launchNext(); continue }
                    finished++; last = r
                    if (!retryable(r)) { coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() }; return@coroutineScope }
                    if (r is Analysis.Fail && r.kind == Analysis.Kind.NO_INTERNET && !Net.online(Graph.app)) return@coroutineScope
                    if (started < attempts.size && finished == started) { kotlinx.coroutines.delay(retryDelayMs); launchNext() }
                }
            }
        }
        return last
    }

    private suspend fun analyzeOnce(jpeg: ByteArray, key: String, model: String): Analysis = withContext(Dispatchers.IO) {
        try {
            val c = URL("$baseUrl/models/$model:generateContent")
                .openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.connectTimeout = 20000; c.readTimeout = 25000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("x-goog-api-key", key)
            c.outputStream.use { it.write(buildBody(jpeg).toByteArray()) }
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            c.disconnect()
            GeminiParser.parse(code, body)
        } catch (e: java.net.SocketTimeoutException) {
            Analysis.Fail(Analysis.Kind.BUSY, "vaqt tugadi")
        } catch (e: IOException) {
            Analysis.Fail(Analysis.Kind.NO_INTERNET, "${e.javaClass.simpleName}: ${e.message}".take(160))
        } catch (e: Exception) {
            Analysis.Fail(Analysis.Kind.OTHER, e.message.orEmpty())
        }
    }
}

object Net {
    fun online(c: Context): Boolean = try {
        val cm = c.getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: Exception) { true }
}

object ImageUtil {
    suspend fun thumb(ctx: Context, uri: Uri): Bitmap? =
        prepare(ctx, uri, 640)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

    /** Rasmni 1024 px gacha kichraytirib, JPEG qiladi (aylantirishni hisobga oladi). */
    suspend fun prepare(ctx: Context, uri: Uri, maxSide: Int = 800): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val r = ctx.contentResolver
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (o.outWidth / (s * 2) >= maxSide && o.outHeight / (s * 2) >= maxSide) s *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = s }
            var bmp = r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return@withContext null
            val rot = r.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            val k = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
            val m = Matrix().apply { if (k < 1f) postScale(k, k); if (rot != 0f) postRotate(rot) }
            if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 75, it) }.toByteArray()
        } catch (e: Exception) { null }
    }
}

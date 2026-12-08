package com.yengil.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Oddiy soxta Gemini serveri (127.0.0.1). */
class FakeGemini(var code: Int = 200, var body: String = "") : AutoCloseable {
    private val ss = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
    val port get() = ss.localPort
    @Volatile var hits = 0; @Volatile var models = mutableListOf<String>(); @Volatile var path = ""; @Volatile var headers = ""; @Volatile var reqBody = ""
    init {
        thread(isDaemon = true) {
            while (!ss.isClosed) try {
                val s = ss.accept()
                val inp = s.getInputStream()
                val sb = StringBuilder(); var last4 = ""
                while (!last4.endsWith("\r\n\r\n")) { val ch = inp.read(); if (ch < 0) break; sb.append(ch.toChar()); last4 = (last4 + ch.toChar()).takeLast(4) }
                headers = sb.toString(); hits++; path = headers.lineSequence().first().split(" ").getOrElse(1) { "" }; models.add(path)
                val len = Regex("(?i)content-length:\\s*(\\d+)").find(headers)?.groupValues?.get(1)?.toInt() ?: 0
                val buf = ByteArray(len); var n = 0
                while (n < len) { val r = inp.read(buf, n, len - n); if (r < 0) break; n += r }
                reqBody = String(buf)
                val out = body.toByteArray()
                s.getOutputStream().apply {
                    write("HTTP/1.1 $code X\r\nContent-Type: application/json\r\nContent-Length: ${out.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    write(out); flush()
                }
                s.close()
            } catch (e: Exception) { }
        }
    }
    fun use() { GeminiClient.baseUrl = "http://127.0.0.1:$port/v1beta" }
    override fun close() { ss.close(); GeminiClient.baseUrl = "https://generativelanguage.googleapis.com/v1beta" }

    companion object {
        fun wrap(json: String) = JSONObject().put("candidates", JSONArray().put(JSONObject().put("content",
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", json)))))).toString()
        const val FOOD = """{"is_food":true,"dish_name":"Osh","grams":300,"kcal":540,"protein":15,"fat":22,"carbs":65}"""
        fun jpeg(ctx: Context, w: Int = 3000, h: Int = 2000): Uri {
            val f = File(ctx.cacheDir, "t_${System.nanoTime()}.jpg")
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFCC8844.toInt()) }
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            return Uri.fromFile(f)
        }
    }
}

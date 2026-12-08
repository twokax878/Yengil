package com.yengil.app

import org.json.JSONObject

data class FoodResult(
    val dish: String, val grams: Double, val kcal: Double,
    val protein: Double, val fat: Double, val carbs: Double
)

sealed class Analysis {
    data class Food(val food: FoodResult) : Analysis()
    object NotFood : Analysis()
    data class Fail(val kind: Kind, val detail: String = "") : Analysis()
    enum class Kind { NO_INTERNET, BAD_KEY, QUOTA, BAD_MODEL, BLOCKED, BAD_RESPONSE, BUSY, OTHER }
}

object GeminiParser {
    /** Gemini HTTP javobini tahlil qiladi. [code] — HTTP status kodi. */
    fun parse(code: Int, body: String): Analysis {
        if (code != 200) return httpError(code, body)
        return try {
            val root = JSONObject(body)
            val cands = root.optJSONArray("candidates")
            if (cands == null || cands.length() == 0) {
                val blocked = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                return if (blocked.isNotEmpty()) Analysis.Fail(Analysis.Kind.BLOCKED, blocked)
                else Analysis.Fail(Analysis.Kind.BAD_RESPONSE)
            }
            val parts = cands.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            parseFoodJson(sb.toString())
        } catch (e: Exception) {
            Analysis.Fail(Analysis.Kind.BAD_RESPONSE, e.message.orEmpty())
        }
    }

    fun parseFoodJson(text: String): Analysis {
        val clean = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        if (clean.isEmpty()) return Analysis.Fail(Analysis.Kind.BAD_RESPONSE)
        return try {
            val o = JSONObject(clean)
            if (!o.optBoolean("is_food", false)) return Analysis.NotFood
            val grams = o.optDouble("grams", Double.NaN)
            val kcal = o.optDouble("kcal", Double.NaN)
            val dish = o.optString("dish_name").trim()
            if (dish.isEmpty() || grams.isNaN() || kcal.isNaN() || grams <= 0 || kcal < 0 || grams > 5000 || kcal > 6000)
                return Analysis.Fail(Analysis.Kind.BAD_RESPONSE, "qiymatlar noto'g'ri")
            fun d(k: String) = o.optDouble(k, 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }
            Analysis.Food(FoodResult(dish, grams, kcal, d("protein"), d("fat"), d("carbs")))
        } catch (e: Exception) {
            Analysis.Fail(Analysis.Kind.BAD_RESPONSE, e.message.orEmpty())
        }
    }

    fun httpError(code: Int, body: String): Analysis {
        val msg = try { JSONObject(body).optJSONObject("error")?.optString("message").orEmpty() } catch (e: Exception) { "" }
        val low = msg.lowercase()
        val kind = when {
            code == 429 || low.contains("quota") || low.contains("rate limit") -> Analysis.Kind.QUOTA
            code == 401 || code == 403 || low.contains("api key") -> Analysis.Kind.BAD_KEY
            code == 404 -> Analysis.Kind.BAD_MODEL
            code in 500..599 || low.contains("high demand") || low.contains("overloaded") -> Analysis.Kind.BUSY
            else -> Analysis.Kind.OTHER
        }
        return Analysis.Fail(kind, "HTTP $code $msg".trim())
    }

    fun message(f: Analysis.Fail): String = when (f.kind) {
        Analysis.Kind.NO_INTERNET -> "Gemini bilan ulanib bo'lmadi. Internet yoki VPN ni tekshiring. (${f.detail})"
        Analysis.Kind.BAD_KEY -> "API kaliti noto'g'ri. Sozlamalarda kalitni tekshiring."
        Analysis.Kind.QUOTA -> "Bepul limit tugadi. Birozdan keyin yoki ertaga urinib ko'ring."
        Analysis.Kind.BAD_MODEL -> "Model topilmadi. Sozlamalarda model nomini tekshiring."
        Analysis.Kind.BLOCKED -> "So'rov Gemini tomonidan rad etildi."
        Analysis.Kind.BAD_RESPONSE -> "Javobni tushunib bo'lmadi. Qayta urinib ko'ring."
        Analysis.Kind.BUSY -> "Gemini serveri hozir band (Google tomonida). Bir necha daqiqadan keyin qayta urinib ko'ring."
        Analysis.Kind.OTHER -> "Xatolik: ${f.detail}"
    }
}

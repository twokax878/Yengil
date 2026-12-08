package com.yengil.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object Backup {
    private fun <T> arr(l: List<T>, f: (T) -> JSONObject) = JSONArray().also { a -> l.forEach { a.put(f(it)) } }

    suspend fun export(c: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val d = Graph.dao
        val o = JSONObject().put("app", "yengil").put("version", 1)
        d.profileOnce()?.let { p -> o.put("profile", JSONObject().put("name", p.name).put("male", p.male).put("age", p.age)
            .put("h", p.heightCm).put("w", p.weightKg).put("goal", p.goalKg).put("act", p.activity)
            .put("preg", p.pregnant).put("bf", p.breastfeeding).put("dia", p.diabetes)) }
        o.put("meals", arr(d.allMeals()) { JSONObject().put("day", it.day).put("ts", it.ts).put("type", it.type).put("name", it.name)
            .put("g", it.grams).put("k", it.kcal).put("p", it.protein).put("f", it.fat).put("c", it.carbs).put("ap", it.approx) })
        o.put("saved", arr(d.allSaved()) { JSONObject().put("name", it.name).put("k", it.kcal100).put("p", it.p100).put("f", it.f100)
            .put("c", it.c100).put("g", it.grams).put("custom", it.custom) })
        o.put("weights", arr(d.allWeights()) { JSONObject().put("day", it.day).put("kg", it.kg) })
        o.put("water", arr(d.allWater()) { JSONObject().put("day", it.day).put("ml", it.ml) })
        o.put("steps", arr(d.allSteps()) { JSONObject().put("day", it.day).put("n", it.steps) })
        o.put("workouts", arr(d.allWorkouts()) { JSONObject().put("day", it.day).put("name", it.name).put("min", it.minutes).put("k", it.kcal) })
        val s = JSONObject(); Graph.prefs.backupMap().forEach { (k, v) -> s.put(k, v) }; o.put("settings", s) // API kalit yo'q
        c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(o.toString().toByteArray()) }
    }

    /** @return xato matni yoki null (muvaffaqiyatli) */
    suspend fun import(c: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val txt = c.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            val o = JSONObject(txt)
            if (o.optString("app") != "yengil") return@withContext "Bu Yengil zaxira fayli emas."
            fun <T> list(k: String, f: (JSONObject) -> T): List<T> {
                val a = o.optJSONArray(k) ?: return emptyList()
                return (0 until a.length()).map { f(a.getJSONObject(it)) }
            }
            val profile = o.optJSONObject("profile")?.let { p -> Profile(1, p.getString("name"), p.getBoolean("male"), p.getInt("age"),
                p.getDouble("h"), p.getDouble("w"), p.getDouble("goal"), p.getInt("act"), p.getBoolean("preg"), p.getBoolean("bf"), p.getBoolean("dia")) }
            val meals = list("meals") { Meal(0, it.getLong("day"), it.getLong("ts"), it.getInt("type"), it.getString("name"), it.getDouble("g"),
                it.getDouble("k"), it.getDouble("p"), it.getDouble("f"), it.getDouble("c"), it.optBoolean("ap")) }
            val saved = list("saved") { SavedFood(0, it.getString("name"), it.getDouble("k"), it.getDouble("p"), it.getDouble("f"), it.getDouble("c"), it.getDouble("g"), it.getBoolean("custom")) }
            val weights = list("weights") { WeightEntry(it.getLong("day"), it.getDouble("kg")) }
            val water = list("water") { WaterEntry(it.getLong("day"), it.getInt("ml")) }
            val steps = list("steps") { StepEntry(it.getLong("day"), it.getInt("n")) }
            val workouts = list("workouts") { Workout(0, it.getLong("day"), it.getString("name"), it.getInt("min"), it.getInt("k")) }
            Graph.db.clearAllTables()
            val d = Graph.dao
            profile?.let { d.saveProfile(it) }
            d.putMeals(meals); d.putSavedList(saved); d.putWeights(weights); d.putWaters(water); d.putStepList(steps); d.putWorkouts(workouts)
            o.optJSONObject("settings")?.let { s ->
                val p = Graph.prefs
                p.theme = s.optInt("theme", 0); p.walkNotify = s.optBoolean("walk", true); p.remindFood = s.optBoolean("rfood")
                p.remindWater = s.optBoolean("rwater"); p.remindWeigh = s.optBoolean("rweigh")
                p.model = s.optString("model", Prefs.DEFAULT_MODEL)
            }
            null
        } catch (e: Exception) { "Faylni o'qib bo'lmadi: ${e.message}" }
    }

    suspend fun wipe(c: Context) = withContext(Dispatchers.IO) {
        Graph.db.clearAllTables(); Graph.prefs.clearAll()
        Notify.scheduleReminders(c) // prefs tozalangan — barcha eslatmalar bekor qilinadi
    }
}

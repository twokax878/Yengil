package com.yengil.app

import org.junit.Assert.*
import org.junit.Test

class GeminiParserTest {
    private fun wrap(text: String) = org.json.JSONObject().put("candidates", org.json.JSONArray().put(
        org.json.JSONObject().put("content", org.json.JSONObject().put("parts",
            org.json.JSONArray().put(org.json.JSONObject().put("text", text)))))).toString()

    private val ok = """{"is_food":true,"dish_name":"Osh","grams":300,"kcal":540.5,"protein":15,"fat":22,"carbs":65}"""

    @Test fun parsesFood() {
        val r = GeminiParser.parse(200, wrap(ok)) as Analysis.Food
        assertEquals("Osh", r.food.dish); assertEquals(300.0, r.food.grams, 0.01); assertEquals(540.5, r.food.kcal, 0.01)
        assertEquals(65.0, r.food.carbs, 0.01)
    }
    @Test fun parsesFencedJson() {
        assertTrue(GeminiParser.parse(200, wrap("```json\n$ok\n```")) is Analysis.Food)
    }
    @Test fun notFood() {
        assertTrue(GeminiParser.parse(200, wrap("""{"is_food":false}""")) is Analysis.NotFood)
    }
    @Test fun garbage() {
        assertEquals(Analysis.Kind.BAD_RESPONSE, (GeminiParser.parse(200, wrap("hello")) as Analysis.Fail).kind)
        assertEquals(Analysis.Kind.BAD_RESPONSE, (GeminiParser.parse(200, "{}") as Analysis.Fail).kind)
        assertEquals(Analysis.Kind.BAD_RESPONSE, (GeminiParser.parse(200, "not json") as Analysis.Fail).kind)
    }
    @Test fun invalidValuesRejected() {
        assertTrue(GeminiParser.parse(200, wrap("""{"is_food":true,"dish_name":"X","grams":0,"kcal":10}""")) is Analysis.Fail)
        assertTrue(GeminiParser.parse(200, wrap("""{"is_food":true,"dish_name":"","grams":100,"kcal":10}""")) is Analysis.Fail)
        assertTrue(GeminiParser.parse(200, wrap("""{"is_food":true,"dish_name":"X","grams":100,"kcal":-5}""")) is Analysis.Fail)
    }
    @Test fun missingMacrosDefaultZero() {
        val r = GeminiParser.parse(200, wrap("""{"is_food":true,"dish_name":"Olma","grams":150,"kcal":78}""")) as Analysis.Food
        assertEquals(0.0, r.food.protein, 0.0)
    }
    @Test fun badKey() {
        val b = """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","status":"INVALID_ARGUMENT"}}"""
        assertEquals(Analysis.Kind.BAD_KEY, (GeminiParser.parse(400, b) as Analysis.Fail).kind)
        assertEquals(Analysis.Kind.BAD_KEY, (GeminiParser.parse(403, "{}") as Analysis.Fail).kind)
    }
    @Test fun quota() {
        assertEquals(Analysis.Kind.QUOTA, (GeminiParser.parse(429, """{"error":{"message":"Resource exhausted"}}""") as Analysis.Fail).kind)
    }
    @Test fun badModelAndOther() {
        assertEquals(Analysis.Kind.BAD_MODEL, (GeminiParser.parse(404, "{}") as Analysis.Fail).kind)
        assertEquals(Analysis.Kind.BUSY, (GeminiParser.parse(500, "oops") as Analysis.Fail).kind)
        assertEquals(Analysis.Kind.BUSY, (GeminiParser.parse(503, """{"error":{"message":"This model is currently experiencing high demand."}}""") as Analysis.Fail).kind)
        assertEquals(Analysis.Kind.OTHER, (GeminiParser.parse(418, "x") as Analysis.Fail).kind)
    }
    @Test fun blocked() {
        val b = """{"promptFeedback":{"blockReason":"SAFETY"}}"""
        assertEquals(Analysis.Kind.BLOCKED, (GeminiParser.parse(200, b) as Analysis.Fail).kind)
    }
}

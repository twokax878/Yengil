package com.yengil.app

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class LogicTest {
    @get:Rule val perm: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    private val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)

    @Before fun setUp() { runBlocking { Backup.wipe(ctx) }; Notify.hourNow = { 12 }; nm.cancelAll() }
    @After fun tearDown() { Notify.hourNow = { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }; runBlocking { Backup.wipe(ctx) } }

    private fun pending(code: Int, kind: Int, idx: Int) = PendingIntent.getBroadcast(ctx, code,
        Intent(ctx, AlarmReceiver::class.java).setAction(Notify.ACT).putExtra("kind", kind).putExtra("idx", idx),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

    private inline fun <T> eventually(f: () -> T?): T { repeat(40) { f()?.let { return it }; Thread.sleep(100) }; fail("kutilgan natija kelmadi"); throw IllegalStateException() }

    @Test fun apiKeyEncrypted() {
        val k = "AIzaSECRET-KEY-123"
        assertNotEquals(k, Secure.encrypt(k)); assertEquals(k, Secure.decrypt(Secure.encrypt(k)))
        Graph.prefs.apiKey = k
        assertEquals(k, Graph.prefs.apiKey)
        val raw = ctx.getSharedPreferences("yengil", 0).all.values.joinToString { it.toString() }
        assertFalse(raw.contains(k))
        Graph.prefs.apiKey = null; assertNull(Graph.prefs.apiKey)
    }

    @Test fun backupRoundtripWithoutKey() = runBlocking {
        val d = Graph.dao
        d.saveProfile(Profile(1, "Ali", true, 35, 180.0, 90.0, 80.0, 2, false, false, false))
        d.addMeal(Meal(0, 10, 1000, 0, "Osh", 300.0, 540.0, 15.0, 22.0, 65.0, true)); d.addMeal(Meal(0, 10, 2000, 1, "Non", 100.0, 270.0, 8.0, 1.5, 54.0))
        d.addSaved(SavedFood(0, "Mening", 100.0, 1.0, 2.0, 3.0, 150.0, true))
        d.putWeight(WeightEntry(10, 90.5)); d.putWater(WaterEntry(10, 750)); d.putSteps(StepEntry(10, 4321)); d.addWorkout(Workout(0, 10, "Yugurish", 30, 250))
        Graph.prefs.apiKey = "AIzaBACKUPKEY"; Graph.prefs.theme = 2
        val f = File(ctx.cacheDir, "b.json"); val u = Uri.fromFile(f)
        Backup.export(ctx, u)
        assertFalse("kalit zaxirada bo'lmasligi kerak", f.readText().contains("AIzaBACKUPKEY"))
        Backup.wipe(ctx)
        assertTrue(d.allMeals().isEmpty()); assertNull(d.profileOnce()); assertNull(Graph.prefs.apiKey)
        assertNull(Backup.import(ctx, u))
        assertEquals("Ali", d.profileOnce()!!.name); assertEquals(2, d.allMeals().size); assertTrue(d.allMeals().first { it.name == "Osh" }.approx)
        assertEquals(1, d.allSaved().size); assertEquals(90.5, d.allWeights().single().kg, 0.0); assertEquals(750, d.allWater().single().ml)
        assertEquals(4321, d.allSteps().single().steps); assertEquals("Yugurish", d.allWorkouts().single().name); assertEquals(2, Graph.prefs.theme)
        assertNull(Graph.prefs.apiKey)
        File(ctx.cacheDir, "bad.json").writeText("{\"x\":1}")
        assertNotNull(Backup.import(ctx, Uri.fromFile(File(ctx.cacheDir, "bad.json"))))
    }

    @Test fun geminiClientResponses() = runBlocking {
        val jpg = byteArrayOf(1, 2, 3)
        FakeGemini(200, FakeGemini.wrap(FakeGemini.FOOD)).use { s ->
            s.use()
            val r = GeminiClient.analyze(jpg, "KEY123", "m1")
            assertTrue(r is Analysis.Food); assertEquals(540.0, (r as Analysis.Food).food.kcal, 0.0)
            assertEquals("/v1beta/models/m1:generateContent", s.path)
            assertTrue(s.headers.contains("x-goog-api-key: KEY123", true))
            assertTrue(s.reqBody.contains("inline_data") && s.reqBody.contains("responseSchema") && s.reqBody.contains("responseMimeType"))
            assertFalse(s.reqBody.contains("KEY123"))
            s.body = FakeGemini.wrap("""{"is_food":false}"""); assertTrue(GeminiClient.analyze(jpg, "K", "m") is Analysis.NotFood)
            s.code = 403; s.body = """{"error":{"message":"API key not valid"}}"""
            assertEquals(Analysis.Kind.BAD_KEY, (GeminiClient.analyze(jpg, "K", "m") as Analysis.Fail).kind)
            s.code = 429; s.body = """{"error":{"message":"quota"}}"""
            assertEquals(Analysis.Kind.QUOTA, (GeminiClient.analyze(jpg, "K", "m") as Analysis.Fail).kind)
            s.code = 503; s.body = """{"error":{"message":"high demand"}}"""; s.hits = 0; s.models.clear(); GeminiClient.retryDelayMs = 0; GeminiClient.hedgeMs = 0
            assertEquals(Analysis.Kind.BUSY, (GeminiClient.analyze(jpg, "K", "m1") as Analysis.Fail).kind)
            assertEquals("5 model x 2 aylanish", 10, s.hits); assertTrue(s.models.any { it.contains("gemini-3.8-flash") }); assertTrue(s.models.any { it.contains(GeminiClient.FALLBACK_MODEL) })
            GeminiClient.hedgeMs = 60_000; s.hits = 0; s.code = 200; s.body = FakeGemini.wrap(FakeGemini.FOOD)
            assertTrue(GeminiClient.analyze(jpg, "K", "m1") is Analysis.Food); assertEquals(1, s.hits)
            s.code = 200; s.body = "garbage"
            assertEquals(Analysis.Kind.BAD_RESPONSE, (GeminiClient.analyze(jpg, "K", "m") as Analysis.Fail).kind)
        }
        // server yopilgan — internet yo'q holati
        val dead = FakeGemini(); dead.use(); val p = dead.port; dead.close(); GeminiClient.baseUrl = "http://127.0.0.1:$p/v1beta"
        assertEquals(Analysis.Kind.NO_INTERNET, (GeminiClient.analyze(byteArrayOf(1), "K", "m") as Analysis.Fail).kind)
        GeminiClient.baseUrl = "https://generativelanguage.googleapis.com/v1beta"
    }

    @Test fun imageIsDownscaled() = runBlocking {
        val out = ImageUtil.prepare(ctx, FakeGemini.jpeg(ctx))!!
        val b = BitmapFactory.decodeByteArray(out, 0, out.size)
        assertTrue("${b.width}x${b.height}", maxOf(b.width, b.height) <= 1024 && maxOf(b.width, b.height) > 500)
    }

    @Test fun photoFlowSavesMealAndWalkAlarmAndUndo() = runBlocking {
        Graph.prefs.apiKey = "K"
        FakeGemini(200, FakeGemini.wrap(FakeGemini.FOOD)).use { s ->
            s.use()
            val o = PhotoFlow.run(ctx, FakeGemini.jpeg(ctx)) as PhotoFlow.Outcome.Done
            val m = Graph.dao.allMeals().single()
            assertEquals("Osh", m.name); assertTrue(m.approx); assertEquals(540.0, m.kcal, 0.0); assertEquals(o.meal.id, m.id)
            assertNotNull("10 daqiqalik alarm rejalashtirilmagan", pending(10_000 + m.id.toInt(), 9, 0))
            Notify.cancelWalk(ctx, m.id); Graph.dao.deleteMeal(m.id)
            assertNull("bekor qilinganda alarm o'chishi kerak", pending(10_000 + m.id.toInt(), 9, 0))
            assertTrue(Graph.dao.allMeals().isEmpty())
            // ovqat emas
            s.body = FakeGemini.wrap("""{"is_food":false}"""); val n = PhotoFlow.run(ctx, FakeGemini.jpeg(ctx))
            assertTrue(n is PhotoFlow.Outcome.Msg); assertTrue(Graph.dao.allMeals().isEmpty())
            // xizmat o'chiq: yozuv bor, alarm yo'q
            Graph.prefs.walkNotify = false; s.body = FakeGemini.wrap(FakeGemini.FOOD)
            val o2 = PhotoFlow.run(ctx, FakeGemini.jpeg(ctx)) as PhotoFlow.Outcome.Done
            assertNull(pending(10_000 + o2.meal.id.toInt(), 9, 0))
        }
        // kalitsiz
        Graph.prefs.apiKey = null
        assertTrue((PhotoFlow.run(ctx, FakeGemini.jpeg(ctx)) as PhotoFlow.Outcome.Msg).text.contains("API kalit"))
    }

    @Test fun walkNotificationRules() {
        val r = AlarmReceiver()
        r.onReceive(ctx, Intent().putExtra("kind", 9))
        val n = eventually { nm.activeNotifications.firstOrNull { it.id == 9 } }
        val txt = n.notification.extras.getCharSequence("android.text").toString().lowercase() + n.notification.extras.getCharSequence("android.title")
        assertTrue(txt.contains("sayr")); assertFalse(txt.contains("kuydir") || txt.contains("otrabot") || txt.contains("сжеч") || txt.contains("отработ"))
        nm.cancelAll()
        Notify.hourNow = { 23 }; r.onReceive(ctx, Intent().putExtra("kind", 9)); Thread.sleep(500)
        assertTrue("22:00–08:00 da bildirishnoma bo'lmasligi kerak", nm.activeNotifications.none { it.id == 9 })
        Notify.hourNow = { 7 }; r.onReceive(ctx, Intent().putExtra("kind", 9)); Thread.sleep(500)
        assertTrue(nm.activeNotifications.none { it.id == 9 })
        Notify.hourNow = { 12 }; Graph.prefs.walkNotify = false; r.onReceive(ctx, Intent().putExtra("kind", 9)); Thread.sleep(500)
        assertTrue(nm.activeNotifications.none { it.id == 9 })
    }

    @Test fun remindersScheduleAndToggle() {
        Graph.prefs.remindWater = true; Notify.scheduleReminders(ctx)
        assertNotNull(pending(103, 1, 3)); assertNull(pending(100, 0, 0)); assertNull(pending(106, 2, 6))
        Graph.prefs.remindFood = true; Graph.prefs.remindWeigh = true; Notify.scheduleReminders(ctx)
        assertNotNull(pending(100, 0, 0)); assertNotNull(pending(106, 2, 6))
        AlarmReceiver().onReceive(ctx, Intent().putExtra("kind", 1).putExtra("idx", 3))
        eventually { nm.activeNotifications.firstOrNull { it.id == 103 } }
        Graph.prefs.remindWater = false; Graph.prefs.remindFood = false; Graph.prefs.remindWeigh = false; Notify.scheduleReminders(ctx)
        assertNull(pending(103, 1, 3)); assertNull(pending(100, 0, 0)); assertNull(pending(106, 2, 6))
        nm.cancelAll(); AlarmReceiver().onReceive(ctx, Intent().putExtra("kind", 1).putExtra("idx", 3)); Thread.sleep(500)
        assertTrue("o'chiq eslatma ko'rsatilmasligi kerak", nm.activeNotifications.none { it.id == 103 })
        assertNull("o'chiq eslatma qayta rejalashtirilmasligi kerak", pending(103, 1, 3))
    }

    @Test fun backgroundStepSamplingScheduledAndStreakStored() {
        Notify.scheduleSteps(ctx); assertNotNull("qadam alarmi rejalashtirilmagan", pending(200, 8, 0))
        val d = java.time.LocalDate.now().toEpochDay()
        Graph.prefs.openDays = ""
        Graph.prefs.touchOpen(d - 2); Graph.prefs.touchOpen(d - 1); assertEquals(3, Graph.prefs.touchOpen(d))
        assertEquals(3, Graph.prefs.bestStreak)
    }

    @Test fun stepCounterLogic() = runBlocking {
        val p = Graph.prefs
        StepTracker.handle(1000f, 100); assertEquals(0, p.stepToday)
        StepTracker.handle(1100f, 100); assertEquals(100, p.stepToday)
        eventually { Graph.dao.allSteps().firstOrNull { it.day == 100L && it.steps == 100 } }
        StepTracker.handle(1150f, 100); assertEquals(150, p.stepToday)
        StepTracker.handle(20f, 100); assertEquals(170, p.stepToday) // telefon qayta yoqilgan
        StepTracker.handle(60f, 101) // yangi kun
        eventually { Graph.dao.allSteps().firstOrNull { it.day == 100L && it.steps == 210 } }
        assertEquals(101L, p.stepDay); assertEquals(0, p.stepToday)
        StepTracker.setToday(5000)
        eventually { Graph.dao.allSteps().firstOrNull { it.day == java.time.LocalDate.now().toEpochDay() && it.steps == 5000 } }
        assertEquals(5000, p.stepToday)
    }
}

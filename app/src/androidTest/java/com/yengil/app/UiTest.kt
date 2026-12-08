package com.yengil.app

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class UiTest {
    @get:Rule val rule = createEmptyComposeRule()
    @get:Rule val perm: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.ACTIVITY_RECOGNITION)
    private val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var sc: ActivityScenario<MainActivity>? = null
    private val prof = Profile(1, "Test", false, 30, 165.0, 80.0, 65.0, 1, false, false, false)

    @Before fun setUp() { runBlocking { Backup.wipe(ctx) } }
    @After fun tearDown() { sc?.close(); runBlocking { Backup.wipe(ctx) } }

    private fun start(p: Profile? = prof, photo: String? = null) {
        runBlocking { if (p != null) Graph.dao.saveProfile(p) }
        val i = Intent(ctx, MainActivity::class.java).apply { photo?.let { putExtra("test_photo", it) } }
        sc = ActivityScenario.launch(i)
    }
    private fun waitText(t: String, sub: Boolean = true) {
        try { rule.waitUntil(8000) { rule.onAllNodesWithText(t, substring = sub).fetchSemanticsNodes().isNotEmpty() } }
        catch (e: Throwable) {
            val tree = try { rule.onRoot().printToString(60).replace(Regex("\\s+"), " ") } catch (x: Throwable) { "?" }
            throw AssertionError("'$t' topilmadi. Ekran: " + Regex("(Text|EditableText) = '\\[[^]]*]'").findAll(tree).joinToString(" ") { it.value }.take(1200))
        }
    }
    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label))
    private fun type(label: String, v: String) { field(label).performScrollTo(); field(label).performTextInput(v) }
    private fun click(t: String) { rule.onNodeWithText(t).performScrollTo().performClick() }
    private fun d(t: String) { rule.onNodeWithText(t).performClick() }
    private fun tab(t: String) { rule.onNodeWithText(t).performClick() }

    @Test fun onboardingValidatesAndComputesNorm() {
        start(null)
        waitText("Yengil ilovasiga xush kelibsiz")
        click("Saqlash"); waitText("Ismni kiriting.")
        type("Ism", "Test"); type("Yosh", "5"); type("Bo'y (sm)", "165"); type("Vazn (kg)", "80"); type("Xohlangan vazn (kg)", "65")
        click("Saqlash"); waitText("Yosh 10 dan 100 gacha bo'lsin.")
        field("Yosh").performTextClearance(); type("Yosh", "30")
        click("Saqlash")
        waitText("Salom, Test!"); waitText("Me'yor: 1672 kkal")
        assertEquals(80.0, runBlocking { Graph.dao.allWeights() }.single().kg, 0.0)
    }

    @Test fun noDeficitWarningForDiabetes() {
        start(prof.copy(diabetes = true))
        waitText("Muhim eslatma"); waitText("shifokor bilan maslahatlashing")
        waitText("Me'yor: 2090 kkal")
    }

    @Test fun homeShowsNormAndButtons() {
        start()
        waitText("Me'yor: 1672 kkal"); rule.onNodeWithText("Kamera").assertIsEnabled(); rule.onNodeWithText("Galereya").assertIsEnabled()
        waitText("Qolgan kaloriyaga nima yesam bo'ladi?"); waitText("Maslahat")
    }

    @Test fun diaryAddEditDeleteFavorites() {
        start()
        tab("Kundalik"); waitText("Jami: 0 / 1672 kkal")
        rule.onAllNodesWithContentDescription("Qo'shish")[0].performClick()
        waitText("ovqat qo'shish"); field("Qidirish").performTextInput("Osh")
        rule.onNodeWithText("Osh (palov)", substring = true).performClick()
        d("Qo'shish")
        waitText("Jami: 570 / 1672 kkal"); waitText("Osh (palov)")
        // tahrirlash
        rule.onNodeWithText("Osh (palov)", substring = true).performClick()
        waitText("Tuzatish"); field("Kaloriya (kkal)").performTextClearance(); field("Kaloriya (kkal)").performTextInput("500")
        rule.onNode(hasText("Saqlash") and hasAnyAncestor(isDialog())).performClick()
        waitText("Jami: 500 / 1672 kkal")
        // o'chirish
        rule.onAllNodesWithContentDescription("O'chirish")[0].performClick()
        waitText("Jami: 0 / 1672 kkal")
        // sevimli va o'z taom
        rule.onAllNodesWithContentDescription("Qo'shish")[1].performClick()
        waitText("ovqat qo'shish"); field("Qidirish").performTextInput("Banan")
        rule.onNode(hasText("Banan", substring = true) and !hasSetTextAction()).performClick()
        d("Saqlash"); d("Orqaga")
        rule.onNodeWithText("Yangi").performClick()
        field("Nomi").performTextInput("Mening taomim"); field("kkal").performTextInput("123")
        d("Saqlash")
        waitText("Mening taomim (o'zimniki)"); waitText("Banan")
        assertEquals(2, runBlocking { Graph.dao.allSaved() }.size)
        rule.onNodeWithText("Mening taomim (o'zimniki)").performClick()
        d("Qo'shish"); waitText("Mening taomim")
        assertEquals(1, runBlocking { Graph.dao.allMeals() }.size)
        assertEquals(1, runBlocking { Graph.dao.allMeals() }.single().type)
    }

    @Test fun activityWeightWaterStepsWorkouts() {
        start()
        tab("Faoliyat"); waitText("Hozir: 80.0 kg")
        type("Bugungi vazn (kg)", "79"); click("Yozish"); waitText("Hozir: 79.0 kg")
        click("+250"); waitText("250 / 2350 ml"); click("+500"); waitText("750 / 2350 ml"); click("-250"); waitText("500 / 2350 ml")
        type("Qo'lda (bugun jami)", "5000"); click("Saqlash"); waitText("5000 qadam"); waitText("3.4 km")
        type("Mashq nomi", "Yugurish"); type("Daqiqa", "30"); click("Qo'shish"); waitText("Yugurish — 30 daq")
        tab("Bosh"); waitText("Me'yor: 1661 kkal") // vazn o'zgarishi me'yorni qayta hisobladi, mashq oshirmadi
        tab("Faoliyat"); waitText("Yugurish")
        rule.onAllNodesWithContentDescription("O'chirish").onLast().performScrollTo().performClick()
        rule.waitUntil(5000) { rule.onAllNodesWithText("Yugurish", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun historyWeekSummary() {
        runBlocking { Graph.dao.saveProfile(prof); Graph.dao.addMeal(Meal(0, today(), System.currentTimeMillis(), 0, "Osh", 300.0, 1000.0, 10.0, 10.0, 10.0)) }
        start()
        tab("Tarix"); waitText("Yozilgan kunlar: 1 / 7"); waitText("O'rtacha: 1000 kkal/kun (me'yor 1672)"); waitText("Me'yor doirasida: 1 kun")
        rule.onAllNodesWithContentDescription("Oldingi hafta")[0].performClick(); waitText("Yozilgan kunlar: 0 / 7")
    }

    @Test fun settingsKeyThemeRemindersProfileWipe() {
        start()
        tab("Sozlama"); waitText("Kalit kiritilmagan")
        type("API kalit", "AIzaUITEST")
        repeat(3) {
            if (rule.onAllNodesWithText("Kalit saqlangan", substring = true).fetchSemanticsNodes().isEmpty()) {
                click("Saqlash"); rule.waitForIdle(); Thread.sleep(700)
            }
        }
        waitText("Kalit saqlangan (shifrlangan holda).")
        assertEquals("AIzaUITEST", Graph.prefs.apiKey)
        click("Qorong'i"); rule.waitUntil(3000) { Graph.prefs.theme == 2 }
        rule.onAllNodes(isToggleable())[1].performScrollTo().performClick(); rule.waitUntil(3000) { Graph.prefs.remindFood }
        rule.onAllNodes(isToggleable())[0].performScrollTo().performClick(); rule.waitUntil(3000) { !Graph.prefs.walkNotify }
        rule.onNodeWithText("Zaxira nusxa").assertExists(); rule.onNodeWithText("Tiklash").assertExists()
        // profilni tahrirlash
        click("Profilni tahrirlash"); waitText("Xohlangan vazn")
        field("Xohlangan vazn (kg)").performTextClearance(); field("Xohlangan vazn (kg)").performTextInput("60")
        click("Saqlash"); waitText("→ 60.0 kg")
        // hammasini o'chirish
        click("Barcha ma'lumotlarni o'chirish")
        rule.onNode(hasText("O'chirish") and hasAnyAncestor(isDialog())).performClick()
        waitText("Yengil ilovasiga xush kelibsiz")
        assertNull(Graph.prefs.apiKey); assertNull(runBlocking { Graph.dao.profileOnce() })
    }

    @Test fun photoResultCardCorrectAndCancel() {
        Graph.prefs.apiKey = "K"
        FakeGemini(200, FakeGemini.wrap(FakeGemini.FOOD)).use { s ->
            s.use()
            start(photo = FakeGemini.jpeg(ctx).toString())
            waitText("Osh — 300 g"); waitText("540 kkal"); waitText("Kunlik me'yorning 32% i"); waitText("taxminiy")
            val m = runBlocking { Graph.dao.allMeals() }.single()
            click("Tuzatish"); waitText("Tuzatish")
            field("Nomi").performTextClearance(); field("Nomi").performTextInput("Osh (kichik)")
            rule.onNode(hasText("Saqlash") and hasAnyAncestor(isDialog())).performClick()
            waitText("Osh (kichik) — 300 g")
            assertEquals("Osh (kichik)", runBlocking { Graph.dao.allMeals() }.single().name)
            click("Bekor qilish")
            rule.waitUntil(5000) { runBlocking { Graph.dao.allMeals() }.isEmpty() }
            val pi = android.app.PendingIntent.getBroadcast(ctx, 10_000 + m.id.toInt(),
                Intent(ctx, AlarmReceiver::class.java).setAction(Notify.ACT).putExtra("kind", 9).putExtra("idx", 0),
                android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE)
            var gone = pi == null
            repeat(30) { if (!gone) { Thread.sleep(100); gone = android.app.PendingIntent.getBroadcast(ctx, 10_000 + m.id.toInt(), Intent(ctx, AlarmReceiver::class.java).setAction(Notify.ACT).putExtra("kind", 9).putExtra("idx", 0), android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE) == null } }
            assertTrue("bekor qilingach sayr eslatmasi o'chishi kerak", gone)
        }
    }

    @Test fun photoErrorsShownToUser() {
        Graph.prefs.apiKey = "K"
        FakeGemini(429, """{"error":{"message":"quota"}}""").use { s ->
            s.use(); start(photo = FakeGemini.jpeg(ctx).toString())
            waitText("Bepul limit tugadi")
            assertTrue(runBlocking { Graph.dao.allMeals() }.isEmpty())
        }
    }

    @Test fun photoNotFoodNotRecorded() {
        Graph.prefs.apiKey = "K"
        FakeGemini(200, FakeGemini.wrap("""{"is_food":false}""")).use { s ->
            s.use(); start(photo = FakeGemini.jpeg(ctx).toString())
            waitText("Suratda ovqat topilmadi"); assertTrue(runBlocking { Graph.dao.allMeals() }.isEmpty())
        }
    }
}

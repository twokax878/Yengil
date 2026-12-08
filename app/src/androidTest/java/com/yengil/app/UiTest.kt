package com.yengil.app

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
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
    private fun click(t: String) { rule.onNodeWithText(t).performScrollTo().performClick() }
    private fun d(t: String) { rule.onNodeWithText(t).performClick() }
    private fun w(t: String) { rule.onNodeWithTag(t).performClick() }
    private fun tag(t: String) { rule.onNodeWithTag(t).performScrollTo().performClick() }
    private fun dialogBtn(t: String) { rule.onNode(hasText(t) and hasAnyAncestor(isDialog())).performClick() }
    private fun slider(tag: String, v: Float) { rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.SetProgress) { it(v) } }
    private fun tab(t: String) { rule.onNode(hasText(t, substring = false) and hasClickAction()).performClick() }

    @Test fun onboardingWizardComputesNorm() {
        start(null)
        waitText("Tanishamiz")
        rule.onNodeWithTag("next").assertIsNotEnabled()
        rule.onNodeWithTag("name").performTextInput("Test")
        rule.onNodeWithTag("next").assertIsEnabled().performClick()
        waitText("Tana o'lchamlari")
        slider("age", 30f); slider("height", 165f); slider("weight", 80f); slider("goal", 65f)
        waitText("TMI 29.4")
        w("next"); waitText("Qanchalik faolsiz?"); w("act1"); w("next")
        waitText("Salomatlik"); waitText("1672"); waitText("−20%")
        w("start")
        waitText("Salom, Test"); waitText("1672")
        assertEquals(80.0, runBlocking { Graph.dao.allWeights() }.single().kg, 0.0)
        val p = runBlocking { Graph.dao.profileOnce() }!!
        assertEquals(30, p.age); assertEquals(165.0, p.heightCm, 0.0); assertEquals(65.0, p.goalKg, 0.0)
    }

    @Test fun noDeficitWarningForDiabetes() {
        start(prof.copy(diabetes = true))
        waitText("Vazn saqlash rejimi"); waitText("shifokor bilan maslahatlashing"); waitText("2090")
    }

    @Test fun homeShowsNormAndButtons() {
        start()
        waitText("1672"); rule.onNodeWithTag("camera").assertIsEnabled(); rule.onNodeWithTag("gallery").assertIsEnabled()
        waitText("Nima yesam?"); waitText("🎯 1672 kkal"); waitText("🔥 1 kun"); waitText("1 kun ketma-ket")
        tag("water250"); waitText("250 / 2400 ml")
    }

    @Test fun diaryAddEditDeleteFavorites() {
        start()
        tab("Ovqat"); waitText("0 / 1672")
        tag("add0")
        waitText("ovqat qo'shish"); field("Qidirish").performTextInput("Osh")
        rule.onNodeWithText("Osh (palov)", substring = true).performClick()
        d("Qo'shish")
        waitText("570 / 1672"); waitText("Osh (palov)")
        rule.onNodeWithText("Osh (palov)", substring = true).performClick()
        waitText("Tuzatish"); field("Kaloriya (kkal)").performTextClearance(); field("Kaloriya (kkal)").performTextInput("500")
        dialogBtn("Saqlash")
        waitText("500 / 1672")
        rule.onAllNodesWithContentDescription("O'chirish")[0].performScrollTo().performClick()
        waitText("0 / 1672")
        tag("add1")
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
        assertEquals(1, runBlocking { Graph.dao.allMeals() }.single().type)
    }

    @Test fun activityWeightWaterStepsWorkouts() {
        start()
        tab("Faollik"); waitText("80.0 kg")
        slider("wSlider", 79f); tag("wSave"); waitText("79.0 kg")
        tag("w250"); waitText("250 / 2350 ml"); tag("w500"); waitText("750 / 2350 ml"); tag("w-250"); waitText("500 / 2350 ml")
        tag("stepsEdit"); rule.onNodeWithTag("stepsField").performTextInput("5000"); rule.onNodeWithTag("stepsOk").performClick()
        waitText("5000"); waitText("3.4 km")
        tag("addWork"); rule.onNodeWithTag("chip_Yugurish").performClick(); slider("wmin", 30f); rule.onNodeWithTag("workOk").performClick()
        waitText("Yugurish"); waitText("30 daq")
        tab("Bosh"); waitText("1661") // vazn o'zgarishi me'yorni qayta hisobladi, mashq oshirmadi
        tab("Faollik"); waitText("Yugurish")
        rule.onAllNodesWithContentDescription("O'chirish").onLast().performScrollTo().performClick()
        rule.waitUntil(5000) { rule.onAllNodesWithText("Yugurish", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun historyWeekSummary() {
        runBlocking { Graph.dao.saveProfile(prof); Graph.dao.addMeal(Meal(0, today(), System.currentTimeMillis(), 0, "Osh", 300.0, 1000.0, 10.0, 10.0, 10.0)) }
        start()
        tab("Hafta"); waitText("o'rtacha kkal"); waitText("1000"); waitText("1/1")
        rule.onNodeWithTag("prevWeek").performClick(); waitText("0/0")
    }

    @Test fun settingsKeyThemeRemindersProfileWipe() {
        start()
        tab("Profil"); waitText("Kalit yo'q")
        rule.onNodeWithTag("apiField").performScrollTo().performTextInput("AIzaUITEST"); tag("keySave")
        waitText("✓ Kalit saqlangan")
        assertEquals("AIzaUITEST", Graph.prefs.apiKey)
        click("Qorong'i"); rule.waitUntil(3000) { Graph.prefs.theme == 2 }
        rule.onAllNodes(isToggleable())[1].performScrollTo().performClick(); rule.waitUntil(3000) { Graph.prefs.remindFood }
        rule.onAllNodes(isToggleable())[0].performScrollTo().performClick(); rule.waitUntil(3000) { !Graph.prefs.walkNotify }
        rule.onNodeWithText("Zaxira").assertExists(); rule.onNodeWithText("Tiklash").assertExists()
        tag("editProfile"); waitText("Tanishamiz"); w("next"); waitText("Tana o'lchamlari")
        slider("goal", 60f); w("next"); w("next"); waitText("Salomatlik"); w("start")
        waitText("→ 60.0 kg")
        tag("wipe"); w("wipeOk")
        waitText("Tanishamiz")
        assertNull(Graph.prefs.apiKey); assertNull(runBlocking { Graph.dao.profileOnce() })
    }

    @Test fun photoResultCardCorrectAndCancel() {
        Graph.prefs.apiKey = "K"
        FakeGemini(200, FakeGemini.wrap(FakeGemini.FOOD)).use { s ->
            s.use()
            start(photo = FakeGemini.jpeg(ctx).toString())
            waitText("300 g"); waitText("540 kkal"); waitText("32%"); waitText("taxminiy")
            val m = runBlocking { Graph.dao.allMeals() }.single()
            click("Tuzatish"); waitText("Tuzatish")
            field("Nomi").performTextClearance(); field("Nomi").performTextInput("Osh (kichik)")
            dialogBtn("Saqlash")
            waitText("Osh (kichik)")
            assertEquals("Osh (kichik)", runBlocking { Graph.dao.allMeals() }.single().name)
            click("Bekor qilish")
            rule.waitUntil(5000) { runBlocking { Graph.dao.allMeals() }.isEmpty() }
            fun pi() = android.app.PendingIntent.getBroadcast(ctx, 10_000 + m.id.toInt(),
                Intent(ctx, AlarmReceiver::class.java).setAction(Notify.ACT).putExtra("kind", 9).putExtra("idx", 0),
                android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE)
            var gone = pi() == null
            repeat(30) { if (!gone) { Thread.sleep(100); gone = pi() == null } }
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

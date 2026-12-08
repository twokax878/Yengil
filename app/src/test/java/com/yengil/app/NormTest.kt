package com.yengil.app

import org.junit.Assert.*
import org.junit.Test

class NormTest {
    private fun base(male: Boolean = false) = NormInput(male, 30, 165.0, 80.0, 65.0, 1)

    @Test fun mifflin() {
        // 10*80 + 6.25*165 - 5*30 - 161 = 1520.25
        assertEquals(1520.25, Norm.bmr(base()), 0.01)
    }
    @Test fun deficit20ForOverweight() {
        val r = Norm.calc(base()) // BMI 29.4 -> 20%
        assertEquals(20, r.deficitPercent)
        assertEquals((1520.25 * 1.375 * 0.8).toInt(), r.kcal) // 1672
    }
    @Test fun deficit15ForNormalBmi() {
        val r = Norm.calc(NormInput(false, 30, 165.0, 62.0, 58.0, 1)) // BMI 22.8
        assertEquals(15, r.deficitPercent)
    }
    @Test fun floorFemale1200() {
        val r = Norm.calc(NormInput(false, 50, 150.0, 60.0, 50.0, 0))
        assertTrue(r.kcal >= 1200)
    }
    @Test fun floorMale1500() {
        val r = Norm.calc(NormInput(true, 60, 165.0, 70.0, 60.0, 0)) // tdee ~1.9k*0.85 ~1.6k? ensure >=1500
        assertTrue(r.kcal >= 1500)
    }
    @Test fun neverAboveMaintenance() {
        val r = Norm.calc(NormInput(false, 70, 145.0, 45.0, 40.0, 0))
        assertTrue(r.kcal <= Math.round(r.tdee).toInt())
    }
    @Test fun noDeficitUnder18() {
        val r = Norm.calc(base().copy(age = 17)); assertEquals(0, r.deficitPercent); assertTrue(r.noDeficitReasons.isNotEmpty())
        assertEquals(Math.round(r.tdee).toInt(), r.kcal)
    }
    @Test fun noDeficitLowBmi() {
        assertEquals(0, Norm.calc(NormInput(false, 30, 170.0, 50.0, 45.0, 1)).deficitPercent)
    }
    @Test fun noDeficitLowGoalBmi() {
        assertEquals(0, Norm.calc(NormInput(false, 30, 170.0, 70.0, 50.0, 1)).deficitPercent) // goal BMI 17.3
    }
    @Test fun noDeficitPregnantBreastfeedingDiabetes() {
        assertEquals(0, Norm.calc(base().copy(pregnant = true)).deficitPercent)
        assertEquals(0, Norm.calc(base().copy(breastfeeding = true)).deficitPercent)
        assertEquals(0, Norm.calc(base().copy(diabetes = true)).deficitPercent)
    }
    @Test fun noDeficitWhenGoalNotLower() {
        assertEquals(0, Norm.calc(base().copy(goalKg = 80.0)).deficitPercent)
    }
    @Test fun maleFormula() {
        assertEquals(10 * 90 + 6.25 * 180 - 5 * 40 + 5.0, Norm.bmr(NormInput(true, 40, 180.0, 90.0, 80.0, 2)), 0.01)
    }
    @Test fun macrosAddUp() {
        val r = Norm.calc(base())
        assertEquals(r.kcal.toDouble(), (r.protein * 4 + r.fat * 9 + r.carbs * 4).toDouble(), 15.0)
    }
    @Test fun steps() {
        assertEquals(0.6847, Norm.walkDistanceKm(1000, 165.0), 0.001)
        assertEquals(27, Norm.walkKcal(1000, 165.0, 80.0))
    }
}

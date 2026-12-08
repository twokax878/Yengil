package com.yengil.app

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

val ACTIVITY_MULT = doubleArrayOf(1.2, 1.375, 1.55, 1.725)
val ACTIVITY_NAMES = listOf(
    "Kam harakat (o'tirib ishlash)",
    "Yengil (haftada 1–3 mashq)",
    "O'rtacha (haftada 3–5 mashq)",
    "Yuqori (haftada 6–7 mashq)"
)

data class NormInput(
    val male: Boolean, val age: Int, val heightCm: Double, val weightKg: Double,
    val goalKg: Double, val activity: Int,
    val pregnant: Boolean = false, val breastfeeding: Boolean = false, val diabetes: Boolean = false
)

data class NormResult(
    val bmr: Double, val tdee: Double, val kcal: Int,
    val protein: Int, val fat: Int, val carbs: Int,
    val deficitPercent: Int, val noDeficitReasons: List<String>
) { val deficitApplied get() = deficitPercent > 0 }

object Norm {
    fun bmi(kg: Double, cm: Double): Double = if (cm <= 0) 0.0 else kg / ((cm / 100) * (cm / 100))

    fun bmr(i: NormInput): Double =
        10 * i.weightKg + 6.25 * i.heightCm - 5 * i.age + (if (i.male) 5 else -161)

    fun calc(i: NormInput): NormResult {
        val bmr = bmr(i)
        val tdee = bmr * ACTIVITY_MULT[i.activity.coerceIn(0, 3)]
        val bmi = bmi(i.weightKg, i.heightCm)
        val goalBmi = bmi(i.goalKg, i.heightCm)
        val reasons = mutableListOf<String>()
        if (i.age < 18) reasons += "18 yoshgacha vazn tushirish uchun kaloriya kamaytirilmaydi."
        if (bmi < 18.5) reasons += "Tana massasi indeksi (TMI) 18,5 dan past."
        if (goalBmi < 18.5) reasons += "Xohlangan vazn TMI si 18,5 dan past bo'lib qoladi."
        if (i.pregnant) reasons += "Homiladorlik davrida kaloriya kamaytirilmaydi."
        if (i.breastfeeding) reasons += "Emizish davrida kaloriya kamaytirilmaydi."
        if (i.diabetes) reasons += "Diabetda ovqatlanishni faqat shifokor bilan belgilang."
        val wantsLoss = i.goalKg < i.weightKg
        val pct = when {
            reasons.isNotEmpty() || !wantsLoss -> 0
            bmi >= 25 -> 20
            else -> 15
        }
        val floor = if (i.male) 1500.0 else 1200.0
        val kcal = if (pct == 0) tdee else max(tdee * (1 - pct / 100.0), min(floor, tdee))
        val k = kcal.roundToInt()
        // Oqsil 1.6 g/kg (lekin kaloriyaning 30% idan oshmasin), yog' 30%, qolgani uglevod
        val protein = min(i.weightKg * 1.6, k * 0.30 / 4).roundToInt()
        val fat = (k * 0.30 / 9).roundToInt()
        val carbs = max(0.0, (k - protein * 4 - fat * 9) / 4.0).roundToInt()
        return NormResult(bmr, tdee, k, protein, fat, carbs, pct, reasons)
    }

    fun walkDistanceKm(steps: Int, heightCm: Double): Double = steps * heightCm * 0.415 / 100_000.0
    fun walkKcal(steps: Int, heightCm: Double, weightKg: Double): Int =
        (walkDistanceKm(steps, heightCm) * weightKg * 0.5).roundToInt()
}

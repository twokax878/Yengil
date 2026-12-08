package com.yengil.app

object Tips {
    val advice = listOf(
        "Har ovqatdan oldin bir stakan suv iching — to'yinish tezroq keladi.",
        "Sekin ovqatlaning: to'yganingizni sezish uchun miyaga taxminan 20 daqiqa kerak.",
        "Har ovqatda oqsil bo'lsin: tuxum, tovuq, baliq, tvorog yoki qatiq.",
        "Kichikroq likopchadan foydalaning — porsiya o'z-o'zidan kamayadi.",
        "Shirin ichimliklar o'rniga suv yoki shakarsiz choy iching.",
        "Haftasiga 0,3–0,7 kg ga kamayish xavfsiz va barqaror tezlik hisoblanadi.",
        "Kuniga 7–9 soat uxlang: uyqu yetishmasa ishtaha oshadi.",
        "Ovqatdan keyin 10–15 daqiqa sayr qilish kayfiyat va hazm uchun foydali.",
        "Sabzavotlarni likopchaning yarmini egallaydigan qiling.",
        "Qovurilgan o'rniga qaynatilgan, dimlangan yoki pechda pishirilgan taomni tanlang.",
        "Osh va non kabi to'yimli taomlarda porsiyani o'lchab oling — 1 oshxona kosasi taxminan 250–300 g.",
        "Och qoringa do'konga bormang — keraksiz xaridlar kamayadi.",
        "Vazningizni haftasiga 1–2 marta, bir xil vaqtda (ertalab) tortib ko'ring.",
        "Bir kunlik oshib ketish muammo emas — keyingi ovqatda odatiy rejimga qayting.",
        "Mevani sharbat o'rniga butunligicha yeng — tolasi to'yintiradi.",
        "Kunlik qadamlaringizni asta-sekin oshiring: har hafta +1000 qadam."
    )
    fun adviceFor(i: Int) = advice[((i % advice.size) + advice.size) % advice.size]

    private val skip = listOf("Shakar", "moyi", "Sariyog'", "Kola", "Sharbat", "choy", "Asal", "Shokolad", "Pechenye", "Halva", "Chak-chak", "fri")

    /** Qolgan kaloriyaga mos, oqsilga boy taomlar (offlayn). */
    fun suggest(remainKcal: Double): List<Pair<Food, Int>> {
        if (remainKcal < 60) return emptyList()
        val maxK = minOf(remainKcal, 600.0)
        return FoodDb.all.filter { f -> skip.none { f.name.contains(it, true) } }
            .map { it to it.kcal * it.grams / 100.0 }
            .filter { it.second in 50.0..maxK }
            .sortedByDescending { (f, _) -> f.p / f.kcal.coerceAtLeast(1.0) }
            .take(5).map { (f, k) -> f to Math.round(k).toInt() }
    }
}

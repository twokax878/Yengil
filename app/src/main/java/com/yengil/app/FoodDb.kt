package com.yengil.app

/** 100 g uchun taxminiy qiymatlar. */
data class Food(val name: String, val kcal: Double, val p: Double, val f: Double, val c: Double, val grams: Double, val uz: Boolean = false)

object FoodDb {
    private fun f(n: String, k: Int, p: Double, fa: Double, c: Double, g: Int, uz: Boolean = false) =
        Food(n, k.toDouble(), p, fa, c, g.toDouble(), uz)

    val all: List<Food> = listOf(
        // O'zbek taomlari
        f("Osh (palov)", 190, 5.0, 8.5, 24.0, 300, true),
        f("Lag'mon", 110, 5.5, 3.5, 14.0, 400, true),
        f("Manti", 210, 9.0, 10.0, 21.0, 200, true),
        f("Somsa (go'shtli)", 290, 8.0, 17.0, 26.0, 120, true),
        f("Chuchvara", 180, 8.0, 7.0, 21.0, 250, true),
        f("Sho'rva", 65, 4.5, 3.5, 4.0, 350, true),
        f("Mastava", 80, 3.5, 3.0, 10.0, 350, true),
        f("Moshxo'rda", 85, 4.0, 3.0, 11.0, 350, true),
        f("Norin", 220, 12.0, 12.0, 17.0, 250, true),
        f("Dimlama", 95, 5.0, 5.0, 8.0, 350, true),
        f("Qozon kabob", 260, 17.0, 19.0, 6.0, 250, true),
        f("Shashlik (qo'y go'shti)", 230, 20.0, 16.0, 0.5, 150, true),
        f("Tandir go'sht", 250, 22.0, 17.0, 0.0, 150, true),
        f("Do'lma", 130, 6.5, 6.0, 12.0, 250, true),
        f("Jizzali-byz", 230, 13.0, 18.0, 4.0, 200, true),
        f("Xonim", 170, 6.5, 6.0, 22.0, 250, true),
        f("Beshbarmoq", 200, 10.0, 8.0, 21.0, 350, true),
        f("Mampar", 90, 4.5, 3.5, 11.0, 350, true),
        f("Non (tandir noni)", 270, 8.0, 1.5, 54.0, 100, true),
        f("Patir", 330, 7.5, 12.0, 47.0, 100, true),
        f("Qatiq", 60, 3.0, 3.2, 4.0, 200, true),
        f("Suzma", 160, 9.0, 11.0, 5.0, 60, true),
        f("Halva", 520, 12.0, 30.0, 50.0, 40, true),
        f("Chak-chak", 450, 6.0, 20.0, 60.0, 50, true),
        f("Yashil choy (shakarsiz)", 1, 0.0, 0.0, 0.0, 200, true),
        f("Qora choy (shakarli, 2 qand)", 30, 0.0, 0.0, 7.5, 200, true),
        f("Mayiz", 300, 2.5, 0.5, 70.0, 30, true),
        f("Yong'oq (grek)", 650, 15.0, 65.0, 7.0, 30, true),
        f("Pista", 560, 20.0, 45.0, 17.0, 30, true),
        f("Qovun", 35, 0.6, 0.1, 8.0, 250, true),
        f("Tarvuz", 30, 0.6, 0.2, 7.5, 300, true),
        f("Uzum", 70, 0.7, 0.2, 17.0, 150, true),
        f("O'rik", 48, 1.4, 0.4, 11.0, 100, true),
        f("Anor", 83, 1.7, 1.2, 19.0, 150, true),
        // Oddiy mahsulotlar
        f("Guruch (pishirilgan)", 130, 2.7, 0.3, 28.0, 150),
        f("Grechka (pishirilgan)", 110, 4.2, 1.1, 21.0, 150),
        f("Makaron (pishirilgan)", 160, 5.5, 0.9, 31.0, 180),
        f("Jo'xori bo'tqasi (suvda)", 70, 2.5, 1.5, 12.0, 250),
        f("Kartoshka (qaynatilgan)", 82, 2.0, 0.4, 17.0, 200),
        f("Kartoshka fri", 310, 3.8, 15.0, 41.0, 100),
        f("Oq non", 265, 8.0, 3.0, 50.0, 40),
        f("Qora non", 210, 6.5, 1.2, 42.0, 40),
        f("Tovuq ko'kragi (pishirilgan)", 165, 31.0, 3.6, 0.0, 120),
        f("Tovuq (qovurilgan)", 240, 25.0, 15.0, 5.0, 120),
        f("Mol go'shti (qaynatilgan)", 220, 27.0, 12.0, 0.0, 120),
        f("Baliq (pishirilgan)", 140, 22.0, 5.0, 0.0, 150),
        f("Tuxum (qaynatilgan)", 155, 13.0, 11.0, 1.1, 50),
        f("Tuxum (qovurilgan)", 196, 13.6, 15.0, 0.8, 60),
        f("Sut (2.5%)", 52, 2.9, 2.5, 4.7, 200),
        f("Kefir", 50, 3.0, 2.5, 4.0, 200),
        f("Tvorog (past yog'li)", 105, 18.0, 2.0, 3.0, 150),
        f("Pishloq", 350, 24.0, 27.0, 1.0, 30),
        f("Sariyog'", 720, 0.6, 80.0, 0.7, 10),
        f("O'simlik moyi", 900, 0.0, 100.0, 0.0, 10),
        f("Olma", 52, 0.3, 0.2, 14.0, 150),
        f("Banan", 89, 1.1, 0.3, 23.0, 120),
        f("Apelsin", 47, 0.9, 0.1, 12.0, 150),
        f("Nok", 57, 0.4, 0.1, 15.0, 150),
        f("Pomidor", 18, 0.9, 0.2, 3.9, 100),
        f("Bodring", 15, 0.7, 0.1, 3.6, 100),
        f("Sabzi", 41, 0.9, 0.2, 10.0, 80),
        f("Karam", 28, 1.8, 0.1, 6.0, 100),
        f("Salat (sabzavotli, moysiz)", 25, 1.0, 0.2, 5.0, 150),
        f("Shokolad (sutli)", 535, 7.0, 30.0, 59.0, 25),
        f("Pechenye", 450, 6.5, 18.0, 66.0, 30),
        f("Shakar", 400, 0.0, 0.0, 100.0, 10),
        f("Asal", 304, 0.3, 0.0, 82.0, 20),
        f("Kola / gazlangan ichimlik", 42, 0.0, 0.0, 10.6, 330),
        f("Sharbat (mevali)", 46, 0.5, 0.1, 11.0, 200),
        f("Gamburger", 250, 13.0, 12.0, 23.0, 200),
        f("Pitsa", 266, 11.0, 10.0, 33.0, 150)
    )

    fun search(q: String): List<Food> {
        val s = q.trim().lowercase().replace('’', '\'').replace('`', '\'')
        if (s.isEmpty()) return all
        return all.filter { it.name.lowercase().contains(s) }
    }
}

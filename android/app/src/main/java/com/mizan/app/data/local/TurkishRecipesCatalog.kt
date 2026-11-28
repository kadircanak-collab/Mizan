package com.mizan.app.data.local

import com.mizan.app.domain.model.NutritionTotals

/**
 * Built-in Turkish composite dish & home-cooked recipe catalog for standalone on-device parsing.
 * Mirrors backend/app/data/turkish_recipes.py so physical phones recognize "1 tabak etli kuru fasulye"
 * and 35+ popular Turkish dishes instantly with full macros & 8 key micronutrients, even offline.
 */
data class RecipeIngredientSpec(
    val name: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val iconKey: String,
    val per100g: NutritionTotals,
)

data class TurkishRecipeSpec(
    val nameTr: String,
    val aliases: List<String>,
    val iconKey: String,
    val defaultUnit: String,
    val unitMultipliers: Map<String, Double>,
    val ingredients: List<RecipeIngredientSpec>,
)

object TurkishRecipesCatalog {

    // Shared per-100g nutritional profiles (USDA / TürKomp)
    private val N_KURU_FASULYE = NutritionTotals(139.0, 9.7, 25.1, 0.5, 6.3, 0.4, 2.0, 90.0, 3.7, 0.0, 0.0, 0.0)
    private val N_NOHUT = NutritionTotals(164.0, 8.9, 27.4, 2.6, 7.6, 4.8, 7.0, 49.0, 2.89, 1.3, 0.0, 0.0)
    private val N_BARBUNYA = NutritionTotals(143.0, 9.0, 26.2, 0.6, 9.0, 0.3, 2.0, 46.0, 2.09, 0.8, 0.0, 0.0)
    private val N_DANA_KUSBASI = NutritionTotals(215.0, 26.0, 0.0, 12.0, 0.0, 0.0, 68.0, 14.0, 2.6, 0.0, 0.1, 2.4)
    private val N_DANA_KIYMA = NutritionTotals(254.0, 26.1, 0.0, 15.8, 0.0, 0.0, 75.0, 18.0, 2.5, 0.0, 0.1, 2.6)
    private val N_TAVUK_GOGSU = NutritionTotals(165.0, 31.0, 0.0, 3.6, 0.0, 0.0, 74.0, 15.0, 1.04, 0.0, 0.1, 0.34)
    private val N_DONER_ET = NutritionTotals(248.0, 24.5, 1.2, 16.0, 0.0, 0.3, 540.0, 16.0, 2.5, 0.0, 0.2, 2.5)
    private val N_KOFTE = NutritionTotals(245.0, 18.5, 7.2, 15.6, 0.6, 0.8, 490.0, 24.0, 2.1, 1.2, 0.1, 1.9)
    private val N_ZEYTINYAGI = NutritionTotals(884.0, 0.0, 0.0, 100.0, 0.0, 0.0, 2.0, 1.0, 0.56, 0.0, 0.0, 0.0)
    private val N_TEREYAGI = NutritionTotals(717.0, 0.9, 0.1, 81.1, 0.0, 0.1, 11.0, 24.0, 0.02, 0.0, 1.5, 0.17)
    private val N_SALCA = NutritionTotals(82.0, 4.3, 18.9, 0.5, 4.1, 12.2, 790.0, 36.0, 3.0, 21.9, 0.0, 0.0)
    private val N_SOGAN = NutritionTotals(40.0, 1.1, 9.3, 0.1, 1.7, 4.2, 4.0, 23.0, 0.21, 7.4, 0.0, 0.0)
    private val N_DOMATES = NutritionTotals(18.0, 0.9, 3.9, 0.2, 1.2, 2.6, 5.0, 10.0, 0.27, 13.7, 0.0, 0.0)
    private val N_BIBER = NutritionTotals(20.0, 0.9, 4.6, 0.2, 1.7, 2.4, 3.0, 10.0, 0.34, 80.4, 0.0, 0.0)
    private val N_PATLICAN = NutritionTotals(25.0, 1.0, 5.9, 0.2, 3.0, 3.5, 2.0, 9.0, 0.23, 2.2, 0.0, 0.0)
    private val N_TAZE_FASULYE = NutritionTotals(31.0, 1.8, 7.0, 0.2, 2.7, 3.3, 6.0, 37.0, 1.03, 12.2, 0.0, 0.0)
    private val N_ISPANAK = NutritionTotals(23.0, 2.9, 3.6, 0.4, 2.2, 0.4, 79.0, 99.0, 2.71, 28.1, 0.0, 0.0)
    private val N_BEZELYE = NutritionTotals(81.0, 5.4, 14.5, 0.4, 5.7, 5.7, 5.0, 25.0, 1.47, 40.0, 0.0, 0.0)
    private val N_KABAK = NutritionTotals(17.0, 1.2, 3.1, 0.3, 1.0, 2.5, 8.0, 16.0, 0.37, 17.9, 0.0, 0.0)
    private val N_HAVUC = NutritionTotals(41.0, 0.9, 9.6, 0.2, 2.8, 4.7, 69.0, 33.0, 0.3, 5.9, 0.0, 0.0)
    private val N_PATATES = NutritionTotals(87.0, 1.9, 20.1, 0.1, 1.8, 0.9, 5.0, 5.0, 0.31, 13.0, 0.0, 0.0)
    private val N_SALATALIK = NutritionTotals(15.0, 0.7, 3.6, 0.1, 0.5, 1.7, 2.0, 16.0, 0.28, 2.8, 0.0, 0.0)
    private val N_ASMA_YAPRAGI = NutritionTotals(93.0, 5.6, 17.3, 2.1, 11.0, 6.3, 9.0, 363.0, 2.63, 11.1, 0.0, 0.0)
    private val N_PIRINC_PILAV = NutritionTotals(130.0, 2.7, 28.2, 0.3, 0.4, 0.1, 1.0, 10.0, 0.2, 0.0, 0.0, 0.0)
    private val N_BULGUR_PILAV = NutritionTotals(118.0, 3.8, 22.4, 1.6, 4.5, 0.4, 180.0, 14.0, 1.0, 1.5, 0.0, 0.0)
    private val N_MAKARNA = NutritionTotals(157.0, 5.8, 30.9, 0.9, 1.8, 0.6, 1.0, 7.0, 1.28, 0.0, 0.0, 0.0)
    private val N_YUFKA = NutritionTotals(275.0, 8.5, 56.0, 1.6, 2.4, 1.2, 490.0, 20.0, 1.4, 0.0, 0.0, 0.0)
    private val N_HAMUR_MANTI = NutritionTotals(260.0, 8.2, 52.0, 1.8, 2.2, 1.0, 320.0, 18.0, 1.5, 0.0, 0.0, 0.0)
    private val N_PIDE_HAMURU = NutritionTotals(268.0, 8.4, 54.5, 1.5, 2.3, 2.0, 510.0, 22.0, 1.3, 0.0, 0.0, 0.0)
    private val N_YOGURT = NutritionTotals(61.0, 3.5, 4.7, 3.3, 0.0, 4.7, 46.0, 121.0, 0.05, 0.5, 0.1, 0.37)
    private val N_SUT = NutritionTotals(50.0, 3.3, 4.8, 1.8, 0.0, 4.8, 44.0, 120.0, 0.03, 0.0, 1.1, 0.45)
    private val N_BEYAZ_PEYNIR = NutritionTotals(264.0, 14.2, 4.1, 21.3, 0.0, 4.1, 917.0, 493.0, 0.65, 0.0, 0.4, 1.69)
    private val N_YUMURTA = NutritionTotals(143.0, 12.6, 0.7, 9.5, 0.0, 0.4, 142.0, 56.0, 1.75, 0.0, 2.0, 0.89)
    private val N_SUCUK = NutritionTotals(332.0, 19.6, 1.6, 27.6, 0.0, 0.4, 1250.0, 18.0, 2.1, 0.0, 0.3, 1.8)
    private val N_MERCIMEK_CORBA = NutritionTotals(64.0, 3.4, 9.2, 1.5, 2.2, 0.9, 280.0, 18.0, 1.25, 2.1, 0.0, 0.0)
    private val N_TARHANA = NutritionTotals(355.0, 13.5, 64.0, 4.5, 4.8, 4.5, 1150.0, 95.0, 2.2, 8.0, 0.1, 0.3)
    private val N_SEKER = NutritionTotals(387.0, 0.0, 100.0, 0.0, 0.0, 100.0, 1.0, 1.0, 0.05, 0.0, 0.0, 0.0)
    private val N_FISTIK = NutritionTotals(560.0, 20.2, 27.2, 45.3, 10.6, 7.7, 1.0, 105.0, 3.92, 5.6, 0.0, 0.0)
    private val N_KISIR_BULGUR = NutritionTotals(140.0, 4.8, 29.0, 0.5, 5.2, 0.4, 8.0, 14.0, 1.1, 0.0, 0.0, 0.0)

    private val PLATE_MULT = mapOf(
        "tabak" to 1.0,
        "çukur tabak" to 1.0,
        "orta tabak" to 1.0,
        "porsiyon" to 1.0,
        "küçük tabak" to 0.72,
        "büyük tabak" to 1.32,
        "kase" to 0.85,
        "kepçe" to 0.45,
        "adet" to 1.0,
        "dilim" to 1.0,
    )

    private val BOWL_MULT = mapOf(
        "kase" to 1.0,
        "tabak" to 1.1,
        "çukur tabak" to 1.1,
        "porsiyon" to 1.0,
        "küçük tabak" to 0.8,
        "büyük tabak" to 1.35,
        "kepçe" to 0.5,
        "su bardağı" to 0.85,
    )

    private val PIECE_MULT = mapOf(
        "adet" to 1.0,
        "porsiyon" to 1.0,
        "tabak" to 1.0,
        "dilim" to 1.0,
    )

    val recipes: List<TurkishRecipeSpec> = listOf(
        // 1. Bakliyat & Tencere Yemekleri
        TurkishRecipeSpec(
            nameTr = "Etli Kuru Fasulye",
            aliases = listOf(
                "etli kuru fasulye", "etli kuru fasulyeli yemek", "etli kuru fasulye yemegi",
                "kuru fasulyeli etli yemek", "etli fasulye", "etli fasulye yemegi",
                "kuru fasulye etli", "kuru fasulyeli yemek", "kuru fasulye yemegi", "kuru fasulye",
            ),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Kuru Fasulye (Haşlanmış)", 150.0, "g", 150.0, "ic_food_bread", N_KURU_FASULYE),
                RecipeIngredientSpec("Dana Kuşbaşı", 60.0, "g", 60.0, "ic_food_meat", N_DANA_KUSBASI),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 18.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Zeytinyağlı Kuru Fasulye",
            aliases = listOf("zeytinyagli kuru fasulye", "etsiz kuru fasulye", "sade kuru fasulye"),
            iconKey = "ic_food_bread",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Kuru Fasulye (Haşlanmış)", 180.0, "g", 180.0, "ic_food_bread", N_KURU_FASULYE),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 18.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Etli Nohut Yemeği",
            aliases = listOf("etli nohut", "etli nohut yemegi", "nohutlu etli yemek", "nohut yemegi", "etli nohutlu yemek", "nohut"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Nohut (Haşlanmış)", 150.0, "g", 150.0, "ic_food_bread", N_NOHUT),
                RecipeIngredientSpec("Dana Kuşbaşı", 55.0, "g", 55.0, "ic_food_meat", N_DANA_KUSBASI),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Kuru Soğan", 30.0, "g", 30.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Barbunya Pilaki",
            aliases = listOf("barbunya pilaki", "zeytinyagli barbunya", "barbunya yemegi", "barbunya"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Barbunya (Haşlanmış)", 150.0, "g", 150.0, "ic_food_bread", N_BARBUNYA),
                RecipeIngredientSpec("Havuç", 35.0, "g", 35.0, "ic_food_vegetable", N_HAVUC),
                RecipeIngredientSpec("Patates", 35.0, "g", 35.0, "ic_food_vegetable", N_PATATES),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates", 40.0, "g", 40.0, "ic_food_vegetable", N_DOMATES),
            ),
        ),

        // 2. Sebze & Kıymalı Ev Yemekleri
        TurkishRecipeSpec(
            nameTr = "Karnıyarık",
            aliases = listOf("karniyarik", "karniyarik yemegi", "kiymali karniyarik"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Patlıcan", 140.0, "g", 140.0, "ic_food_vegetable", N_PATLICAN),
                RecipeIngredientSpec("Dana Kıyma", 75.0, "g", 75.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Sıvı Yağ", 1.5, "yemek kaşığı", 20.0, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
                RecipeIngredientSpec("Yeşil Biber", 25.0, "g", 25.0, "ic_food_vegetable", N_BIBER),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "İmam Bayıldı",
            aliases = listOf("imam bayildi", "imambayildi", "zeytinyagli imam bayildi"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Patlıcan", 160.0, "g", 160.0, "ic_food_vegetable", N_PATLICAN),
                RecipeIngredientSpec("Kuru Soğan", 60.0, "g", 60.0, "ic_food_vegetable", N_SOGAN),
                RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Zeytinyağı", 1.5, "yemek kaşığı", 20.0, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Patlıcan Musakka",
            aliases = listOf("patlican musakka", "musakka", "kiymali musakka"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Patlıcan", 140.0, "g", 140.0, "ic_food_vegetable", N_PATLICAN),
                RecipeIngredientSpec("Dana Kıyma", 70.0, "g", 70.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Zeytinyağı", 1.5, "yemek kaşığı", 20.0, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Kuru Soğan", 30.0, "g", 30.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Zeytinyağlı Taze Fasulye",
            aliases = listOf("taze fasulye yemegi", "zeytinyagli taze fasulye", "taze fasulye"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Taze Fasulye", 170.0, "g", 170.0, "ic_food_vegetable", N_TAZE_FASULYE),
                RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Etli Taze Fasulye",
            aliases = listOf("etli taze fasulye", "etli taze fasulye yemegi"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Taze Fasulye", 150.0, "g", 150.0, "ic_food_vegetable", N_TAZE_FASULYE),
                RecipeIngredientSpec("Dana Kuşbaşı", 55.0, "g", 55.0, "ic_food_meat", N_DANA_KUSBASI),
                RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Kıymalı Ispanak Yemeği",
            aliases = listOf("kiymali ispanak", "ispanak yemegi", "etli ispanak", "kiymali ispanak yemegi"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Ispanak", 180.0, "g", 180.0, "ic_food_vegetable", N_ISPANAK),
                RecipeIngredientSpec("Dana Kıyma", 55.0, "g", 55.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Pirinç", 30.0, "g", 30.0, "ic_food_bread", N_PIRINC_PILAV),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Kuru Soğan", 30.0, "g", 30.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Etli Bezelye Yemeği",
            aliases = listOf("bezelye yemegi", "etli bezelye", "bezelye", "etli bezelye yemegi"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Bezelye", 110.0, "g", 110.0, "ic_food_vegetable", N_BEZELYE),
                RecipeIngredientSpec("Patates", 60.0, "g", 60.0, "ic_food_vegetable", N_PATATES),
                RecipeIngredientSpec("Havuç", 40.0, "g", 40.0, "ic_food_vegetable", N_HAVUC),
                RecipeIngredientSpec("Dana Kuşbaşı", 45.0, "g", 45.0, "ic_food_meat", N_DANA_KUSBASI),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Sebzeli Türlü",
            aliases = listOf("turlu", "sebzeli turlu", "etli turlu", "turlu yemegi"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Patlıcan", 65.0, "g", 65.0, "ic_food_vegetable", N_PATLICAN),
                RecipeIngredientSpec("Kabak", 65.0, "g", 65.0, "ic_food_vegetable", N_KABAK),
                RecipeIngredientSpec("Taze Fasulye", 55.0, "g", 55.0, "ic_food_vegetable", N_TAZE_FASULYE),
                RecipeIngredientSpec("Patates", 55.0, "g", 55.0, "ic_food_vegetable", N_PATATES),
                RecipeIngredientSpec("Dana Kuşbaşı", 45.0, "g", 45.0, "ic_food_meat", N_DANA_KUSBASI),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Patates Oturtma",
            aliases = listOf("patates oturtma", "kiymali patates", "kiymali patates yemegi", "patates yemegi"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Patates", 170.0, "g", 170.0, "ic_food_vegetable", N_PATATES),
                RecipeIngredientSpec("Dana Kıyma", 75.0, "g", 75.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Zeytinyağlı Yaprak Sarma",
            aliases = listOf("yaprak sarma", "zeytinyagli sarma", "sarma", "zeytinyagli yaprak sarma"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = mapOf("tabak" to 1.0, "porsiyon" to 1.0, "küçük tabak" to 0.7, "büyük tabak" to 1.35, "adet" to 0.16),
            ingredients = listOf(
                RecipeIngredientSpec("Asma Yaprağı", 45.0, "g", 45.0, "ic_food_vegetable", N_ASMA_YAPRAGI),
                RecipeIngredientSpec("Pirinç İç Harç", 110.0, "g", 110.0, "ic_food_bread", N_PIRINC_PILAV),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Kıymalı Biber Dolması",
            aliases = listOf("biber dolmasi", "biber dolma", "kiymali biber dolma", "dolma", "etli biber dolmasi"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "tabak",
            unitMultipliers = mapOf("tabak" to 1.0, "porsiyon" to 1.0, "adet" to 0.5, "küçük tabak" to 0.75, "büyük tabak" to 1.3),
            ingredients = listOf(
                RecipeIngredientSpec("Dolmalık Biber", 110.0, "g", 110.0, "ic_food_vegetable", N_BIBER),
                RecipeIngredientSpec("Dana Kıyma", 65.0, "g", 65.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Pirinç", 75.0, "g", 75.0, "ic_food_bread", N_PIRINC_PILAV),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),

        // 3. Et, Tavuk & Kebaplar
        TurkishRecipeSpec(
            nameTr = "Et Sote",
            aliases = listOf("et sote", "dana et sote", "sebzeli et sote", "coban kavurma"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Dana Kuşbaşı", 130.0, "g", 130.0, "ic_food_meat", N_DANA_KUSBASI),
                RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Yeşil Biber", 40.0, "g", 40.0, "ic_food_vegetable", N_BIBER),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Tavuk Sote",
            aliases = listOf("tavuk sote", "sebzeli tavuk sote", "tavuklu sote"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Tavuk Göğsü", 140.0, "g", 140.0, "ic_food_meat", N_TAVUK_GOGSU),
                RecipeIngredientSpec("Domates", 55.0, "g", 55.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Yeşil Biber", 45.0, "g", 45.0, "ic_food_vegetable", N_BIBER),
                RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_SOGAN),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "İzmir Köfte",
            aliases = listOf("izmir kofte", "izmir koftesi", "sulu kofte", "patatesli kofte"),
            iconKey = "ic_food_meat",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Izgara Köfte", 110.0, "g", 110.0, "ic_food_meat", N_KOFTE),
                RecipeIngredientSpec("Patates", 100.0, "g", 100.0, "ic_food_vegetable", N_PATATES),
                RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 18.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "İskender Kebap",
            aliases = listOf("iskender", "iskender kebap", "bursa iskender"),
            iconKey = "ic_food_meat",
            defaultUnit = "porsiyon",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Yaprak Döner", 140.0, "g", 140.0, "ic_food_meat", N_DONER_ET),
                RecipeIngredientSpec("Tırnak Pide", 100.0, "g", 100.0, "ic_food_bread", N_PIDE_HAMURU),
                RecipeIngredientSpec("Tereyağı", 1.5, "yemek kaşığı", 21.0, "ic_food_oil", N_TEREYAGI),
                RecipeIngredientSpec("Yoğurt", 80.0, "g", 80.0, "ic_food_dairy", N_YOGURT),
                RecipeIngredientSpec("Domates Sosu", 40.0, "g", 40.0, "ic_food_vegetable", N_SALCA),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Adana Kebap",
            aliases = listOf("adana kebap", "urfa kebap", "adana durum", "kebap"),
            iconKey = "ic_food_meat",
            defaultUnit = "porsiyon",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Kıyma Kebap", 150.0, "g", 150.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Lavaş / Pide", 70.0, "g", 70.0, "ic_food_bread", N_PIDE_HAMURU),
                RecipeIngredientSpec("Köz Domates & Biber", 60.0, "g", 60.0, "ic_food_vegetable", N_DOMATES),
            ),
        ),

        // 4. Hamur İşi, Pilav & Makarna
        TurkishRecipeSpec(
            nameTr = "Kayseri Mantısı",
            aliases = listOf("manti", "kayseri mantisi", "yogurtlu manti", "kiymali manti"),
            iconKey = "ic_food_bread",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Mantı Hamuru", 120.0, "g", 120.0, "ic_food_bread", N_HAMUR_MANTI),
                RecipeIngredientSpec("Dana Kıyma", 45.0, "g", 45.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Sarımsaklı Yoğurt", 90.0, "g", 90.0, "ic_food_dairy", N_YOGURT),
                RecipeIngredientSpec("Tereyağlı Salça Sosu", 12.0, "g", 12.0, "ic_food_oil", N_TEREYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Lahmacun",
            aliases = listOf("lahmacun", "acili lahmacun", "fındık lahmacun"),
            iconKey = "ic_food_bread",
            defaultUnit = "adet",
            unitMultipliers = PIECE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Lahmacun Hamuru", 90.0, "g", 90.0, "ic_food_bread", N_PIDE_HAMURU),
                RecipeIngredientSpec("Kıymalı Harç", 45.0, "g", 45.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Domates & Soğan", 35.0, "g", 35.0, "ic_food_vegetable", N_DOMATES),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Kıymalı Pide",
            aliases = listOf("kiymali pide", "karisik pide", "kusbasili pide", "pide"),
            iconKey = "ic_food_bread",
            defaultUnit = "porsiyon",
            unitMultipliers = PIECE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Pide Hamuru", 160.0, "g", 160.0, "ic_food_bread", N_PIDE_HAMURU),
                RecipeIngredientSpec("Dana Kıyma", 85.0, "g", 85.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Tereyağı", 10.0, "g", 10.0, "ic_food_oil", N_TEREYAGI),
                RecipeIngredientSpec("Domates & Biber", 45.0, "g", 45.0, "ic_food_vegetable", N_DOMATES),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Peynirli Su Böreği",
            aliases = listOf("su boregi", "peynirli borek", "peynirli su boregi", "borek"),
            iconKey = "ic_food_bread",
            defaultUnit = "porsiyon",
            unitMultipliers = mapOf("porsiyon" to 1.0, "tabak" to 1.0, "dilim" to 0.7, "adet" to 0.7),
            ingredients = listOf(
                RecipeIngredientSpec("Yufka", 95.0, "g", 95.0, "ic_food_bread", N_YUFKA),
                RecipeIngredientSpec("Beyaz Peynir", 45.0, "g", 45.0, "ic_food_cheese", N_BEYAZ_PEYNIR),
                RecipeIngredientSpec("Tereyağı", 14.0, "g", 14.0, "ic_food_oil", N_TEREYAGI),
                RecipeIngredientSpec("Yumurta", 20.0, "g", 20.0, "ic_food_egg", N_YUMURTA),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Kıymalı Makarna",
            aliases = listOf("kiymali makarna", "bolonez makarna", "soslu makarna", "salcali makarna", "makarna"),
            iconKey = "ic_food_bread",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Haşlanmış Makarna", 180.0, "g", 180.0, "ic_food_bread", N_MAKARNA),
                RecipeIngredientSpec("Dana Kıyma", 55.0, "g", 55.0, "ic_food_meat", N_DANA_KIYMA),
                RecipeIngredientSpec("Domates Salçası", 18.0, "g", 18.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Zeytinyağı", 10.0, "g", 10.0, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Tereyağlı Pirinç Pilavı",
            aliases = listOf("pirinc pilavi", "pilav", "sehriyeli pilav", "tereyagli pilav", "tavuklu pilav"),
            iconKey = "ic_food_bread",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Pirinç (Pişmiş)", 170.0, "g", 170.0, "ic_food_bread", N_PIRINC_PILAV),
                RecipeIngredientSpec("Tereyağı", 12.0, "g", 12.0, "ic_food_oil", N_TEREYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Bulgur Pilavı",
            aliases = listOf("bulgur pilavi", "domatesli bulgur pilavi", "sebzeli bulgur pilavi", "bulgur"),
            iconKey = "ic_food_bread",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Bulgur (Pişmiş)", 175.0, "g", 175.0, "ic_food_bread", N_BULGUR_PILAV),
                RecipeIngredientSpec("Domates", 40.0, "g", 40.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Zeytinyağı", 10.0, "g", 10.0, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),

        // 5. Çorbalar
        TurkishRecipeSpec(
            nameTr = "Ezogelin Çorbası",
            aliases = listOf("ezogelin corbasi", "ezogelin"),
            iconKey = "ic_cat_soup",
            defaultUnit = "kase",
            unitMultipliers = BOWL_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Mercimek & Bulgur Çorbası", 230.0, "g", 230.0, "ic_cat_soup", N_MERCIMEK_CORBA),
                RecipeIngredientSpec("Tereyağı & Salça", 10.0, "g", 10.0, "ic_food_oil", N_TEREYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Tarhana Çorbası",
            aliases = listOf("tarhana corbasi", "tarhana"),
            iconKey = "ic_cat_soup",
            defaultUnit = "kase",
            unitMultipliers = BOWL_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Ev Tarhanası (Kuru)", 35.0, "g", 35.0, "ic_food_bread", N_TARHANA),
                RecipeIngredientSpec("Domates Salçası", 10.0, "g", 10.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Zeytinyağı", 8.0, "g", 8.0, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Yayla Çorbası",
            aliases = listOf("yayla corbasi", "yogurt corbasi"),
            iconKey = "ic_cat_soup",
            defaultUnit = "kase",
            unitMultipliers = BOWL_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Yoğurt", 90.0, "g", 90.0, "ic_food_dairy", N_YOGURT),
                RecipeIngredientSpec("Pirinç (Pişmiş)", 55.0, "g", 55.0, "ic_food_bread", N_PIRINC_PILAV),
                RecipeIngredientSpec("Tereyağı & Nane", 8.0, "g", 8.0, "ic_food_oil", N_TEREYAGI),
            ),
        ),

        // 6. Kahvaltı, Salata, Meze & Tatlı
        TurkishRecipeSpec(
            nameTr = "Menemen",
            aliases = listOf("menemen", "peynirli menemen", "sucuklu menemen"),
            iconKey = "ic_food_egg",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Yumurta", 2.0, "adet", 110.0, "ic_food_egg", N_YUMURTA),
                RecipeIngredientSpec("Domates", 120.0, "g", 120.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Yeşil Biber", 45.0, "g", 45.0, "ic_food_vegetable", N_BIBER),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Sucuklu Yumurta",
            aliases = listOf("sucuklu yumurta"),
            iconKey = "ic_food_egg",
            defaultUnit = "porsiyon",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Yumurta", 2.0, "adet", 110.0, "ic_food_egg", N_YUMURTA),
                RecipeIngredientSpec("Dana Sucuk", 50.0, "g", 50.0, "ic_food_meat", N_SUCUK),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Çoban Salata",
            aliases = listOf("coban salata", "coban salatasi", "mevsim salata", "salata"),
            iconKey = "ic_food_vegetable",
            defaultUnit = "kase",
            unitMultipliers = BOWL_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Domates", 100.0, "g", 100.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Salatalık", 80.0, "g", 80.0, "ic_food_vegetable", N_SALATALIK),
                RecipeIngredientSpec("Yeşil Biber", 30.0, "g", 30.0, "ic_food_vegetable", N_BIBER),
                RecipeIngredientSpec("Kuru Soğan", 25.0, "g", 25.0, "ic_food_vegetable", N_SOGAN),
                RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Cacık",
            aliases = listOf("cacik"),
            iconKey = "ic_food_dairy",
            defaultUnit = "kase",
            unitMultipliers = BOWL_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Yoğurt", 150.0, "g", 150.0, "ic_food_dairy", N_YOGURT),
                RecipeIngredientSpec("Salatalık", 70.0, "g", 70.0, "ic_food_vegetable", N_SALATALIK),
                RecipeIngredientSpec("Zeytinyağı", 5.0, "g", 5.0, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Kısır",
            aliases = listOf("kisir", "kisir salatasi"),
            iconKey = "ic_food_bread",
            defaultUnit = "tabak",
            unitMultipliers = PLATE_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("İnce Bulgur (Islatılmış)", 130.0, "g", 130.0, "ic_food_bread", N_KISIR_BULGUR),
                RecipeIngredientSpec("Domates & Yeşillik", 65.0, "g", 65.0, "ic_food_vegetable", N_DOMATES),
                RecipeIngredientSpec("Domates Salçası", 15.0, "g", 15.0, "ic_food_vegetable", N_SALCA),
                RecipeIngredientSpec("Zeytinyağı", 13.5, "g", 13.5, "ic_food_oil", N_ZEYTINYAGI),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Fırın Sütlaç",
            aliases = listOf("sutlac", "firin sutlac"),
            iconKey = "ic_food_dairy",
            defaultUnit = "kase",
            unitMultipliers = BOWL_MULT,
            ingredients = listOf(
                RecipeIngredientSpec("Süt", 160.0, "ml", 160.0, "ic_food_dairy", N_SUT),
                RecipeIngredientSpec("Pirinç (Pişmiş)", 55.0, "g", 55.0, "ic_food_bread", N_PIRINC_PILAV),
                RecipeIngredientSpec("Toz Şeker", 28.0, "g", 28.0, "ic_food_default", N_SEKER),
            ),
        ),
        TurkishRecipeSpec(
            nameTr = "Fıstıklı Baklava",
            aliases = listOf("baklava", "fistikli baklava", "cevizli baklava"),
            iconKey = "ic_food_bread",
            defaultUnit = "dilim",
            unitMultipliers = mapOf("dilim" to 1.0, "adet" to 1.0, "porsiyon" to 3.0, "tabak" to 3.0),
            ingredients = listOf(
                RecipeIngredientSpec("Baklavalık Yufka", 18.0, "g", 18.0, "ic_food_bread", N_YUFKA),
                RecipeIngredientSpec("Antep Fıstığı", 8.0, "g", 8.0, "ic_food_default", N_FISTIK),
                RecipeIngredientSpec("Tereyağı", 6.0, "g", 6.0, "ic_food_oil", N_TEREYAGI),
                RecipeIngredientSpec("Şerbet", 16.0, "g", 16.0, "ic_food_default", N_SEKER),
            ),
        ),
    )
}

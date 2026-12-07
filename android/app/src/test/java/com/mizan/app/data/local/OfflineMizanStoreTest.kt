package com.mizan.app.data.local

import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class OfflineMizanStoreTest {

    private lateinit var store: OfflineMizanStore
    private val day1 = LocalDate.of(2026, 11, 26)
    private val day2 = LocalDate.of(2026, 11, 27)

    @Before
    fun setUp() {
        store = OfflineMizanStore(prefs = null)
    }

    @Test
    fun `composite dish CRUD calculates exact totals and cascades updates and deletes`() {
        val created = store.createCompositeMeal(
            logDate = day1,
            mealType = MealType.BREAKFAST,
            name = "Sucuklu Yumurta",
            ingredientSpecs = listOf(
                OfflineMizanStore.OfflineIngredientSpec(foodItemId = 1, name = null, quantity = 2.0, unit = "adet"),
                OfflineMizanStore.OfflineIngredientSpec(foodItemId = 3, name = null, quantity = 50.0, unit = "g"),
                OfflineMizanStore.OfflineIngredientSpec(foodItemId = 26, name = null, quantity = 1.0, unit = "yemek kaşığı"),
            ),
        )

        assertTrue(created.isComposite)
        assertEquals("ic_food_egg", created.iconKey)
        assertEquals(3, created.ingredients.size)
        assertEquals(173.5, created.grams, 0.01)
        assertEquals(442.6, created.nutrition.calories, 0.1)
        assertEquals(
            created.ingredients.sumOf { it.nutrition.sodiumMg },
            created.nutrition.sodiumMg,
            0.2,
        )

        // Update sucuk to 70g
        val updated = store.updateCompositeMeal(
            mealId = created.id,
            name = "Bol Sucuklu Yumurta",
            mealType = MealType.LUNCH,
            ingredientSpecs = listOf(
                OfflineMizanStore.OfflineIngredientSpec(foodItemId = 1, name = null, quantity = 2.0, unit = "adet"),
                OfflineMizanStore.OfflineIngredientSpec(foodItemId = 3, name = null, quantity = 70.0, unit = "g"),
                OfflineMizanStore.OfflineIngredientSpec(foodItemId = 26, name = null, quantity = 1.0, unit = "yemek kaşığı"),
            ),
        )
        assertNotNull(updated)
        assertEquals("Bol Sucuklu Yumurta", updated!!.name)
        assertEquals(MealType.LUNCH, updated.mealType)
        assertEquals(509.0, updated.nutrition.calories, 0.1)

        // Delete
        assertTrue(store.deleteMeal(created.id))
        val dash = store.getDailyDashboard(day1)
        assertEquals(0.0, dash.totals.calories, 0.001)
    }

    @Test
    fun `simple food CRUD and day isolation keep dates completely separate`() {
        val cheese = store.createSimpleMeal(day1, MealType.BREAKFAST, foodItemId = 15, quantity = 40.0, unit = "g")
        val olive = store.createSimpleMeal(day1, MealType.BREAKFAST, foodItemId = 20, quantity = 6.0, unit = "adet")
        store.createSimpleMeal(day2, MealType.DINNER, foodItemId = 70, quantity = 150.0, unit = "g")

        assertFalse(cheese.isComposite)
        assertEquals("ic_food_cheese", cheese.iconKey)
        assertEquals(105.6, cheese.nutrition.calories, 0.1)

        assertFalse(olive.isComposite)
        assertEquals("ic_food_olive", olive.iconKey)
        assertEquals(27.6, olive.nutrition.calories, 0.1)

        val dash1 = store.getDailyDashboard(day1)
        val dash2 = store.getDailyDashboard(day2)
        assertEquals(2, dash1.mealsByType.getValue(MealType.BREAKFAST).size)
        assertEquals(133.2, dash1.totals.calories, 0.1)
        assertEquals(1, dash2.mealsByType.getValue(MealType.DINNER).size)
        assertEquals(247.5, dash2.totals.calories, 0.1)

        // Update cheese from 40g to 60g
        val resized = store.updateSimpleMeal(cheese.id, quantity = 60.0, unit = "g")
        assertNotNull(resized)
        assertEquals(158.4, resized!!.nutrition.calories, 0.1)
    }

    @Test
    fun `offline Turkish NL parser parses composite dishes simple foods and unknown items`() {
        val composite = store.parseMealText("Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yk zeytinyağı")
        assertEquals(1, composite.parsedMeals.size)
        assertTrue(composite.unrecognizedItems.isEmpty())
        val dish = composite.parsedMeals.first()
        assertTrue(dish.isComposite)
        assertEquals(3, dish.ingredients.size)
        assertEquals(442.6, dish.nutrition.calories, 0.1)

        val paren = store.parseMealText("Yulaf lapası (50g yulaf ezmesi, 200ml süt, 1 muz)")
        assertEquals(1, paren.parsedMeals.size)
        assertTrue(paren.parsedMeals.first().isComposite)
        assertEquals(3, paren.parsedMeals.first().ingredients.size)

        val multiSimple = store.parseMealText("40g beyaz peynir ve 6 adet siyah zeytin")
        assertEquals(2, multiSimple.parsedMeals.size)
        assertTrue(multiSimple.parsedMeals.all { !it.isComposite })
        assertEquals("ic_food_cheese", multiSimple.parsedMeals[0].iconKey)
        assertEquals("ic_food_olive", multiSimple.parsedMeals[1].iconKey)

        val unknown = store.parseMealText("40g beyaz peynir ve 100g mars taşı")
        assertEquals(1, unknown.parsedMeals.size)
        assertEquals(1, unknown.unrecognizedItems.size)

        // Regression test for QA-FE-04: preserve Turkish decimal comma and split comma-before-digit
        val decimalComma = store.parseMealText("1,5 dilim tam buğday ekmek")
        assertTrue(decimalComma.unrecognizedItems.isEmpty())
        assertEquals(1, decimalComma.parsedMeals.size)
        assertEquals(1.5, decimalComma.parsedMeals.first().quantity, 0.001)
        assertEquals(45.0, decimalComma.parsedMeals.first().grams, 0.001)

        val compactComma = store.parseMealText("2 yumurta,50g sucuk")
        assertTrue(compactComma.unrecognizedItems.isEmpty())
        assertEquals(2, compactComma.parsedMeals.size)
        assertEquals("Yumurta", compactComma.parsedMeals[0].name)
        assertEquals("Dana Sucuk", compactComma.parsedMeals[1].name)
    }

    @Test
    fun `turkish ASCII folded food search matches kasar and zeytinyagi`() {
        val kasar = store.searchFoods("kasar", null)
        assertTrue(kasar.any { it.nameTr == "Kaşar Peyniri" })

        val oil = store.searchFoods("zeytinyagi", null)
        assertTrue(oil.any { it.nameTr == "Zeytinyağı" })
    }

    @Test
    fun `saved template apply scales servings and history returns 7 chronological days`() {
        val initialTemplates = store.getTemplates()
        assertTrue(initialTemplates.isNotEmpty())
        val starter = initialTemplates.first()

        val applied = store.applyTemplate(
            templateId = starter.id,
            logDate = day2,
            mealType = MealType.BREAKFAST,
            servings = 1.5,
        )
        assertNotNull(applied)
        assertTrue(applied!!.isComposite)
        assertEquals(1.5, applied.quantity, 0.001)
        assertEquals(day2, applied.logDate)
        assertEquals(starter.nutrition.calories * 1.5, applied.nutrition.calories, 0.3)

        // Regression test for QA-FE-04: scaled child ingredients are rounded to 1 decimal (no float drift)
        for (ing in applied.ingredients) {
            val roundedCal = kotlin.math.round(ing.nutrition.calories * 10.0) / 10.0
            assertEquals(roundedCal, ing.nutrition.calories, 1e-9)
        }

        val history = store.getHistory(endDate = day2, days = 7)
        assertEquals(7, history.days.size)
        assertEquals(day2.minusDays(6), history.startDate)
        assertEquals(day2, history.endDate)
        assertEquals(1, history.days.last().mealCount)
        // Regression test for QA-FE-06: avgConsumedKcal averages across all 7 days matching backend
        val expectedAvg = kotlin.math.round((applied.nutrition.calories / 7.0) * 10.0) / 10.0
        assertEquals(expectedAvg, history.avgConsumedKcal, 0.1)
    }

    @Test
    fun `standalone Turkish recipe parser resolves etli kuru fasulye plate and leaves regional dishes for AI`() {
        val fasulye = store.parseMealText("etli kuru fasulyeli yemekten bir tabak yedim")
        assertEquals("recipe_db", fasulye.parserSource)
        assertTrue(fasulye.unrecognizedItems.isEmpty())
        assertEquals(1, fasulye.parsedMeals.size)
        val dish = fasulye.parsedMeals.first()
        assertEquals("Etli Kuru Fasulye", dish.name)
        assertTrue(dish.isComposite)
        assertEquals("tabak", dish.unit)
        assertEquals(5, dish.ingredients.size)
        assertTrue(dish.nutrition.calories in 380.0..520.0)

        val multi = store.parseMealText("yarım tabak karnıyarık ve 1 kase cacık yedim")
        assertEquals("recipe_db", multi.parserSource)
        assertTrue(multi.unrecognizedItems.isEmpty())
        assertEquals(2, multi.parsedMeals.size)
        assertEquals("Karnıyarık", multi.parsedMeals[0].name)
        assertEquals("Cacık", multi.parsedMeals[1].name)

        // Novel regional dish must NOT be hijacked by Mercimek Çorbası so Gemini AI handles it
        val regional = store.parseMealText("1 kase Gaziantep beyran çorbası içtim")
        assertTrue(regional.parsedMeals.isEmpty())
        assertEquals(1, regional.unrecognizedItems.size)
    }

    @Test
    fun `multi-item meal without commas never drops unknown items or blocks Gemini fallback`() {
        // Exact user bug scenario: keyboard dictation without commas
        val noComma = store.parseMealText("bir adet fasulye yemeği bir adet pilav bir adet pizza yedim")
        assertEquals(2, noComma.parsedMeals.size)
        assertEquals("Etli Kuru Fasulye", noComma.parsedMeals[0].name)
        assertEquals("Tereyağlı Pirinç Pilavı", noComma.parsedMeals[1].name)
        assertEquals(1, noComma.unrecognizedItems.size)
        assertTrue(noComma.unrecognizedItems[0].contains("pizza", ignoreCase = true))

        // Numeric quantities without commas
        val numericNoComma = store.parseMealText("1 tabak kuru fasulye 1 tabak pilav 2 dilim pizza")
        assertEquals(2, numericNoComma.parsedMeals.size)
        assertEquals(1, numericNoComma.unrecognizedItems.size)
        assertEquals("2 dilim pizza", numericNoComma.unrecognizedItems[0])

        // Natural Turkish connectors ("yanında", "bir de")
        val connectors = store.parseMealText("bir tabak kuru fasulye yanında pilav bir de pizza yedim")
        assertEquals(2, connectors.parsedMeals.size)
        assertEquals(1, connectors.unrecognizedItems.size)
        assertTrue(connectors.unrecognizedItems[0].contains("pizza", ignoreCase = true))

        // Meal-slot colon header ("Öğle yemeği: ...") must split normal items instead of collapsing
        val mealHeader = store.parseMealText("Öğle yemeği: 1 tabak kuru fasulye, 1 tabak pilav, 1 dilim pizza")
        assertEquals(2, mealHeader.parsedMeals.size)
        assertEquals(1, mealHeader.unrecognizedItems.size)
        assertEquals("1 dilim pizza", mealHeader.unrecognizedItems[0])

        // Completely unseparated multi-food phrase without quantities: MUST NOT be hijacked by kuru fasulye alone
        val unseparated = store.parseMealText("kuru fasulye pilav pizza")
        assertTrue(unseparated.parsedMeals.isEmpty())
        assertEquals(listOf("kuru fasulye pilav pizza"), unseparated.unrecognizedItems)

        // Modified dish ("tereyağlı soslu tavuk göğsü") MUST NOT be hijacked as plain grilled chicken
        val modified = store.parseMealText("tereyağlı soslu tavuk göğsü")
        assertTrue(modified.parsedMeals.isEmpty())
        assertEquals(listOf("tereyağlı soslu tavuk göğsü"), modified.unrecognizedItems)
    }

    @Test
    fun `full-day natural Turkish input distributes meals across breakfast lunch dinner and snack`() {
        // 1. Full-day sentence with commas
        val fullDay = store.parseMealTextDetailed(
            "Sabah 2 yumurta ve 40g beyaz peynir, öğlen 1 tabak kuru fasulye ve 1 tabak pilav, akşam 1 kase mercimek çorbası, ara öğünde 1 elma"
        )
        assertTrue(fullDay.hasExplicitSlotCues)
        assertTrue(fullDay.result.unrecognizedItems.isEmpty())
        assertEquals(6, fullDay.result.parsedMeals.size)
        assertEquals(MealType.BREAKFAST, fullDay.result.parsedMeals[0].mealType)
        assertEquals(MealType.BREAKFAST, fullDay.result.parsedMeals[1].mealType)
        assertEquals(MealType.LUNCH, fullDay.result.parsedMeals[2].mealType)
        assertEquals(MealType.LUNCH, fullDay.result.parsedMeals[3].mealType)
        assertEquals(MealType.DINNER, fullDay.result.parsedMeals[4].mealType)
        assertEquals(MealType.SNACK, fullDay.result.parsedMeals[5].mealType)

        // 2. Zero-comma voice-dictated full day with unknown pizza under lunch
        val voiceDay = store.parseMealTextDetailed(
            "Sabah 2 yumurta 40g beyaz peynir öğlen 1 tabak kuru fasulye 1 dilim pizza akşam 1 kase mercimek çorbası ara öğünde 1 elma"
        )
        assertEquals(5, voiceDay.result.parsedMeals.size)
        assertEquals(1, voiceDay.unrecognizedWithSlots.size)
        assertEquals("1 dilim pizza", voiceDay.unrecognizedWithSlots[0].first)
        assertEquals(MealType.LUNCH, voiceDay.unrecognizedWithSlots[0].second)

        // 3. Multi-line diary with colons must NOT collapse into one composite dish
        val diary = store.parseMealTextDetailed(
            "Kahvaltı: 2 yumurta, 40g beyaz peynir\nÖğle: 1 tabak kuru fasulye, 1 dilim pizza\nAkşam: 1 kase mercimek çorbası\nAra öğün: 1 elma"
        )
        assertEquals(5, diary.result.parsedMeals.size)
        assertEquals(MealType.BREAKFAST, diary.result.parsedMeals[0].mealType)
        assertEquals(MealType.LUNCH, diary.result.parsedMeals[2].mealType)
        assertEquals(MealType.DINNER, diary.result.parsedMeals[3].mealType)
        assertEquals(MealType.SNACK, diary.result.parsedMeals[4].mealType)
        assertEquals(listOf("1 dilim pizza" to MealType.LUNCH), diary.unrecognizedWithSlots)
    }

    @Test
    fun `custom AI composite meal saves ingredients without foodItemId`() {
        val aiNutrition = com.mizan.app.domain.model.NutritionTotals(
            calories = 487.0,
            proteinG = 32.0,
            carbsG = 28.0,
            fatG = 26.0,
            fiberG = 1.2,
            sugarG = 1.5,
            sodiumMg = 820.0,
            calciumMg = 45.0,
            ironMg = 3.8,
            vitaminCMg = 6.0,
            vitaminDMcg = 0.2,
            vitaminB12Mcg = 2.9,
        )
        val saved = store.createCompositeMeal(
            logDate = day1,
            mealType = MealType.LUNCH,
            name = "Gaziantep Beyran Çorbası",
            ingredientSpecs = listOf(
                OfflineMizanStore.OfflineIngredientSpec(
                    foodItemId = null,
                    name = "Kuzu Gerdan Eti",
                    quantity = 100.0,
                    unit = "g",
                    iconKey = "ic_food_meat",
                    grams = 100.0,
                    nutrition = aiNutrition,
                )
            ),
            iconKey = "ic_food_meat",
            quantity = 1.0,
            unit = "kase",
        )
        assertEquals("Gaziantep Beyran Çorbası", saved.name)
        assertEquals(1, saved.ingredients.size)
        assertEquals(487.0, saved.nutrition.calories, 0.1)
        assertEquals(487.0, store.getDailyDashboard(day1).totals.calories, 0.1)
    }

    @Test
    fun `backup export and restore preserves profile meals and templates`() {
        store.updateProfile(
            age = 31,
            heightCm = 180.0,
            weightKg = 82.0,
            sex = Sex.MALE,
            activityLevel = ActivityLevel.ACTIVE,
            targetDeficitKcal = 450.0,
        )
        store.createSimpleMeal(day1, MealType.BREAKFAST, foodItemId = 10, quantity = 40.0, unit = "g")

        val backupJson = store.exportBackupJson()
        assertTrue(backupJson.contains("mizan_backup_v1"))

        val freshStore = OfflineMizanStore()
        val restoreResult = freshStore.importBackupJson(backupJson)
        assertTrue(restoreResult.isSuccess)
        assertEquals(82.0, freshStore.getProfile().weightKg, 0.01)
        assertEquals(ActivityLevel.ACTIVE, freshStore.getProfile().activityLevel)
        assertEquals(1, freshStore.getDailyDashboard(day1).mealsByType[MealType.BREAKFAST]?.size)
    }
}

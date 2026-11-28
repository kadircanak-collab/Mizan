package com.mizan.app.data.local

import com.mizan.app.domain.model.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MizanJsonImporterTest {

    @Test
    fun `parses markdown-fenced Gemini mizan_import_v1 JSON with composite ingredients and 8 micros`() {
        val geminiOutput = """
            İşte bugünkü beslenme özetin, Mizan'a aktarabilirsin:

            ```json
            {
              "format": "mizan_import_v1",
              "log_date": "2026-11-27",
              "note_tr": "Sabah ve öğle öğünlerin özetlendi.",
              "meals": [
                {
                  "meal_type": "breakfast",
                  "name": "Sucuklu Yumurta",
                  "is_composite": true,
                  "icon_key": "ic_food_egg",
                  "quantity": 1.0,
                  "unit": "porsiyon",
                  "grams": 173.5,
                  "ingredients": [
                    {
                      "name": "Yumurta",
                      "icon_key": "ic_food_egg",
                      "quantity": 2.0,
                      "unit": "adet",
                      "grams": 110.0,
                      "nutrition": {
                        "calories": 157.3, "protein_g": 13.9, "carbs_g": 0.8, "fat_g": 10.5,
                        "fiber_g": 0.0, "sugar_g": 0.4, "sodium_mg": 156.2, "calcium_mg": 61.6,
                        "iron_mg": 1.93, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 2.2, "vitamin_b12_mcg": 0.98
                      }
                    },
                    {
                      "name": "Dana Sucuk",
                      "icon_key": "ic_food_meat",
                      "quantity": 50.0,
                      "unit": "g",
                      "grams": 50.0,
                      "nutrition": {
                        "calories": 166.0, "protein_g": 9.8, "carbs_g": 0.8, "fat_g": 13.8,
                        "fiber_g": 0.0, "sugar_g": 0.2, "sodium_mg": 625.0, "calcium_mg": 9.0,
                        "iron_mg": 1.05, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.15, "vitamin_b12_mcg": 0.9
                      }
                    }
                  ]
                },
                {
                  "meal_type": "Öğle",
                  "name": "Beyaz Peynir",
                  "is_composite": false,
                  "icon_key": "ic_food_cheese",
                  "quantity": 40.0,
                  "unit": "g",
                  "grams": 40.0,
                  "nutrition": {
                    "calories": 105.6, "protein_g": 5.7, "carbs_g": 1.6, "fat_g": 8.5,
                    "sodium_mg": 366.8, "calcium_mg": 197.2
                  },
                  "ingredients": []
                }
              ]
            }
            ```
            Afiyet olsun!
        """.trimIndent()

        val batch = MizanJsonImporter.parse(
            rawText = geminiOutput,
            sourceLabel = "Klasör: 2026-11-27.json",
            requireFormatMarker = true,
        )

        assertNotNull(batch)
        assertEquals(LocalDate.of(2026, 11, 27), batch!!.logDate)
        assertEquals(2, batch.items.size)

        val dish = batch.items[0]
        assertEquals(MealType.BREAKFAST, dish.mealType)
        assertTrue(dish.isComposite)
        assertEquals(2, dish.ingredients.size)
        assertEquals(323.3, dish.nutrition.calories, 0.1)
        assertEquals(781.2, dish.nutrition.sodiumMg, 0.2)

        val cheese = batch.items[1]
        assertEquals(MealType.LUNCH, cheese.mealType)
        assertFalse(cheese.isComposite)
        assertEquals(105.6, cheese.nutrition.calories, 0.1)

        assertEquals(428.9, batch.selectedTotalNutrition.calories, 0.2)
        assertTrue(batch.fingerprint.length == 64)
    }

    @Test
    fun `ignores unrelated clipboard text when requireFormatMarker is true`() {
        val randomText = """{"hello": "world", "meals": [{"name": "Test"}]}"""
        assertNull(
            MizanJsonImporter.parse(
                rawText = randomText,
                sourceLabel = "Panodan Algılandı",
                requireFormatMarker = true,
            )
        )
        assertNull(
            MizanJsonImporter.parse(
                rawText = "Merhaba bugün hava çok güzel",
                sourceLabel = "Panodan Algılandı",
                requireFormatMarker = false,
            )
        )
    }
}

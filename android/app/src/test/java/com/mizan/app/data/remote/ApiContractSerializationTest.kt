package com.mizan.app.data.remote

import com.google.gson.Gson
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.GoalType
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.Sex
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Contract serialization & Retrofit MockWebServer tests verifying 100% alignment
 * between docs/api-contract.md JSON payloads, MizanDtos.kt, and MizanApiService.kt.
 */
class ApiContractSerializationTest {

    private lateinit var server: MockWebServer
    private lateinit var api: MizanApiService
    private val gson = Gson()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = ApiClient(initialBaseUrl = server.url("/").toString()).service
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `deserializes HealthResponseDto from exact api-contract JSON`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "status": "ok",
                  "service": "mizan-api",
                  "version": "1.0.0",
                  "foods_seeded": 82
                }
                """.trimIndent()
            )
        )

        val health = api.getHealth()
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/health", req.path)
        assertEquals("ok", health.status)
        assertEquals("mizan-api", health.service)
        assertEquals("1.0.0", health.version)
        assertEquals(82, health.foodsSeeded)
    }

    @Test
    fun `deserializes ProfileResponseDto and ProfilePreviewResponseDto from exact api-contract JSON`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": 1,
                  "age": 28,
                  "height_cm": 175.0,
                  "weight_kg": 78.0,
                  "sex": "male",
                  "activity_level": "moderate",
                  "goal_type": "lose_weight",
                  "is_onboarded": true,
                  "updated_at": "2026-11-26T08:00:00Z",
                  "bmr": 1738.8,
                  "tdee": 2695.1,
                  "activity_multiplier": 1.55,
                  "target_deficit_kcal": 500.0,
                  "effective_deficit_kcal": 500.0,
                  "raw_target": 2195.1,
                  "min_safe_kcal": 1500.0,
                  "daily_calorie_target": 2195.1,
                  "safety_warning": false,
                  "safety_warning_message_tr": null,
                  "macro_targets": {
                    "protein_g": 137.2,
                    "carbs_g": 246.9,
                    "fat_g": 73.2
                  }
                }
                """.trimIndent()
            )
        )

        val profile = api.getProfile().toDomain()
        val getReq = server.takeRequest()
        assertEquals("GET", getReq.method)
        assertEquals("/api/v1/profile", getReq.path)
        assertEquals(Sex.MALE, profile.sex)
        assertEquals(ActivityLevel.MODERATE, profile.activityLevel)
        assertEquals(GoalType.LOSE_WEIGHT, profile.goalType)
        assertTrue(profile.isOnboarded)
        assertEquals(1738.8, profile.metrics.bmr, 0.001)
        assertEquals(2195.1, profile.metrics.dailyCalorieTarget, 0.001)
        assertFalse(profile.metrics.safetyWarning)
        assertNull(profile.metrics.safetyWarningMessageTr)

        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "bmr": 1320.0,
                  "tdee": 1584.0,
                  "activity_multiplier": 1.2,
                  "target_deficit_kcal": 700.0,
                  "effective_deficit_kcal": 384.0,
                  "raw_target": 884.0,
                  "min_safe_kcal": 1200.0,
                  "daily_calorie_target": 1200.0,
                  "safety_warning": true,
                  "safety_warning_message_tr": "Seçtiğin kalori açığı güvenli alt sınırın (1200 kcal) altına düşüyor.",
                  "macro_targets": {
                    "protein_g": 75.0,
                    "carbs_g": 135.0,
                    "fat_g": 40.0
                  }
                }
                """.trimIndent()
            )
        )

        val preview = api.previewProfile(
            ProfileRequestDto(
                age = 30,
                heightCm = 160.0,
                weightKg = 60.0,
                sex = "female",
                activityLevel = "sedentary",
                targetDeficitKcal = 700.0,
                goalType = "lose_weight",
            )
        ).toDomain()

        val previewReq = server.takeRequest()
        assertEquals("POST", previewReq.method)
        assertEquals("/api/v1/profile/preview", previewReq.path)
        assertTrue(preview.safetyWarning)
        assertEquals(1200.0, preview.dailyCalorieTarget, 0.001)
        assertEquals(884.0, preview.rawTarget, 0.001)
        assertNotNull(preview.safetyWarningMessageTr)
    }

    @Test
    fun `deserializes DailySummaryResponseDto with composite meal simple foods and 8 micros`() = runTest {
        val contractJson = """
            {
              "log_date": "2026-11-26",
              "calorie_status": {
                "consumed_kcal": 575.8,
                "daily_calorie_target": 2195.1,
                "tdee": 2695.1,
                "target_deficit_kcal": 500.0,
                "remaining_kcal": 1619.3,
                "excess_kcal": 0.0,
                "actual_deficit_vs_tdee": 2119.3,
                "progress_ratio": 0.2623,
                "light_status": "under_minimum",
                "status_message_tr": "1619 kcal açığın kaldı"
              },
              "totals": {
                "calories": 575.8, "protein_g": 29.6, "carbs_g": 4.7, "fat_g": 48.9,
                "fiber_g": 0.8, "sugar_g": 2.2, "sodium_mg": 1324.7, "calcium_mg": 289.0,
                "iron_mg": 4.11, "vitamin_c_mg": 0.22, "vitamin_d_mcg": 2.51, "vitamin_b12_mcg": 2.56
              },
              "macro_targets": { "protein_g": 137.2, "carbs_g": 246.9, "fat_g": 73.2 },
              "micronutrients": [
                { "key": "fiber_g", "label_tr": "Lif", "unit": "g", "consumed": 0.8, "daily_reference": 30.0, "percent_of_daily": 2.7, "is_upper_limit": false },
                { "key": "sugar_g", "label_tr": "Şeker", "unit": "g", "consumed": 2.2, "daily_reference": 36.0, "percent_of_daily": 6.1, "is_upper_limit": true },
                { "key": "sodium_mg", "label_tr": "Sodyum", "unit": "mg", "consumed": 1324.7, "daily_reference": 2300.0, "percent_of_daily": 57.6, "is_upper_limit": true },
                { "key": "calcium_mg", "label_tr": "Kalsiyum", "unit": "mg", "consumed": 289.0, "daily_reference": 1000.0, "percent_of_daily": 28.9, "is_upper_limit": false },
                { "key": "iron_mg", "label_tr": "Demir", "unit": "mg", "consumed": 4.11, "daily_reference": 8.0, "percent_of_daily": 51.4, "is_upper_limit": false },
                { "key": "vitamin_c_mg", "label_tr": "C Vitamini", "unit": "mg", "consumed": 0.22, "daily_reference": 90.0, "percent_of_daily": 0.2, "is_upper_limit": false },
                { "key": "vitamin_d_mcg", "label_tr": "D Vitamini", "unit": "mcg", "consumed": 2.51, "daily_reference": 15.0, "percent_of_daily": 16.7, "is_upper_limit": false },
                { "key": "vitamin_b12_mcg", "label_tr": "B12 Vitamini", "unit": "mcg", "consumed": 2.56, "daily_reference": 2.4, "percent_of_daily": 106.7, "is_upper_limit": false }
              ],
              "meals_by_type": {
                "breakfast": [
                  {
                    "id": 1, "log_date": "2026-11-26", "meal_type": "breakfast",
                    "name": "Sucuklu Yumurta", "is_composite": true, "icon_key": "ic_food_egg",
                    "food_item_id": null, "quantity": 1.0, "unit": "porsiyon", "grams": 173.5,
                    "nutrition": {
                      "calories": 442.6, "protein_g": 23.7, "carbs_g": 1.6, "fat_g": 37.8,
                      "fiber_g": 0.0, "sugar_g": 0.6, "sodium_mg": 781.5, "calcium_mg": 70.7,
                      "iron_mg": 3.06, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 2.35, "vitamin_b12_mcg": 1.88
                    },
                    "ingredients": [
                      {
                        "id": 1, "food_item_id": 1, "name": "Yumurta", "icon_key": "ic_food_egg",
                        "quantity": 2.0, "unit": "adet", "grams": 110.0,
                        "nutrition": {
                          "calories": 157.3, "protein_g": 13.9, "carbs_g": 0.8, "fat_g": 10.5,
                          "fiber_g": 0.0, "sugar_g": 0.4, "sodium_mg": 156.2, "calcium_mg": 61.6,
                          "iron_mg": 1.93, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 2.2, "vitamin_b12_mcg": 0.98
                        }
                      },
                      {
                        "id": 2, "food_item_id": 3, "name": "Dana Sucuk", "icon_key": "ic_food_meat",
                        "quantity": 50.0, "unit": "g", "grams": 50.0,
                        "nutrition": {
                          "calories": 166.0, "protein_g": 9.8, "carbs_g": 0.8, "fat_g": 13.8,
                          "fiber_g": 0.0, "sugar_g": 0.2, "sodium_mg": 625.0, "calcium_mg": 9.0,
                          "iron_mg": 1.05, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.15, "vitamin_b12_mcg": 0.9
                        }
                      },
                      {
                        "id": 3, "food_item_id": 26, "name": "Zeytinyağı", "icon_key": "ic_food_oil",
                        "quantity": 1.0, "unit": "yemek kaşığı", "grams": 13.5,
                        "nutrition": {
                          "calories": 119.3, "protein_g": 0.0, "carbs_g": 0.0, "fat_g": 13.5,
                          "fiber_g": 0.0, "sugar_g": 0.0, "sodium_mg": 0.3, "calcium_mg": 0.1,
                          "iron_mg": 0.08, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.0, "vitamin_b12_mcg": 0.0
                        }
                      }
                    ],
                    "created_at": "2026-11-26T08:15:00Z"
                  },
                  {
                    "id": 2, "log_date": "2026-11-26", "meal_type": "breakfast",
                    "name": "Beyaz Peynir", "is_composite": false, "icon_key": "ic_food_cheese",
                    "food_item_id": 15, "quantity": 40.0, "unit": "g", "grams": 40.0,
                    "nutrition": {
                      "calories": 105.6, "protein_g": 5.7, "carbs_g": 1.6, "fat_g": 8.5,
                      "fiber_g": 0.0, "sugar_g": 1.6, "sodium_mg": 366.8, "calcium_mg": 197.2,
                      "iron_mg": 0.26, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.16, "vitamin_b12_mcg": 0.68
                    },
                    "ingredients": [],
                    "created_at": "2026-11-26T08:16:00Z"
                  }
                ],
                "lunch": [], "dinner": [], "snack": []
              },
              "meal_type_calories": { "breakfast": 575.8, "lunch": 0.0, "dinner": 0.0, "snack": 0.0 }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setBody(contractJson))

        val dash = api.getDailySummary("2026-11-26").toDomain()
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/api/v1/days/2026-11-26", req.path)

        assertEquals(LocalDate.of(2026, 11, 26), dash.logDate)
        assertEquals(CalorieLightStatus.UNDER_MINIMUM, dash.calorieStatus.lightStatus)
        assertEquals(575.8, dash.totals.calories, 0.001)
        assertEquals(8, dash.micronutrients.size)
        val breakfast = dash.mealsByType.getValue(MealType.BREAKFAST)
        assertEquals(2, breakfast.size)
        assertTrue(breakfast[0].isComposite)
        assertEquals(3, breakfast[0].ingredients.size)
        assertFalse(breakfast[1].isComposite)
        assertEquals("ic_food_cheese", breakfast[1].iconKey)

        // Verify top-source enrichment on micronutrients
        val sodium = dash.micronutrients.first { it.key == "sodium_mg" }
        assertEquals("Dana Sucuk", sodium.topSourceName)
        val calcium = dash.micronutrients.first { it.key == "calcium_mg" }
        assertEquals("Beyaz Peynir", calcium.topSourceName)
    }

    @Test
    fun `deserializes HistorySummary ParseMealResponse and SavedMealTemplate including null default_meal_type`() = runTest {
        val historyDto = gson.fromJson(
            """
            {
              "start_date": "2026-11-20",
              "end_date": "2026-11-26",
              "days_count": 7,
              "avg_consumed_kcal": 1842.4,
              "avg_deficit_vs_tdee": 852.7,
              "days_on_target": 5,
              "days": [
                {
                  "log_date": "2026-11-20", "consumed_kcal": 1950.0, "daily_calorie_target": 2195.1,
                  "tdee": 2695.1, "remaining_kcal": 245.1, "actual_deficit_vs_tdee": 745.1,
                  "progress_ratio": 0.8883, "light_status": "ideal_deficit", "meal_count": 6,
                  "protein_g": 128.4, "carbs_g": 198.2, "fat_g": 69.5
                }
              ]
            }
            """.trimIndent(),
            HistorySummaryResponseDto::class.java,
        ).toDomain()

        assertEquals(LocalDate.of(2026, 11, 20), historyDto.startDate)
        assertEquals(5, historyDto.daysOnTarget)
        assertEquals(CalorieLightStatus.IDEAL_DEFICIT, historyDto.days.first().lightStatus)

        val parseDto = gson.fromJson(
            """
            {
              "raw_text": "Sucuklu yumurta: 2 yumurta, 50g sucuk",
              "parser_source": "deterministic",
              "parsed_meals": [
                {
                  "name": "Sucuklu Yumurta", "is_composite": true, "icon_key": "ic_food_egg",
                  "food_item_id": null, "quantity": 1.0, "unit": "porsiyon", "grams": 160.0,
                  "confidence": 1.0,
                  "nutrition": { "calories": 323.3, "protein_g": 23.7, "carbs_g": 1.6, "fat_g": 24.3 },
                  "ingredients": []
                }
              ],
              "unrecognized_items": [],
              "saved": false,
              "saved_meal_ids": []
            }
            """.trimIndent(),
            ParseMealResponseDto::class.java,
        ).toDomain()

        assertEquals("deterministic", parseDto.parserSource)
        assertEquals(1, parseDto.parsedMeals.size)
        assertTrue(parseDto.parsedMeals.first().isComposite)

        // Template with explicit null default_meal_type from backend Optional[MealType]
        val templateDto = gson.fromJson(
            """
            {
              "id": 1,
              "name": "Benim Sucuklu Yumurtam",
              "icon_key": "ic_food_egg",
              "default_meal_type": null,
              "grams": 173.5,
              "nutrition": { "calories": 442.6, "protein_g": 23.7, "carbs_g": 1.6, "fat_g": 37.8 },
              "ingredients": [],
              "created_at": "2026-11-26T08:20:00Z"
            }
            """.trimIndent(),
            SavedMealTemplateDto::class.java,
        ).toDomain()

        assertEquals(1, templateDto.id)
        assertEquals(MealType.BREAKFAST, templateDto.defaultMealType)
    }

    @Test
    fun `createMeal and applyTemplate serialize snake_case fields matching backend schema`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": 42, "log_date": "2026-11-26", "meal_type": "breakfast",
                  "name": "Sucuklu Yumurta", "is_composite": true, "icon_key": "ic_food_egg",
                  "food_item_id": null, "quantity": 1.0, "unit": "porsiyon", "grams": 173.5,
                  "nutrition": { "calories": 442.6 }, "ingredients": []
                }
                """.trimIndent()
            )
        )

        api.createMeal(
            CreateMealRequestDto(
                logDate = "2026-11-26",
                mealType = "breakfast",
                isComposite = true,
                name = "Sucuklu Yumurta",
                ingredients = listOf(
                    IngredientInputDto(foodItemId = 1, quantity = 2.0, unit = "adet"),
                    IngredientInputDto(foodItemId = 3, quantity = 50.0, unit = "g"),
                ),
            )
        )

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/v1/meals", req.path)
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"log_date\":\"2026-11-26\""))
        assertTrue(body.contains("\"meal_type\":\"breakfast\""))
        assertTrue(body.contains("\"is_composite\":true"))
        assertTrue(body.contains("\"food_item_id\":1"))

        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": 43, "log_date": "2026-11-27", "meal_type": "lunch",
                  "name": "Sucuklu Yumurta", "is_composite": true, "icon_key": "ic_food_egg",
                  "quantity": 1.5, "unit": "porsiyon", "grams": 260.3,
                  "nutrition": { "calories": 663.9 }, "ingredients": []
                }
                """.trimIndent()
            )
        )

        val applied = api.applyTemplate(
            templateId = 7,
            request = ApplyTemplateRequestDto(
                logDate = "2026-11-27",
                mealType = "lunch",
                servings = 1.5,
            ),
        ).toDomain()

        val applyReq = server.takeRequest()
        assertEquals("POST", applyReq.method)
        assertEquals("/api/v1/templates/7/apply", applyReq.path)
        assertTrue(applyReq.body.readUtf8().contains("\"servings\":1.5"))
        assertEquals(43, applied.id)
    }
}

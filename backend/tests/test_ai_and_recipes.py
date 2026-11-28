"""Tests for built-in Turkish composite recipes, tabak/kepçe units, and Gemini AI estimator."""

from unittest.mock import patch

from fastapi.testclient import TestClient

from app.services.nutrition import NUTRIENT_DECIMALS


class TestTurkishRecipesAndPlateUnits:
    """Verify cooked Turkish dish decomposition and household units like tabak & kepçe."""

    def test_etli_kuru_fasulyeli_yemekten_bir_tabak_yedim(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "etli kuru fasulyeli yemekten bir tabak yedim",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["parser_source"] == "recipe_db"
        assert body["unrecognized_items"] == []
        assert body["ai_note_tr"]
        assert len(body["parsed_meals"]) == 1

        meal = body["parsed_meals"][0]
        assert meal["name"] == "Etli Kuru Fasulye"
        assert meal["is_composite"] is True
        assert meal["quantity"] == 1.0
        assert meal["unit"] == "tabak"
        assert len(meal["ingredients"]) == 5
        assert meal["nutrition"]["calories"] > 350.0
        assert meal["nutrition"]["calories"] < 550.0

        # Exact ingredient sum without drift
        for field, decimals in NUTRIENT_DECIMALS.items():
            assert meal["nutrition"][field] == round(
                sum(i["nutrition"][field] for i in meal["ingredients"]),
                decimals,
            )

    def test_half_plate_scaling_and_combo_meal(self, client: TestClient) -> None:
        full_resp = client.post(
            "/api/v1/meals/parse",
            json={"text": "1 tabak karnıyarık yedim", "save": False},
        ).json()
        combo_resp = client.post(
            "/api/v1/meals/parse",
            json={"text": "yarım tabak karnıyarık ve 1 kase cacık yedim", "save": False},
        ).json()

        assert combo_resp["unrecognized_items"] == []
        assert combo_resp["parser_source"] == "hybrid"
        assert len(combo_resp["parsed_meals"]) == 2

        karniyarik_full = full_resp["parsed_meals"][0]
        karniyarik_half = combo_resp["parsed_meals"][0]
        cacik = combo_resp["parsed_meals"][1]

        assert karniyarik_half["name"] == "Karnıyarık"
        assert karniyarik_half["is_composite"] is True
        assert karniyarik_half["quantity"] == 0.5
        assert karniyarik_half["unit"] == "tabak"
        assert abs(karniyarik_half["grams"] - karniyarik_full["grams"] * 0.5) <= 0.5
        assert cacik["name"] == "Cacık"

    def test_kepce_and_porsiyon_units_and_save_non_catalog_ingredients(
        self, client: TestClient
    ) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "2 kepçe tarhana çorbası içtim",
                "log_date": "2026-11-29",
                "meal_type": "dinner",
                "save": True,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["saved"] is True
        assert len(body["saved_meal_ids"]) == 1

        day = client.get("/api/v1/days/2026-11-29").json()
        saved = day["meals_by_type"]["dinner"][0]
        assert saved["name"] == "Tarhana Çorbası"
        assert saved["is_composite"] is True
        assert saved["quantity"] == 2.0
        assert saved["unit"] == "kepçe"
        assert len(saved["ingredients"]) == 3
        assert saved["nutrition"]["calories"] > 100.0


class TestGeminiAiSettingsAndEstimation:
    """Verify /api/v1/settings/ai, mocked Gemini structured JSON parsing, and SQLite caching."""

    def test_ai_settings_lifecycle_and_masking(self, client: TestClient) -> None:
        initial = client.get("/api/v1/settings/ai")
        assert initial.status_code == 200
        assert initial.json()["configured"] is False
        assert initial.json()["masked_api_key"] is None

        updated = client.put(
            "/api/v1/settings/ai",
            json={
                "api_key": "AIzaSyTestSecretKey1234567890",
                "model": "gemini-2.5-flash",
                "enable_search_grounding": True,
            },
        )
        assert updated.status_code == 200
        ub = updated.json()
        assert ub["configured"] is True
        assert ub["masked_api_key"] == "AIza...7890"
        assert ub["model"] == "gemini-2.5-flash"
        assert ub["enable_search_grounding"] is True

        # Updating only grounding preserves existing key
        patched = client.put(
            "/api/v1/settings/ai",
            json={"enable_search_grounding": False},
        )
        assert patched.status_code == 200
        assert patched.json()["configured"] is True
        assert patched.json()["masked_api_key"] == "AIza...7890"
        assert patched.json()["enable_search_grounding"] is False

        # Empty string clears key
        cleared = client.put("/api/v1/settings/ai", json={"api_key": ""})
        assert cleared.status_code == 200
        assert cleared.json()["configured"] is False

    def test_gemini_unknown_dish_estimate_and_cache_hit(self, client: TestClient) -> None:
        client.put(
            "/api/v1/settings/ai",
            json={"api_key": "AIzaSyMockKeyForTesting9999", "model": "gemini-2.5-flash"},
        )

        mock_gemini_response = {
            "candidates": [
                {
                    "content": {
                        "parts": [
                            {
                                "text": """```json
{
  "ai_note_tr": "Gaziantep usulü 1 kase beyran çorbası için ortalama besin değerleri tahmin edildi.",
  "meals": [
    {
      "name": "Beyran Çorbası",
      "is_composite": true,
      "icon_key": "ic_food_meat",
      "quantity": 1.0,
      "unit": "kase",
      "grams": 320.0,
      "nutrition": {
        "calories": 410.0, "protein_g": 28.0, "carbs_g": 24.0, "fat_g": 22.0,
        "fiber_g": 0.5, "sugar_g": 0.8, "sodium_mg": 850.0, "calcium_mg": 35.0,
        "iron_mg": 2.9, "vitamin_c_mg": 2.0, "vitamin_d_mcg": 0.2, "vitamin_b12_mcg": 2.1
      },
      "ingredients": [
        {
          "name": "Kuzu Gerdan Eti",
          "icon_key": "ic_food_meat",
          "quantity": 110.0,
          "unit": "g",
          "grams": 110.0,
          "nutrition": {
            "calories": 265.0, "protein_g": 25.0, "carbs_g": 0.0, "fat_g": 18.0,
            "fiber_g": 0.0, "sugar_g": 0.0, "sodium_mg": 75.0, "calcium_mg": 18.0,
            "iron_mg": 2.3, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.1, "vitamin_b12_mcg": 2.1
          }
        },
        {
          "name": "Pirinç",
          "icon_key": "ic_food_bread",
          "quantity": 80.0,
          "unit": "g",
          "grams": 80.0,
          "nutrition": {
            "calories": 104.0, "protein_g": 2.2, "carbs_g": 22.8, "fat_g": 0.2,
            "fiber_g": 0.3, "sugar_g": 0.1, "sodium_mg": 2.0, "calcium_mg": 8.0,
            "iron_mg": 0.4, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.0, "vitamin_b12_mcg": 0.0
          }
        },
        {
          "name": "Tereyağı & İç Yağı",
          "icon_key": "ic_food_oil",
          "quantity": 5.0,
          "unit": "g",
          "grams": 5.0,
          "nutrition": {
            "calories": 36.0, "protein_g": 0.0, "carbs_g": 0.0, "fat_g": 4.0,
            "fiber_g": 0.0, "sugar_g": 0.0, "sodium_mg": 30.0, "calcium_mg": 1.0,
            "iron_mg": 0.0, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.05, "vitamin_b12_mcg": 0.0
          }
        }
      ]
    }
  ]
}
```"""
                            }
                        ]
                    }
                }
            ]
        }

        with patch(
            "app.services.gemini_parser._call_gemini_generate",
            return_value=mock_gemini_response,
        ) as mock_call:
            # First call hits Gemini and caches result
            r1 = client.post(
                "/api/v1/meals/parse",
                json={"text": "1 kase beyran çorbası içtim", "save": False},
            )
            assert r1.status_code == 200
            b1 = r1.json()
            assert b1["parser_source"] == "gemini"
            assert b1["gemini_configured"] is True
            assert b1["unrecognized_items"] == []
            assert len(b1["parsed_meals"]) == 1
            meal = b1["parsed_meals"][0]
            assert meal["name"] == "Beyran Çorbası"
            assert meal["is_composite"] is True
            assert len(meal["ingredients"]) == 3
            assert meal["nutrition"]["calories"] == 405.0  # Exact sum: 265 + 104 + 36
            assert mock_call.call_count == 1

            # Second identical call hits SQLite AiRecipeCache with zero API calls
            r2 = client.post(
                "/api/v1/meals/parse",
                json={"text": "1 kase beyran çorbası içtim", "save": False},
            )
            assert r2.status_code == 200
            b2 = r2.json()
            assert b2["parser_source"] == "ai_cache"
            assert b2["parsed_meals"][0]["name"] == "Beyran Çorbası"
            assert mock_call.call_count == 1

            # Cached recipe count reflected in settings
            st = client.get("/api/v1/settings/ai").json()
            assert st["cached_recipes_count"] == 1

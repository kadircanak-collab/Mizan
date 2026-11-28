"""Automated tests for composite meals, simple foods, CRUD, day grouping, templates, and food catalog."""

from fastapi.testclient import TestClient
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.models import MealIngredient
from app.services.nutrition import NUTRIENT_DECIMALS


def _find_food_id(client: TestClient, exact_name: str) -> int:
    resp = client.get("/api/v1/foods", params={"q": exact_name, "limit": 20})
    assert resp.status_code == 200
    for item in resp.json()["items"]:
        if item["name_tr"] == exact_name:
            return item["id"]
    raise AssertionError(f"Seeded food not found: {exact_name}")


class TestCompositeMealAndSimpleFoodCrud:
    """Verify composite ingredient aggregation, simple foods, PUT recalc, and DELETE cascade."""

    def test_composite_sucuklu_yumurta_exact_aggregation(self, client: TestClient) -> None:
        egg_id = _find_food_id(client, "Yumurta")
        sucuk_id = _find_food_id(client, "Dana Sucuk")
        olive_oil_id = _find_food_id(client, "Zeytinyağı")

        resp = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": True,
                "name": "Sucuklu Yumurta",
                "ingredients": [
                    {"food_item_id": egg_id, "quantity": 2, "unit": "adet"},
                    {"food_item_id": sucuk_id, "quantity": 50, "unit": "g"},
                    {"food_item_id": olive_oil_id, "quantity": 1, "unit": "yemek kaşığı"},
                ],
            },
        )
        assert resp.status_code == 201
        meal = resp.json()

        assert meal["is_composite"] is True
        assert meal["name"] == "Sucuklu Yumurta"
        assert meal["icon_key"] == "ic_food_egg"
        assert meal["grams"] == 173.5
        assert len(meal["ingredients"]) == 3

        # Verify exact sum of calories, macros, and all 8 micronutrients without float drift
        for field, decimals in NUTRIENT_DECIMALS.items():
            expected = round(
                sum(ing["nutrition"][field] for ing in meal["ingredients"]),
                decimals,
            )
            assert meal["nutrition"][field] == expected, (
                f"Mismatch on {field}: meal={meal['nutrition'][field]} vs sum={expected}"
            )

        assert meal["nutrition"]["calories"] == 442.6
        assert meal["nutrition"]["protein_g"] == 23.7
        assert meal["nutrition"]["carbs_g"] == 1.6
        assert meal["nutrition"]["fat_g"] == 37.8
        assert meal["nutrition"]["sodium_mg"] == 781.5
        assert meal["nutrition"]["calcium_mg"] == 70.7
        assert meal["nutrition"]["iron_mg"] == 3.06
        assert meal["nutrition"]["vitamin_d_mcg"] == 2.35
        assert meal["nutrition"]["vitamin_b12_mcg"] == 1.88

    def test_simple_foods_beyaz_peynir_and_siyah_zeytin(self, client: TestClient) -> None:
        cheese_id = _find_food_id(client, "Beyaz Peynir")
        olive_id = _find_food_id(client, "Siyah Zeytin")

        cheese_resp = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": False,
                "food_item_id": cheese_id,
                "quantity": 40,
                "unit": "g",
            },
        )
        assert cheese_resp.status_code == 201
        cheese = cheese_resp.json()
        assert cheese["is_composite"] is False
        assert cheese["ingredients"] == []
        assert cheese["icon_key"] == "ic_food_cheese"
        assert cheese["grams"] == 40.0
        assert cheese["nutrition"]["calories"] == 105.6
        assert cheese["nutrition"]["calcium_mg"] == 197.2

        olive_resp = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": False,
                "food_item_id": olive_id,
                "quantity": 6,
                "unit": "adet",
            },
        )
        assert olive_resp.status_code == 201
        olive = olive_resp.json()
        assert olive["is_composite"] is False
        assert olive["ingredients"] == []
        assert olive["icon_key"] == "ic_food_olive"
        assert olive["grams"] == 24.0
        assert olive["nutrition"]["calories"] == 27.6
        assert olive["nutrition"]["fiber_g"] == 0.8

    def test_put_meal_recalculates_and_delete_cascades_ingredients(
        self,
        client: TestClient,
        db_session: Session,
    ) -> None:
        egg_id = _find_food_id(client, "Yumurta")
        sucuk_id = _find_food_id(client, "Dana Sucuk")
        oil_id = _find_food_id(client, "Zeytinyağı")

        created = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": True,
                "name": "Sucuklu Yumurta",
                "ingredients": [
                    {"food_item_id": egg_id, "quantity": 2, "unit": "adet"},
                    {"food_item_id": sucuk_id, "quantity": 50, "unit": "g"},
                    {"food_item_id": oil_id, "quantity": 1, "unit": "yemek kaşığı"},
                ],
            },
        ).json()
        meal_id = created["id"]

        # Update sucuk 50g -> 70g (+66.4 kcal) and rename
        upd_resp = client.put(
            f"/api/v1/meals/{meal_id}",
            json={
                "name": "Bol Sucuklu Yumurta",
                "meal_type": "lunch",
                "ingredients": [
                    {"food_item_id": egg_id, "quantity": 2, "unit": "adet"},
                    {"food_item_id": sucuk_id, "quantity": 70, "unit": "g"},
                    {"food_item_id": oil_id, "quantity": 1, "unit": "yemek kaşığı"},
                ],
            },
        )
        assert upd_resp.status_code == 200
        updated = upd_resp.json()
        assert updated["name"] == "Bol Sucuklu Yumurta"
        assert updated["meal_type"] == "lunch"
        assert updated["grams"] == 193.5
        assert updated["nutrition"]["calories"] == 509.0
        for field, decimals in NUTRIENT_DECIMALS.items():
            assert updated["nutrition"][field] == round(
                sum(i["nutrition"][field] for i in updated["ingredients"]),
                decimals,
            )

        # Delete meal and confirm child MealIngredient rows are cascade-deleted
        del_resp = client.delete(f"/api/v1/meals/{meal_id}")
        assert del_resp.status_code == 200
        assert del_resp.json() == {"deleted": True, "id": meal_id}

        remaining_ings = db_session.scalars(
            select(MealIngredient).where(MealIngredient.meal_entry_id == meal_id)
        ).all()
        assert remaining_ings == []

        # Deleting again returns 404
        assert client.delete(f"/api/v1/meals/{meal_id}").status_code == 404

    def test_kg_and_lt_units_scale_stored_quantity_in_meals_and_templates(
        self,
        client: TestClient,
    ) -> None:
        """Regression test for QA-BE-02: kg->g and lt->ml must scale stored quantity by 1000x."""
        chicken_id = _find_food_id(client, "Tavuk Göğsü (Izgara)")
        milk_id = _find_food_id(client, "Süt (Yarım Yağlı)")

        # Simple food with kg
        kg_resp = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "dinner",
                "is_composite": False,
                "food_item_id": chicken_id,
                "quantity": 0.5,
                "unit": "kg",
            },
        )
        assert kg_resp.status_code == 201
        kg_meal = kg_resp.json()
        assert kg_meal["unit"] == "g"
        assert kg_meal["quantity"] == 500.0
        assert kg_meal["grams"] == 500.0
        assert kg_meal["nutrition"]["calories"] == 825.0

        # PUT simple food updating to lt
        upd_resp = client.put(
            f"/api/v1/meals/{kg_meal['id']}",
            json={
                "food_item_id": milk_id,
                "quantity": 0.25,
                "unit": "lt",
            },
        )
        assert upd_resp.status_code == 200
        lt_meal = upd_resp.json()
        assert lt_meal["unit"] == "ml"
        assert lt_meal["quantity"] == 250.0
        assert lt_meal["grams"] == 250.0

        # Template ingredient with kg
        tpl_resp = client.post(
            "/api/v1/templates",
            json={
                "name": "Toplu Tavuk Hazırlığı",
                "default_meal_type": "lunch",
                "ingredients": [
                    {"food_item_id": chicken_id, "quantity": 1.0, "unit": "kg"},
                ],
            },
        )
        assert tpl_resp.status_code == 201
        tpl = tpl_resp.json()
        assert tpl["ingredients"][0]["unit"] == "g"
        assert tpl["ingredients"][0]["quantity"] == 1000.0
        assert tpl["ingredients"][0]["grams"] == 1000.0

    def test_put_toggling_composite_to_simple_clears_ingredients_and_tea_bardak_is_100g(
        self,
        client: TestClient,
        db_session: Session,
    ) -> None:
        """Regression tests for QA-BE-05 and QA-BE-06."""
        egg_id = _find_food_id(client, "Yumurta")
        tea_id = _find_food_id(client, "Türk Çayı (Şekersiz)")

        comp = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": True,
                "name": "Omlet",
                "ingredients": [{"food_item_id": egg_id, "quantity": 2, "unit": "adet"}],
            },
        ).json()
        assert len(comp["ingredients"]) == 1

        converted = client.put(
            f"/api/v1/meals/{comp['id']}",
            json={
                "is_composite": False,
                "food_item_id": egg_id,
                "quantity": 1,
                "unit": "adet",
            },
        )
        assert converted.status_code == 200
        assert converted.json()["is_composite"] is False
        assert converted.json()["ingredients"] == []
        remaining = db_session.scalars(
            select(MealIngredient).where(MealIngredient.meal_entry_id == comp["id"])
        ).all()
        assert remaining == []

        # Türk Çayı "bardak" resolves to food-specific 100g (not 200g "su bardağı")
        tea_resp = client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": False,
                "food_item_id": tea_id,
                "quantity": 1,
                "unit": "bardak",
            },
        )
        assert tea_resp.status_code == 201
        assert tea_resp.json()["grams"] == 100.0


class TestDailySummaryAndHistory:
    """Verify day-by-day isolation, slot grouping, and 7-day adherence history."""

    def test_day_isolation_and_meal_slot_grouping(self, client: TestClient) -> None:
        cheese_id = _find_food_id(client, "Beyaz Peynir")
        olive_id = _find_food_id(client, "Siyah Zeytin")
        chicken_id = _find_food_id(client, "Tavuk Göğsü (Izgara)")

        client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": False,
                "food_item_id": cheese_id,
                "quantity": 40,
                "unit": "g",
            },
        )
        client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "lunch",
                "is_composite": False,
                "food_item_id": chicken_id,
                "quantity": 200,
                "unit": "g",
            },
        )
        # Different date must stay isolated
        client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-25",
                "meal_type": "breakfast",
                "is_composite": False,
                "food_item_id": olive_id,
                "quantity": 6,
                "unit": "adet",
            },
        )

        day26 = client.get("/api/v1/days/2026-11-26").json()
        assert day26["log_date"] == "2026-11-26"
        assert len(day26["meals_by_type"]["breakfast"]) == 1
        assert len(day26["meals_by_type"]["lunch"]) == 1
        assert day26["meals_by_type"]["dinner"] == []
        assert day26["meals_by_type"]["snack"] == []
        assert day26["meal_type_calories"]["breakfast"] == 105.6
        assert day26["meal_type_calories"]["lunch"] == 330.0
        assert day26["totals"]["calories"] == 435.6
        assert len(day26["micronutrients"]) == 8

        day25 = client.get("/api/v1/days/2026-11-25").json()
        assert day25["totals"]["calories"] == 27.6
        assert len(day25["meals_by_type"]["breakfast"]) == 1

    def test_seven_day_history_chronological_order(self, client: TestClient) -> None:
        chicken_id = _find_food_id(client, "Tavuk Göğsü (Izgara)")
        # Default profile target is 2195.1 kcal; 60%..90% is 1317.1..1975.6 kcal
        # Log 1000g chicken = 1650 kcal on 2026-11-24 -> ideal_deficit
        client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-24",
                "meal_type": "dinner",
                "is_composite": False,
                "food_item_id": chicken_id,
                "quantity": 1000,
                "unit": "g",
            },
        )

        hist_resp = client.get(
            "/api/v1/days/history",
            params={"end_date": "2026-11-26", "days": 7},
        )
        assert hist_resp.status_code == 200
        hist = hist_resp.json()
        assert hist["start_date"] == "2026-11-20"
        assert hist["end_date"] == "2026-11-26"
        assert hist["days_count"] == 7
        assert len(hist["days"]) == 7
        assert [d["log_date"] for d in hist["days"]] == [
            "2026-11-20",
            "2026-11-21",
            "2026-11-22",
            "2026-11-23",
            "2026-11-24",
            "2026-11-25",
            "2026-11-26",
        ]
        assert hist["days_on_target"] == 1
        day24 = next(d for d in hist["days"] if d["log_date"] == "2026-11-24")
        assert day24["consumed_kcal"] == 1650.0
        assert day24["light_status"] == "ideal_deficit"
        assert day24["meal_count"] == 1

    def test_invalid_date_returns_422(self, client: TestClient) -> None:
        assert client.get("/api/v1/days/26-11-2026").status_code == 422
        assert client.get("/api/v1/days/2026-02-30").status_code == 422
        assert client.get("/api/v1/days/history", params={"end_date": "invalid"}).status_code == 422


class TestSavedMealTemplates:
    """Verify creating templates (from ingredients & source_meal_id), applying with servings, and deleting."""

    def test_template_lifecycle_and_servings_scaling(self, client: TestClient) -> None:
        egg_id = _find_food_id(client, "Yumurta")
        sucuk_id = _find_food_id(client, "Dana Sucuk")
        oil_id = _find_food_id(client, "Zeytinyağı")

        # Option A: Create from ingredients
        tpl_resp = client.post(
            "/api/v1/templates",
            json={
                "name": "Benim Sucuklu Yumurtam",
                "default_meal_type": "breakfast",
                "ingredients": [
                    {"food_item_id": egg_id, "quantity": 2, "unit": "adet"},
                    {"food_item_id": sucuk_id, "quantity": 50, "unit": "g"},
                    {"food_item_id": oil_id, "quantity": 1, "unit": "yemek kaşığı"},
                ],
            },
        )
        assert tpl_resp.status_code == 201
        tpl = tpl_resp.json()
        assert tpl["name"] == "Benim Sucuklu Yumurtam"
        assert tpl["icon_key"] == "ic_food_egg"
        assert tpl["nutrition"]["calories"] == 442.6
        assert len(tpl["ingredients"]) == 3

        # Apply with servings=1.5 onto 2026-11-27
        apply_resp = client.post(
            f"/api/v1/templates/{tpl['id']}/apply",
            json={
                "log_date": "2026-11-27",
                "meal_type": "breakfast",
                "servings": 1.5,
            },
        )
        assert apply_resp.status_code == 201
        applied = apply_resp.json()
        assert applied["is_composite"] is True
        assert applied["log_date"] == "2026-11-27"
        assert applied["quantity"] == 1.5
        assert applied["grams"] == round(sum(i["grams"] for i in applied["ingredients"]), 1)
        for field, decimals in NUTRIENT_DECIMALS.items():
            assert applied["nutrition"][field] == round(
                sum(i["nutrition"][field] for i in applied["ingredients"]),
                decimals,
            )
        assert abs(applied["nutrition"]["calories"] - 663.9) <= 0.1

        # Option B: Clone existing meal via source_meal_id
        clone_resp = client.post(
            "/api/v1/templates",
            json={
                "source_meal_id": applied["id"],
                "name": "Büyük Porsiyon Sucuklu Yumurta",
            },
        )
        assert clone_resp.status_code == 201
        cloned = clone_resp.json()
        assert cloned["name"] == "Büyük Porsiyon Sucuklu Yumurta"
        assert cloned["nutrition"]["calories"] == applied["nutrition"]["calories"]

        # List templates returns both
        list_resp = client.get("/api/v1/templates")
        assert list_resp.status_code == 200
        assert len(list_resp.json()) == 2

        # Delete template
        del_resp = client.delete(f"/api/v1/templates/{tpl['id']}")
        assert del_resp.status_code == 200
        assert del_resp.json() == {"deleted": True, "id": tpl["id"]}
        assert client.delete(f"/api/v1/templates/{tpl['id']}").status_code == 404


class TestFoodCatalogAndErrors:
    """Verify Turkish/ASCII folded search, custom food creation, duplicates, and error codes."""

    def test_turkish_ascii_folded_search(self, client: TestClient) -> None:
        kasar_resp = client.get("/api/v1/foods", params={"q": "kasar"})
        assert kasar_resp.status_code == 200
        names = [i["name_tr"] for i in kasar_resp.json()["items"]]
        assert "Kaşar Peyniri" in names

        oil_resp = client.get("/api/v1/foods", params={"q": "zeytinyagi"})
        assert oil_resp.status_code == 200
        oil_names = [i["name_tr"] for i in oil_resp.json()["items"]]
        assert "Zeytinyağı" in oil_names

    def test_custom_food_create_201_and_duplicate_409(self, client: TestClient) -> None:
        payload = {
            "name_tr": "Ev Yapımı Granola",
            "aliases": ["granola", "yulaflı granola"],
            "category": "grain",
            "icon_key": "ic_food_bread",
            "nutrition_per_100g": {
                "calories": 445.0,
                "protein_g": 11.5,
                "carbs_g": 58.0,
                "fat_g": 18.0,
                "fiber_g": 7.5,
                "sugar_g": 14.0,
                "sodium_mg": 35.0,
                "calcium_mg": 65.0,
                "iron_mg": 3.1,
                "vitamin_c_mg": 0.0,
                "vitamin_d_mcg": 0.0,
                "vitamin_b12_mcg": 0.0,
            },
            "default_unit": "yemek kaşığı",
            "unit_grams_map": {"g": 1.0, "yemek kaşığı": 15.0, "kase": 45.0},
        }
        create_resp = client.post("/api/v1/foods", json=payload)
        assert create_resp.status_code == 201
        food = create_resp.json()
        assert food["is_custom"] is True
        assert food["name_tr"] == "Ev Yapımı Granola"

        # Fetch by ID
        get_resp = client.get(f"/api/v1/foods/{food['id']}")
        assert get_resp.status_code == 200
        assert get_resp.json()["name_tr"] == "Ev Yapımı Granola"

        # Duplicate name_tr -> 409 Conflict
        dup_resp = client.post("/api/v1/foods", json=payload)
        assert dup_resp.status_code == 409

    def test_error_codes_404_and_422(self, client: TestClient) -> None:
        assert client.get("/api/v1/foods/999999").status_code == 404
        assert client.put("/api/v1/meals/999999", json={"name": "Test"}).status_code == 404
        assert client.post(
            "/api/v1/templates/999999/apply",
            json={"log_date": "2026-11-26", "meal_type": "breakfast", "servings": 1.0},
        ).status_code == 404

        # Composite meal without ingredients -> 422
        assert client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": True,
                "name": "Boş Yemek",
                "ingredients": [],
            },
        ).status_code == 422

        # Simple food referencing nonexistent food_item_id -> 404
        assert client.post(
            "/api/v1/meals",
            json={
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "is_composite": False,
                "food_item_id": 999999,
                "quantity": 1,
                "unit": "adet",
            },
        ).status_code == 404

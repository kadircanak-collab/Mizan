"""Automated tests for Turkish natural language meal parser and POST /api/v1/meals/parse."""

import pytest
from fastapi.testclient import TestClient

from app.services.nlp_parser import ascii_fold_tr, turkish_lower, turkish_title
from app.services.nutrition import NUTRIENT_DECIMALS, infer_composite_icon_key


class TestTurkishTextUtilities:
    """Verify Turkish dotted/dotless I casing, ASCII folding, and icon inference."""

    def test_turkish_lower_and_title(self) -> None:
        assert turkish_lower("ISPANAKLI İZGARA") == "ıspanaklı izgara"
        assert turkish_title("sucuklu yumurta") == "Sucuklu Yumurta"
        assert turkish_title("ıspanak çorbası") == "Ispanak Çorbası"
        assert turkish_title("izgara tavuk") == "İzgara Tavuk"

    def test_ascii_fold_tr_handles_all_turkish_chars(self) -> None:
        assert ascii_fold_tr("ÇĞIİÖŞÜ çğıiöşü") == "cgiiosu cgiiosu"
        assert ascii_fold_tr("Kaşar Peyniri") == "kasar peyniri"
        assert ascii_fold_tr("Zeytinyağı") == "zeytinyagi"

    def test_infer_composite_icon_key_handles_turkish_uppercase_dotted_i(self) -> None:
        """Regression test for QA-BE-04."""
        assert infer_composite_icon_key("İÇECEK KARIŞIMI") == "ic_food_drink"
        assert infer_composite_icon_key("ISPANAKLI BÖREK") == "ic_food_vegetable"


class TestCompositeMealParsing:
    """Verify colon, natural Turkish 'içinde ... var', and parentheses composite syntaxes."""

    def test_composite_colon_syntax_sucuklu_yumurta(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yemek kaşığı zeytinyağı",
                "log_date": "2026-11-26",
                "meal_type": "breakfast",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["parser_source"] == "deterministic"
        assert body["saved"] is False
        assert body["saved_meal_ids"] == []
        assert body["unrecognized_items"] == []
        assert len(body["parsed_meals"]) == 1

        meal = body["parsed_meals"][0]
        assert meal["is_composite"] is True
        assert meal["name"] == "Sucuklu Yumurta"
        assert meal["icon_key"] == "ic_food_egg"
        assert meal["grams"] == 173.5
        assert meal["nutrition"]["calories"] == 442.6
        assert [i["name"] for i in meal["ingredients"]] == [
            "Yumurta",
            "Dana Sucuk",
            "Zeytinyağı",
        ]
        for field, decimals in NUTRIENT_DECIMALS.items():
            assert meal["nutrition"][field] == round(
                sum(i["nutrition"][field] for i in meal["ingredients"]),
                decimals,
            )

    def test_composite_natural_turkish_icinde_syntax(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "Sucuklu yumurta yaptım içinde 2 adet yumurta 50 gr sucuk 1 yk tereyağı var",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["unrecognized_items"] == []
        assert len(body["parsed_meals"]) == 1

        meal = body["parsed_meals"][0]
        assert meal["is_composite"] is True
        assert meal["name"] == "Sucuklu Yumurta"
        assert [i["name"] for i in meal["ingredients"]] == [
            "Yumurta",
            "Dana Sucuk",
            "Tereyağı",
        ]
        assert meal["ingredients"][0]["quantity"] == 2.0
        assert meal["ingredients"][0]["unit"] == "adet"
        assert meal["ingredients"][1]["quantity"] == 50.0
        assert meal["ingredients"][1]["unit"] == "g"
        assert meal["ingredients"][2]["quantity"] == 1.0
        assert meal["ingredients"][2]["unit"] == "yemek kaşığı"
        assert meal["ingredients"][2]["grams"] == 14.0

    def test_composite_parentheses_syntax_yulaf_lapasi(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "Yulaf lapası (50g yulaf ezmesi, 200ml süt, 1 muz)",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["unrecognized_items"] == []
        assert len(body["parsed_meals"]) == 1

        meal = body["parsed_meals"][0]
        assert meal["is_composite"] is True
        assert meal["name"] == "Yulaf Lapası"
        assert meal["icon_key"] == "ic_food_bread"
        assert [i["name"] for i in meal["ingredients"]] == [
            "Yulaf Ezmesi",
            "Süt (Yarım Yağlı)",
            "Muz",
        ]
        assert meal["ingredients"][0]["grams"] == 50.0
        assert meal["ingredients"][1]["grams"] == 206.0  # 200 ml * 1.03 g/ml
        assert meal["ingredients"][2]["grams"] == 115.0


class TestSimpleFoodsFractionsAndEdgeCases:
    """Verify multi-item simple foods, Turkish fractions/decimals, unknown foods, and save=true."""

    def test_multi_item_simple_foods(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "40g beyaz peynir ve 6 adet siyah zeytin, 1 dilim tam buğday ekmek",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["unrecognized_items"] == []
        assert len(body["parsed_meals"]) == 3

        by_name = {m["name"]: m for m in body["parsed_meals"]}
        assert by_name["Beyaz Peynir"]["is_composite"] is False
        assert by_name["Beyaz Peynir"]["icon_key"] == "ic_food_cheese"
        assert by_name["Beyaz Peynir"]["grams"] == 40.0

        assert by_name["Siyah Zeytin"]["is_composite"] is False
        assert by_name["Siyah Zeytin"]["icon_key"] == "ic_food_olive"
        assert by_name["Siyah Zeytin"]["grams"] == 24.0

        assert by_name["Tam Buğday Ekmeği"]["is_composite"] is False
        assert by_name["Tam Buğday Ekmeği"]["icon_key"] == "ic_food_bread"
        assert by_name["Tam Buğday Ekmeği"]["grams"] == 30.0

    @pytest.mark.parametrize(
        ("text", "expected_food", "expected_qty", "expected_grams"),
        [
            ("yarım avokado", "Avokado", 0.5, 75.0),
            ("çeyrek simit", "Simit", 0.25, 25.0),
            ("1,5 dilim tam buğday ekmek", "Tam Buğday Ekmeği", 1.5, 45.0),
            ("1 buçuk su bardağı süt", "Süt (Yarım Yağlı)", 1.5, 300.0),
            ("2 çay kaşığı zeytinyağı", "Zeytinyağı", 2.0, 9.0),
        ],
    )
    def test_turkish_fractions_decimals_and_units(
        self,
        client: TestClient,
        text: str,
        expected_food: str,
        expected_qty: float,
        expected_grams: float,
    ) -> None:
        resp = client.post("/api/v1/meals/parse", json={"text": text, "save": False})
        assert resp.status_code == 200
        body = resp.json()
        assert body["unrecognized_items"] == []
        assert len(body["parsed_meals"]) == 1
        meal = body["parsed_meals"][0]
        assert meal["name"] == expected_food
        assert meal["quantity"] == expected_qty
        assert meal["grams"] == expected_grams

    def test_unrecognized_items_reported_cleanly(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "40g beyaz peynir ve 100g uzaylı iksiri",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert len(body["parsed_meals"]) == 1
        assert body["parsed_meals"][0]["name"] == "Beyaz Peynir"
        assert any("uzaylı iksiri" in u.lower() for u in body["unrecognized_items"])

    def test_comma_without_space_before_digit_regression(self, client: TestClient) -> None:
        """Regression test for QA-BE-01: comma immediately followed by digit must split items."""
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "2 yumurta,50g sucuk",
                "save": False,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["unrecognized_items"] == []
        assert len(body["parsed_meals"]) == 2
        assert [m["name"] for m in body["parsed_meals"]] == ["Yumurta", "Dana Sucuk"]

        comp_resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "Sucuklu yumurta: 2 yumurta,50g sucuk,1 yk zeytinyağı",
                "save": False,
            },
        )
        assert comp_resp.status_code == 200
        comp_body = comp_resp.json()
        assert comp_body["unrecognized_items"] == []
        assert len(comp_body["parsed_meals"]) == 1
        assert len(comp_body["parsed_meals"][0]["ingredients"]) == 3

    def test_number_word_prefix_not_stripped_without_word_boundary(
        self,
        client: TestClient,
    ) -> None:
        """Regression test for QA-BE-03: words starting with 'üç'/'beş'/'bir' keep intact."""
        resp = client.post(
            "/api/v1/meals/parse",
            json={"text": "beşamel sos", "save": False},
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["parsed_meals"] == []
        assert body["unrecognized_items"] == ["beşamel sos"]

    def test_parse_with_save_true_persists_to_database(self, client: TestClient) -> None:
        resp = client.post(
            "/api/v1/meals/parse",
            json={
                "text": "Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yemek kaşığı zeytinyağı",
                "log_date": "2026-11-28",
                "meal_type": "breakfast",
                "save": True,
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["saved"] is True
        assert len(body["saved_meal_ids"]) == 1

        # Verify persisted in daily summary
        day = client.get("/api/v1/days/2026-11-28").json()
        assert len(day["meals_by_type"]["breakfast"]) == 1
        persisted = day["meals_by_type"]["breakfast"][0]
        assert persisted["id"] == body["saved_meal_ids"][0]
        assert persisted["is_composite"] is True
        assert persisted["nutrition"]["calories"] == 442.6
        assert len(persisted["ingredients"]) == 3

"""Mathematical accuracy tests for Mifflin-St Jeor BMR, TDEE, Calorie Light & Profile API."""

import pytest
from fastapi.testclient import TestClient

from app.schemas import ActivityLevel, LightStatus, NutritionTotals, Sex
from app.services.metabolism import (
    ACTIVITY_MULTIPLIERS,
    MIN_SAFE_KCAL_BY_SEX,
    calculate_bmr,
    calculate_macro_targets,
    calculate_tdee,
    compute_calorie_status,
    compute_metabolism,
    compute_micronutrient_progress,
)


class TestMifflinStJeorAndTdee:
    """Verify exact BMR, TDEE multipliers, safe floor clamping, and macro split."""

    def test_bmr_male_exact(self) -> None:
        # 10*78 + 6.25*175 - 5*28 + 5 = 1738.75 -> Python banker's round to 1738.8
        bmr = calculate_bmr(weight_kg=78.0, height_cm=175.0, age=28, sex=Sex.MALE)
        assert bmr == 1738.8

    def test_bmr_female_exact(self) -> None:
        # 10*60 + 6.25*160 - 5*30 - 161 = 1289.0
        bmr = calculate_bmr(weight_kg=60.0, height_cm=160.0, age=30, sex=Sex.FEMALE)
        assert bmr == 1289.0

    def test_bmr_sex_difference_is_166_kcal(self) -> None:
        male_bmr = calculate_bmr(weight_kg=70.0, height_cm=170.0, age=30, sex=Sex.MALE)
        female_bmr = calculate_bmr(weight_kg=70.0, height_cm=170.0, age=30, sex=Sex.FEMALE)
        assert round(male_bmr - female_bmr, 1) == 166.0

    @pytest.mark.parametrize(
        ("activity_level", "expected_multiplier", "expected_tdee"),
        [
            (ActivityLevel.SEDENTARY, 1.2, 2040.0),
            (ActivityLevel.LIGHT, 1.375, 2337.5),
            (ActivityLevel.MODERATE, 1.55, 2635.0),
            (ActivityLevel.ACTIVE, 1.725, 2932.5),
            (ActivityLevel.VERY_ACTIVE, 1.9, 3230.0),
        ],
    )
    def test_all_five_activity_multipliers(
        self,
        activity_level: ActivityLevel,
        expected_multiplier: float,
        expected_tdee: float,
    ) -> None:
        assert ACTIVITY_MULTIPLIERS[activity_level] == expected_multiplier
        tdee, mult = calculate_tdee(1700.0, activity_level)
        assert mult == expected_multiplier
        assert tdee == expected_tdee

    def test_safe_floor_clamping_female_1200(self) -> None:
        result = compute_metabolism(
            age=30,
            height_cm=160.0,
            weight_kg=60.0,
            sex=Sex.FEMALE,
            activity_level=ActivityLevel.SEDENTARY,
            target_deficit_kcal=700.0,
        )
        assert result.bmr == 1289.0
        assert result.tdee == 1546.8
        assert result.raw_target == 846.8
        assert result.min_safe_kcal == MIN_SAFE_KCAL_BY_SEX[Sex.FEMALE] == 1200.0
        assert result.daily_calorie_target == 1200.0
        assert result.effective_deficit_kcal == 346.8
        assert result.safety_warning is True
        assert result.safety_warning_message_tr is not None
        assert "1200 kcal" in result.safety_warning_message_tr
        assert result.macro_targets.protein_g == 75.0
        assert result.macro_targets.carbs_g == 135.0
        assert result.macro_targets.fat_g == 40.0

    def test_safe_floor_clamping_male_1500(self) -> None:
        result = compute_metabolism(
            age=60,
            height_cm=160.0,
            weight_kg=55.0,
            sex=Sex.MALE,
            activity_level=ActivityLevel.SEDENTARY,
            target_deficit_kcal=500.0,
        )
        # BMR = 550 + 1000 - 300 + 5 = 1255.0; TDEE = 1506.0; raw = 1006.0
        assert result.bmr == 1255.0
        assert result.tdee == 1506.0
        assert result.raw_target == 1006.0
        assert result.min_safe_kcal == MIN_SAFE_KCAL_BY_SEX[Sex.MALE] == 1500.0
        assert result.daily_calorie_target == 1500.0
        assert result.effective_deficit_kcal == 6.0
        assert result.safety_warning is True
        assert result.safety_warning_message_tr is not None
        assert "1500 kcal" in result.safety_warning_message_tr

    def test_macro_targets_25_45_30_split(self) -> None:
        macros = calculate_macro_targets(2195.1)
        assert macros.protein_g == 137.2
        assert macros.carbs_g == 246.9
        assert macros.fat_g == 73.2


class TestCalorieLightTransitions:
    """Verify every Calorie Light boundary condition and Turkish status copy."""

    @pytest.mark.parametrize(
        (
            "consumed",
            "expected_status",
            "expected_remaining",
            "expected_excess",
            "expected_message",
        ),
        [
            (0.0, LightStatus.UNDER_MINIMUM, 2000.0, 0.0, "Henüz öğün eklemedin"),
            (1199.9, LightStatus.UNDER_MINIMUM, 800.1, 0.0, "800 kcal açığın kaldı"),
            (1200.0, LightStatus.IDEAL_DEFICIT, 800.0, 0.0, "800 kcal açığın kaldı"),
            (1800.0, LightStatus.IDEAL_DEFICIT, 200.0, 0.0, "200 kcal açığın kaldı"),
            (1802.0, LightStatus.NEAR_TARGET, 198.0, 0.0, "198 kcal açığın kaldı"),
            (2000.0, LightStatus.NEAR_TARGET, 0.0, 0.0, "Günlük hedefine tam ulaştın!"),
            (2180.0, LightStatus.OVER_TARGET, -180.0, 180.0, "180 kcal fazla tükettin"),
            (2000.4, LightStatus.OVER_TARGET, -0.4, 0.4, "0.4 kcal fazla tükettin"),
        ],
    )
    def test_calorie_light_boundaries(
        self,
        consumed: float,
        expected_status: LightStatus,
        expected_remaining: float,
        expected_excess: float,
        expected_message: str,
    ) -> None:
        status = compute_calorie_status(
            daily_calorie_target=2000.0,
            tdee=2500.0,
            target_deficit_kcal=500.0,
            consumed_kcal=consumed,
        )
        assert status.light_status == expected_status
        assert status.remaining_kcal == expected_remaining
        assert status.excess_kcal == expected_excess
        assert status.status_message_tr == expected_message
        assert status.actual_deficit_vs_tdee == round(2500.0 - consumed, 1)

    def test_micronutrient_progress_sex_specific_references(self) -> None:
        totals = NutritionTotals(
            fiber_g=15.0,
            sugar_g=18.0,
            sodium_mg=1150.0,
            calcium_mg=500.0,
            iron_mg=9.0,
            vitamin_c_mg=45.0,
            vitamin_d_mcg=7.5,
            vitamin_b12_mcg=1.2,
        )
        male_micros = {m.key: m for m in compute_micronutrient_progress(totals, Sex.MALE)}
        female_micros = {m.key: m for m in compute_micronutrient_progress(totals, Sex.FEMALE)}

        assert len(male_micros) == 8
        assert male_micros["iron_mg"].daily_reference == 8.0
        assert male_micros["iron_mg"].percent_of_daily == 112.5
        assert female_micros["iron_mg"].daily_reference == 18.0
        assert female_micros["iron_mg"].percent_of_daily == 50.0
        assert male_micros["sugar_g"].is_upper_limit is True
        assert male_micros["sodium_mg"].is_upper_limit is True
        assert male_micros["fiber_g"].is_upper_limit is False


class TestProfileEndpoints:
    """Integration tests for /health, /api/v1/profile, and /api/v1/profile/preview."""

    def test_health_endpoint(self, client: TestClient) -> None:
        resp = client.get("/health")
        assert resp.status_code == 200
        body = resp.json()
        assert body["status"] == "ok"
        assert body["service"] == "mizan-api"
        assert body["version"] == "1.0.0"
        assert body["foods_seeded"] >= 82

    def test_get_default_profile_and_put_updates_onboarding(self, client: TestClient) -> None:
        resp = client.get("/api/v1/profile")
        assert resp.status_code == 200
        default_body = resp.json()
        assert default_body["is_onboarded"] is False
        assert default_body["bmr"] == 1738.8
        assert default_body["tdee"] == 2695.1
        assert default_body["daily_calorie_target"] == 2195.1

        # Update profile (omit goal_type -> auto-derived as maintain for 0 deficit)
        put_resp = client.put(
            "/api/v1/profile",
            json={
                "age": 30,
                "height_cm": 165.0,
                "weight_kg": 62.0,
                "sex": "female",
                "activity_level": "light",
                "target_deficit_kcal": 0.0,
            },
        )
        assert put_resp.status_code == 200
        updated = put_resp.json()
        assert updated["is_onboarded"] is True
        assert updated["goal_type"] == "maintain"
        assert updated["sex"] == "female"
        assert updated["activity_multiplier"] == 1.375
        assert updated["effective_deficit_kcal"] == 0.0

    def test_profile_preview_does_not_mutate_db(self, client: TestClient) -> None:
        before = client.get("/api/v1/profile").json()

        preview_resp = client.post(
            "/api/v1/profile/preview",
            json={
                "age": 30,
                "height_cm": 160.0,
                "weight_kg": 60.0,
                "sex": "female",
                "activity_level": "sedentary",
                "target_deficit_kcal": 700.0,
            },
        )
        assert preview_resp.status_code == 200
        preview = preview_resp.json()
        assert preview["safety_warning"] is True
        assert preview["daily_calorie_target"] == 1200.0
        assert preview["raw_target"] == 846.8

        after = client.get("/api/v1/profile").json()
        assert after["sex"] == before["sex"]
        assert after["weight_kg"] == before["weight_kg"]
        assert after["is_onboarded"] is False

    @pytest.mark.parametrize(
        "invalid_payload",
        [
            {"age": 12, "height_cm": 175.0, "weight_kg": 78.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 500.0},
            {"age": 121, "height_cm": 175.0, "weight_kg": 78.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 500.0},
            {"age": 28, "height_cm": 99.0, "weight_kg": 78.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 500.0},
            {"age": 28, "height_cm": 251.0, "weight_kg": 78.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 500.0},
            {"age": 28, "height_cm": 175.0, "weight_kg": 29.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 500.0},
            {"age": 28, "height_cm": 175.0, "weight_kg": 301.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 500.0},
            {"age": 28, "height_cm": 175.0, "weight_kg": 78.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": 2001.0},
            {"age": 28, "height_cm": 175.0, "weight_kg": 78.0, "sex": "male", "activity_level": "moderate", "target_deficit_kcal": -1501.0},
            {"age": 28, "height_cm": 175.0, "weight_kg": 78.0, "sex": "unknown", "activity_level": "moderate", "target_deficit_kcal": 500.0},
        ],
    )
    def test_profile_validation_bounds_return_422(
        self,
        client: TestClient,
        invalid_payload: dict,
    ) -> None:
        assert client.put("/api/v1/profile", json=invalid_payload).status_code == 422
        assert client.post("/api/v1/profile/preview", json=invalid_payload).status_code == 422

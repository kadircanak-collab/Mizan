"""BMR (Mifflin-St Jeor), TDEE, Calorie Deficit, and Calorie Light calculation engine."""

from app.schemas import (
    ActivityLevel,
    CalorieLightStatus,
    LightStatus,
    MacroTargets,
    MetabolismPreviewResponse,
    MicronutrientProgress,
    NutritionTotals,
    Sex,
)

ACTIVITY_MULTIPLIERS: dict[ActivityLevel, float] = {
    ActivityLevel.SEDENTARY: 1.2,
    ActivityLevel.LIGHT: 1.375,
    ActivityLevel.MODERATE: 1.55,
    ActivityLevel.ACTIVE: 1.725,
    ActivityLevel.VERY_ACTIVE: 1.9,
}

MIN_SAFE_KCAL_BY_SEX: dict[Sex, float] = {
    Sex.MALE: 1500.0,
    Sex.FEMALE: 1200.0,
}

# Balanced default macro distribution: 25% protein (4 kcal/g), 45% carbs (4 kcal/g), 30% fat (9 kcal/g)
MACRO_CALORIE_SPLIT = {
    "protein": (0.25, 4.0),
    "carbs": (0.45, 4.0),
    "fat": (0.30, 9.0),
}

# Daily Reference Values (NIH / EFSA) for the 8 tracked micronutrients
# Format: (field_key, label_tr, unit, male_ref, female_ref, is_upper_limit)
MICRONUTRIENT_SPECS: tuple[tuple[str, str, str, float, float, bool], ...] = (
    ("fiber_g", "Lif", "g", 30.0, 25.0, False),
    ("sugar_g", "Şeker", "g", 36.0, 25.0, True),
    ("sodium_mg", "Sodyum", "mg", 2300.0, 2300.0, True),
    ("calcium_mg", "Kalsiyum", "mg", 1000.0, 1000.0, False),
    ("iron_mg", "Demir", "mg", 8.0, 18.0, False),
    ("vitamin_c_mg", "C Vitamini", "mg", 90.0, 75.0, False),
    ("vitamin_d_mcg", "D Vitamini", "mcg", 15.0, 15.0, False),
    ("vitamin_b12_mcg", "B12 Vitamini", "mcg", 2.4, 2.4, False),
)


def calculate_bmr(
    *,
    weight_kg: float,
    height_cm: float,
    age: int,
    sex: Sex | str,
) -> float:
    """Calculate Basal Metabolic Rate using the Mifflin-St Jeor equation."""
    sex_enum = Sex(sex)
    base = 10.0 * float(weight_kg) + 6.25 * float(height_cm) - 5.0 * int(age)
    offset = 5.0 if sex_enum == Sex.MALE else -161.0
    return round(base + offset, 1)


def calculate_tdee(bmr: float, activity_level: ActivityLevel | str) -> tuple[float, float]:
    """Calculate Total Daily Energy Expenditure and return (tdee, multiplier)."""
    level_enum = ActivityLevel(activity_level)
    multiplier = ACTIVITY_MULTIPLIERS[level_enum]
    return round(bmr * multiplier, 1), multiplier


def calculate_macro_targets(daily_calorie_target: float) -> MacroTargets:
    """Derive balanced protein/carb/fat gram targets from daily calorie target."""
    p_ratio, p_kcal = MACRO_CALORIE_SPLIT["protein"]
    c_ratio, c_kcal = MACRO_CALORIE_SPLIT["carbs"]
    f_ratio, f_kcal = MACRO_CALORIE_SPLIT["fat"]
    return MacroTargets(
        protein_g=round((daily_calorie_target * p_ratio) / p_kcal, 1),
        carbs_g=round((daily_calorie_target * c_ratio) / c_kcal, 1),
        fat_g=round((daily_calorie_target * f_ratio) / f_kcal, 1),
    )


def compute_metabolism(
    *,
    age: int,
    height_cm: float,
    weight_kg: float,
    sex: Sex | str,
    activity_level: ActivityLevel | str,
    target_deficit_kcal: float,
) -> MetabolismPreviewResponse:
    """Compute exact BMR, TDEE, safe daily target, warnings, and macro targets."""
    sex_enum = Sex(sex)
    bmr = calculate_bmr(
        weight_kg=weight_kg,
        height_cm=height_cm,
        age=age,
        sex=sex_enum,
    )
    tdee, multiplier = calculate_tdee(bmr, activity_level)
    min_safe = MIN_SAFE_KCAL_BY_SEX[sex_enum]
    raw_target = round(tdee - float(target_deficit_kcal), 1)
    daily_target = max(min_safe, raw_target)
    safety_warning = raw_target < min_safe
    safety_message = (
        f"Seçtiğin kalori açığı güvenli alt sınırın ({int(min_safe)} kcal) altına düşüyor. "
        f"Günlük hedefin sağlığın için {int(min_safe)} kcal olarak sınırlandı."
        if safety_warning
        else None
    )
    effective_deficit = round(tdee - daily_target, 1)

    return MetabolismPreviewResponse(
        bmr=bmr,
        tdee=tdee,
        activity_multiplier=multiplier,
        target_deficit_kcal=round(float(target_deficit_kcal), 1),
        effective_deficit_kcal=effective_deficit,
        raw_target=raw_target,
        min_safe_kcal=min_safe,
        daily_calorie_target=daily_target,
        safety_warning=safety_warning,
        safety_warning_message_tr=safety_message,
        macro_targets=calculate_macro_targets(daily_target),
    )


def _format_kcal_int_or_one_decimal(value: float) -> str:
    """Format kcal cleanly for Turkish UI copy without ever printing '0 kcal fazla'."""
    rounded_int = int(round(value))
    if rounded_int == 0 and value > 0:
        return f"{value:.1f}"
    return str(rounded_int)


def compute_calorie_status(
    *,
    daily_calorie_target: float,
    tdee: float,
    target_deficit_kcal: float,
    consumed_kcal: float,
) -> CalorieLightStatus:
    """Compute Calorie Light status, remaining/excess calories, and Turkish message.

    Thresholds (deterministic):
      - consumed_kcal <= 0                  -> under_minimum ("Henüz öğün eklemedin")
      - 0 < consumed_kcal < 0.60 * target   -> under_minimum ("X kcal açığın kaldı")
      - 0.60 * target <= consumed <= 0.90 * target -> ideal_deficit ("X kcal açığın kaldı")
      - 0.90 * target < consumed <= target  -> near_target ("X kcal açığın kaldı" / exact hit)
      - consumed > target                   -> over_target ("X kcal fazla tükettin")
    """
    consumed = round(max(0.0, float(consumed_kcal)), 1)
    target = round(float(daily_calorie_target), 1)
    tdee_val = round(float(tdee), 1)

    remaining = round(target - consumed, 1)
    excess = round(max(0.0, consumed - target), 1)
    actual_deficit_vs_tdee = round(tdee_val - consumed, 1)
    progress_ratio = round(consumed / target, 4) if target > 0 else 0.0

    if consumed <= 0.0:
        light_status = LightStatus.UNDER_MINIMUM
        status_message = "Henüz öğün eklemedin"
    elif consumed > target:
        light_status = LightStatus.OVER_TARGET
        status_message = f"{_format_kcal_int_or_one_decimal(excess)} kcal fazla tükettin"
    elif consumed < round(target * 0.60, 4):
        light_status = LightStatus.UNDER_MINIMUM
        status_message = f"{_format_kcal_int_or_one_decimal(remaining)} kcal açığın kaldı"
    elif consumed <= round(target * 0.90, 4):
        light_status = LightStatus.IDEAL_DEFICIT
        status_message = f"{_format_kcal_int_or_one_decimal(remaining)} kcal açığın kaldı"
    else:
        light_status = LightStatus.NEAR_TARGET
        if remaining == 0.0 or int(round(remaining)) == 0:
            status_message = "Günlük hedefine tam ulaştın!"
        else:
            status_message = f"{_format_kcal_int_or_one_decimal(remaining)} kcal açığın kaldı"

    return CalorieLightStatus(
        consumed_kcal=consumed,
        daily_calorie_target=target,
        tdee=tdee_val,
        target_deficit_kcal=round(float(target_deficit_kcal), 1),
        remaining_kcal=remaining,
        excess_kcal=excess,
        actual_deficit_vs_tdee=actual_deficit_vs_tdee,
        progress_ratio=progress_ratio,
        light_status=light_status,
        status_message_tr=status_message,
    )


def compute_micronutrient_progress(
    totals: NutritionTotals,
    sex: Sex | str,
) -> list[MicronutrientProgress]:
    """Compare consumed 8 key micronutrients against sex-specific daily reference values."""
    sex_enum = Sex(sex)
    results: list[MicronutrientProgress] = []
    for key, label_tr, unit, male_ref, female_ref, is_upper_limit in MICRONUTRIENT_SPECS:
        ref = male_ref if sex_enum == Sex.MALE else female_ref
        consumed = float(getattr(totals, key, 0.0))
        pct = round((consumed / ref) * 100.0, 1) if ref > 0 else 0.0
        results.append(
            MicronutrientProgress(
                key=key,
                label_tr=label_tr,
                unit=unit,  # type: ignore[arg-type]
                consumed=consumed,
                daily_reference=ref,
                percent_of_daily=pct,
                is_upper_limit=is_upper_limit,
            )
        )
    return results

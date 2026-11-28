"""Daily nutrition summary (Calorie Light, Deficit Bar, Macros, 8 Micros) & History endpoints."""

from collections import defaultdict
from datetime import date, datetime, timedelta
from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.orm import Session, selectinload

from app.database import get_db
from app.models import MealEntry
from app.schemas import (
    DailyHistoryResponse,
    DailySummaryResponse,
    DayHistoryItem,
    LightStatus,
    MealsByType,
    MealTypeCalories,
)
from app.seed import ensure_default_profile
from app.services.metabolism import (
    compute_calorie_status,
    compute_metabolism,
    compute_micronutrient_progress,
)
from app.services.nutrition import (
    nutrition_from_orm,
    serialize_meal_entry,
    sum_nutrition,
)

router = APIRouter(prefix="/api/v1/days", tags=["Daily Summary & History"])


def _parse_iso_date_or_422(raw: str) -> date:
    try:
        parsed = datetime.strptime(raw, "%Y-%m-%d").date()
        if parsed.isoformat() != raw:
            raise ValueError
        return parsed
    except ValueError as exc:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
            detail="Geçersiz tarih formatı. YYYY-MM-DD formatı kullanın (örn. 2026-11-26).",
        ) from exc


# IMPORTANT: /history MUST be registered BEFORE /{log_date} so FastAPI routes it properly.
@router.get("/history", response_model=DailyHistoryResponse)
def get_daily_history(
    end_date: Optional[str] = Query(
        default=None, description="Inclusive end date (YYYY-MM-DD), defaults to today"
    ),
    days: int = Query(default=7, ge=1, le=90, description="Number of days to include"),
    db: Session = Depends(get_db),
) -> DailyHistoryResponse:
    """Return multi-day calorie adherence & deficit summary (default 7 days)."""
    end_dt = _parse_iso_date_or_422(end_date) if end_date else date.today()
    start_dt = end_dt - timedelta(days=days - 1)
    start_str = start_dt.isoformat()
    end_str = end_dt.isoformat()

    profile = ensure_default_profile(db)
    metabolism = compute_metabolism(
        age=profile.age,
        height_cm=profile.height_cm,
        weight_kg=profile.weight_kg,
        sex=profile.sex,
        activity_level=profile.activity_level,
        target_deficit_kcal=profile.target_deficit_kcal,
    )

    stmt = (
        select(MealEntry)
        .where(MealEntry.log_date >= start_str, MealEntry.log_date <= end_str)
        .order_by(MealEntry.log_date.asc(), MealEntry.id.asc())
    )
    entries = list(db.scalars(stmt).all())
    by_date: dict[str, list[MealEntry]] = defaultdict(list)
    for entry in entries:
        by_date[entry.log_date].append(entry)

    history_items: list[DayHistoryItem] = []
    days_on_target = 0
    total_consumed_all = 0.0
    total_deficit_all = 0.0

    for offset in range(days):
        cur_str = (start_dt + timedelta(days=offset)).isoformat()
        day_entries = by_date.get(cur_str, [])
        day_totals = sum_nutrition(nutrition_from_orm(m) for m in day_entries)
        cal_status = compute_calorie_status(
            daily_calorie_target=metabolism.daily_calorie_target,
            tdee=metabolism.tdee,
            target_deficit_kcal=metabolism.target_deficit_kcal,
            consumed_kcal=day_totals.calories,
        )

        if cal_status.light_status in (
            LightStatus.IDEAL_DEFICIT,
            LightStatus.NEAR_TARGET,
        ):
            days_on_target += 1

        total_consumed_all += cal_status.consumed_kcal
        total_deficit_all += cal_status.actual_deficit_vs_tdee

        history_items.append(
            DayHistoryItem(
                log_date=cur_str,
                consumed_kcal=cal_status.consumed_kcal,
                daily_calorie_target=cal_status.daily_calorie_target,
                tdee=cal_status.tdee,
                remaining_kcal=cal_status.remaining_kcal,
                actual_deficit_vs_tdee=cal_status.actual_deficit_vs_tdee,
                progress_ratio=cal_status.progress_ratio,
                light_status=cal_status.light_status,
                meal_count=len(day_entries),
                protein_g=day_totals.protein_g,
                carbs_g=day_totals.carbs_g,
                fat_g=day_totals.fat_g,
            )
        )

    return DailyHistoryResponse(
        start_date=start_str,
        end_date=end_str,
        days_count=days,
        avg_consumed_kcal=round(total_consumed_all / days, 1),
        avg_deficit_vs_tdee=round(total_deficit_all / days, 1),
        days_on_target=days_on_target,
        days=history_items,
    )


@router.get("/{log_date}", response_model=DailySummaryResponse)
def get_daily_summary(
    log_date: str,
    db: Session = Depends(get_db),
) -> DailySummaryResponse:
    """Return full daily dashboard summary for a given YYYY-MM-DD date."""
    _parse_iso_date_or_422(log_date)

    profile = ensure_default_profile(db)
    metabolism = compute_metabolism(
        age=profile.age,
        height_cm=profile.height_cm,
        weight_kg=profile.weight_kg,
        sex=profile.sex,
        activity_level=profile.activity_level,
        target_deficit_kcal=profile.target_deficit_kcal,
    )

    stmt = (
        select(MealEntry)
        .options(selectinload(MealEntry.ingredients))
        .where(MealEntry.log_date == log_date)
        .order_by(MealEntry.created_at.asc(), MealEntry.id.asc())
    )
    entries = list(db.scalars(stmt).all())

    totals = sum_nutrition(nutrition_from_orm(m) for m in entries)
    calorie_status = compute_calorie_status(
        daily_calorie_target=metabolism.daily_calorie_target,
        tdee=metabolism.tdee,
        target_deficit_kcal=metabolism.target_deficit_kcal,
        consumed_kcal=totals.calories,
    )
    micronutrients = compute_micronutrient_progress(totals, profile.sex)

    grouped = {
        "breakfast": [],
        "lunch": [],
        "dinner": [],
        "snack": [],
    }
    slot_calories = {
        "breakfast": 0.0,
        "lunch": 0.0,
        "dinner": 0.0,
        "snack": 0.0,
    }

    for entry in entries:
        slot = entry.meal_type if entry.meal_type in grouped else "snack"
        serialized = serialize_meal_entry(entry)
        grouped[slot].append(serialized)
        slot_calories[slot] = round(slot_calories[slot] + serialized.nutrition.calories, 1)

    return DailySummaryResponse(
        log_date=log_date,
        calorie_status=calorie_status,
        totals=totals,
        macro_targets=metabolism.macro_targets,
        micronutrients=micronutrients,
        meals_by_type=MealsByType(**grouped),
        meal_type_calories=MealTypeCalories(**slot_calories),
    )

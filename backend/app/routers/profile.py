"""Profile & BMR/TDEE/Calorie Deficit endpoints."""

from datetime import datetime, timezone

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.database import get_db
from app.models import UserProfile
from app.schemas import (
    ActivityLevel,
    GoalType,
    MetabolismPreviewResponse,
    ProfileResponse,
    ProfileUpdateRequest,
    Sex,
)
from app.seed import ensure_default_profile
from app.services.metabolism import compute_metabolism

router = APIRouter(prefix="/api/v1/profile", tags=["Profile & Metabolism"])


def _build_profile_response(profile: UserProfile) -> ProfileResponse:
    metrics = compute_metabolism(
        age=profile.age,
        height_cm=profile.height_cm,
        weight_kg=profile.weight_kg,
        sex=profile.sex,
        activity_level=profile.activity_level,
        target_deficit_kcal=profile.target_deficit_kcal,
    )
    return ProfileResponse(
        id=profile.id,
        age=profile.age,
        height_cm=profile.height_cm,
        weight_kg=profile.weight_kg,
        sex=Sex(profile.sex),
        activity_level=ActivityLevel(profile.activity_level),
        goal_type=GoalType(profile.goal_type),
        is_onboarded=profile.is_onboarded,
        updated_at=profile.updated_at,
        **metrics.model_dump(),
    )


@router.get("", response_model=ProfileResponse)
def get_profile(db: Session = Depends(get_db)) -> ProfileResponse:
    """Fetch the current user profile along with live BMR, TDEE, and daily calorie target."""
    profile = ensure_default_profile(db)
    return _build_profile_response(profile)


@router.put("", response_model=ProfileResponse)
def update_profile(
    payload: ProfileUpdateRequest,
    db: Session = Depends(get_db),
) -> ProfileResponse:
    """Update user anthropometric profile and calorie deficit goal, marking onboarding complete."""
    profile = ensure_default_profile(db)
    profile.age = payload.age
    profile.height_cm = round(payload.height_cm, 1)
    profile.weight_kg = round(payload.weight_kg, 1)
    profile.sex = payload.sex.value
    profile.activity_level = payload.activity_level.value
    profile.goal_type = (payload.goal_type or GoalType.LOSE_WEIGHT).value
    profile.target_deficit_kcal = round(payload.target_deficit_kcal, 1)
    profile.is_onboarded = True
    profile.updated_at = datetime.now(timezone.utc)

    db.commit()
    db.refresh(profile)
    return _build_profile_response(profile)


@router.post("/preview", response_model=MetabolismPreviewResponse)
def preview_metabolism(payload: ProfileUpdateRequest) -> MetabolismPreviewResponse:
    """Calculate live BMR, TDEE, daily calorie target, and safety warnings without saving."""
    return compute_metabolism(
        age=payload.age,
        height_cm=payload.height_cm,
        weight_kg=payload.weight_kg,
        sex=payload.sex,
        activity_level=payload.activity_level,
        target_deficit_kcal=payload.target_deficit_kcal,
    )

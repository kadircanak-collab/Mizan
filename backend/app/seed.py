"""Idempotent database seeder for Turkish food catalog and default user profile."""

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.data.turkish_foods import TURKISH_FOODS
from app.models import FoodItem, UserProfile


def seed_foods(db: Session) -> int:
    """Insert missing seeded Turkish foods without overwriting existing custom items."""
    existing_names = set(db.scalars(select(FoodItem.name_tr)).all())
    added = 0
    for item in TURKISH_FOODS:
        if item["name_tr"] in existing_names:
            continue
        food = FoodItem(
            name_tr=item["name_tr"],
            aliases=item["aliases"],
            category=item["category"],
            icon_key=item["icon_key"],
            is_custom=False,
            calories=item["calories"],
            protein_g=item["protein_g"],
            carbs_g=item["carbs_g"],
            fat_g=item["fat_g"],
            fiber_g=item["fiber_g"],
            sugar_g=item["sugar_g"],
            sodium_mg=item["sodium_mg"],
            calcium_mg=item["calcium_mg"],
            iron_mg=item["iron_mg"],
            vitamin_c_mg=item["vitamin_c_mg"],
            vitamin_d_mcg=item["vitamin_d_mcg"],
            vitamin_b12_mcg=item["vitamin_b12_mcg"],
            default_unit=item["default_unit"],
            unit_grams_map=item["unit_grams_map"],
        )
        db.add(food)
        added += 1

    if added > 0:
        db.commit()
    return added


def ensure_default_profile(db: Session) -> UserProfile:
    """Ensure singleton UserProfile (id=1) exists so all endpoints work out-of-the-box."""
    profile = db.get(UserProfile, 1)
    if profile is None:
        profile = UserProfile(
            id=1,
            age=28,
            height_cm=175.0,
            weight_kg=78.0,
            sex="male",
            activity_level="moderate",
            goal_type="lose_weight",
            target_deficit_kcal=500.0,
            is_onboarded=False,
        )
        db.add(profile)
        db.commit()
        db.refresh(profile)
    return profile


def seed_database(db: Session) -> int:
    """Run all idempotent startup seeders and return total catalog size."""
    seed_foods(db)
    ensure_default_profile(db)
    return len(db.scalars(select(FoodItem.id)).all())

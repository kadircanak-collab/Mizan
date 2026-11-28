"""SQLAlchemy 2.0 ORM models for Mizan."""

from datetime import datetime, timezone
from typing import Optional

from sqlalchemy import Boolean, DateTime, Float, ForeignKey, Integer, JSON, String
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.database import Base


def _utcnow() -> datetime:
    return datetime.now(timezone.utc)


class UserProfile(Base):
    """Single-user profile storing anthropometric data and calorie deficit targets."""

    __tablename__ = "user_profiles"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, default=1)
    age: Mapped[int] = mapped_column(Integer, nullable=False, default=28)
    height_cm: Mapped[float] = mapped_column(Float, nullable=False, default=175.0)
    weight_kg: Mapped[float] = mapped_column(Float, nullable=False, default=78.0)
    sex: Mapped[str] = mapped_column(String(16), nullable=False, default="male")
    activity_level: Mapped[str] = mapped_column(
        String(32), nullable=False, default="moderate"
    )
    goal_type: Mapped[str] = mapped_column(
        String(32), nullable=False, default="lose_weight"
    )
    target_deficit_kcal: Mapped[float] = mapped_column(
        Float, nullable=False, default=500.0
    )
    is_onboarded: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=_utcnow, onupdate=_utcnow
    )


class FoodItem(Base):
    """Seeded Turkish & custom food catalog storing per-100g nutrition and household units."""

    __tablename__ = "food_items"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    name_tr: Mapped[str] = mapped_column(
        String(160), nullable=False, unique=True, index=True
    )
    aliases: Mapped[list[str]] = mapped_column(JSON, nullable=False, default=list)
    category: Mapped[str] = mapped_column(
        String(32), nullable=False, default="other", index=True
    )
    icon_key: Mapped[str] = mapped_column(
        String(64), nullable=False, default="ic_food_default"
    )
    is_custom: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)

    # Per-100g macros
    calories: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    protein_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    carbs_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fat_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    # Per-100g 8 key micronutrients
    fiber_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sugar_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sodium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    calcium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    iron_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_c_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_d_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_b12_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    default_unit: Mapped[str] = mapped_column(String(32), nullable=False, default="g")
    unit_grams_map: Mapped[dict[str, float]] = mapped_column(
        JSON, nullable=False, default=lambda: {"g": 1.0}
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=_utcnow
    )


class MealEntry(Base):
    """Logged daily meal entry supporting both composite dishes and simple foods."""

    __tablename__ = "meal_entries"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    log_date: Mapped[str] = mapped_column(String(10), nullable=False, index=True)
    meal_type: Mapped[str] = mapped_column(String(16), nullable=False, index=True)
    name: Mapped[str] = mapped_column(String(200), nullable=False)
    is_composite: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    icon_key: Mapped[str] = mapped_column(
        String(64), nullable=False, default="ic_food_default"
    )

    food_item_id: Mapped[Optional[int]] = mapped_column(
        Integer, ForeignKey("food_items.id", ondelete="SET NULL"), nullable=True
    )
    quantity: Mapped[float] = mapped_column(Float, nullable=False, default=1.0)
    unit: Mapped[str] = mapped_column(String(32), nullable=False, default="porsiyon")
    grams: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    # Computed totals (for composite meals, exact sum of child ingredients)
    calories: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    protein_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    carbs_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fat_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fiber_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sugar_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sodium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    calcium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    iron_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_c_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_d_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_b12_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=_utcnow
    )

    ingredients: Mapped[list["MealIngredient"]] = relationship(
        "MealIngredient",
        back_populates="meal_entry",
        cascade="all, delete-orphan",
        order_by="MealIngredient.id",
    )


class MealIngredient(Base):
    """Individual ingredient belonging to a composite MealEntry."""

    __tablename__ = "meal_ingredients"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    meal_entry_id: Mapped[int] = mapped_column(
        Integer,
        ForeignKey("meal_entries.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    food_item_id: Mapped[Optional[int]] = mapped_column(
        Integer, ForeignKey("food_items.id", ondelete="SET NULL"), nullable=True
    )
    name: Mapped[str] = mapped_column(String(160), nullable=False)
    icon_key: Mapped[str] = mapped_column(
        String(64), nullable=False, default="ic_food_default"
    )
    quantity: Mapped[float] = mapped_column(Float, nullable=False, default=1.0)
    unit: Mapped[str] = mapped_column(String(32), nullable=False, default="g")
    grams: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    calories: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    protein_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    carbs_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fat_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fiber_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sugar_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sodium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    calcium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    iron_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_c_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_d_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_b12_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    meal_entry: Mapped["MealEntry"] = relationship(
        "MealEntry", back_populates="ingredients"
    )


class SavedMealTemplate(Base):
    """Reusable custom composite meal recipe saved by the user."""

    __tablename__ = "saved_meal_templates"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    name: Mapped[str] = mapped_column(String(200), nullable=False, index=True)
    icon_key: Mapped[str] = mapped_column(
        String(64), nullable=False, default="ic_food_default"
    )
    default_meal_type: Mapped[Optional[str]] = mapped_column(String(16), nullable=True)
    grams: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    calories: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    protein_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    carbs_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fat_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fiber_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sugar_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sodium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    calcium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    iron_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_c_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_d_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_b12_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=_utcnow
    )

    ingredients: Mapped[list["SavedMealTemplateIngredient"]] = relationship(
        "SavedMealTemplateIngredient",
        back_populates="template",
        cascade="all, delete-orphan",
        order_by="SavedMealTemplateIngredient.id",
    )


class SavedMealTemplateIngredient(Base):
    """Child ingredient belonging to a SavedMealTemplate."""

    __tablename__ = "saved_meal_template_ingredients"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    template_id: Mapped[int] = mapped_column(
        Integer,
        ForeignKey("saved_meal_templates.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    food_item_id: Mapped[Optional[int]] = mapped_column(
        Integer, ForeignKey("food_items.id", ondelete="SET NULL"), nullable=True
    )
    name: Mapped[str] = mapped_column(String(160), nullable=False)
    icon_key: Mapped[str] = mapped_column(
        String(64), nullable=False, default="ic_food_default"
    )
    quantity: Mapped[float] = mapped_column(Float, nullable=False, default=1.0)
    unit: Mapped[str] = mapped_column(String(32), nullable=False, default="g")
    grams: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    calories: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    protein_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    carbs_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fat_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    fiber_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sugar_g: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    sodium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    calcium_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    iron_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_c_mg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_d_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)
    vitamin_b12_mcg: Mapped[float] = mapped_column(Float, nullable=False, default=0.0)

    template: Mapped["SavedMealTemplate"] = relationship(
        "SavedMealTemplate", back_populates="ingredients"
    )


class AppSetting(Base):
    """Key-value runtime application settings (e.g., Gemini API key & model preferences)."""

    __tablename__ = "app_settings"

    key: Mapped[str] = mapped_column(String(64), primary_key=True)
    value: Mapped[str] = mapped_column(String(1024), nullable=False, default="")
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=_utcnow, onupdate=_utcnow
    )


class AiRecipeCache(Base):
    """Self-growing cache of AI-estimated composite recipes and dishes for instant reuse."""

    __tablename__ = "ai_recipe_cache"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    normalized_query: Mapped[str] = mapped_column(
        String(256), nullable=False, unique=True, index=True
    )
    dish_name: Mapped[str] = mapped_column(String(200), nullable=False)
    icon_key: Mapped[str] = mapped_column(
        String(64), nullable=False, default="ic_food_default"
    )
    base_unit: Mapped[str] = mapped_column(String(32), nullable=False, default="tabak")
    base_grams: Mapped[float] = mapped_column(Float, nullable=False, default=250.0)
    payload_json: Mapped[dict] = mapped_column(JSON, nullable=False, default=dict)
    source: Mapped[str] = mapped_column(String(32), nullable=False, default="gemini")
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=_utcnow
    )

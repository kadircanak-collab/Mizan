"""Pydantic v2 request and response schemas for Mizan API."""

from datetime import datetime
from enum import Enum
from typing import Literal, Optional

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator


# ---------------------------------------------------------------------------
# Enums & Shared Constants
# ---------------------------------------------------------------------------

class Sex(str, Enum):
    MALE = "male"
    FEMALE = "female"


class ActivityLevel(str, Enum):
    SEDENTARY = "sedentary"
    LIGHT = "light"
    MODERATE = "moderate"
    ACTIVE = "active"
    VERY_ACTIVE = "very_active"


class GoalType(str, Enum):
    LOSE_WEIGHT = "lose_weight"
    MAINTAIN = "maintain"
    GAIN_WEIGHT = "gain_weight"


class MealType(str, Enum):
    BREAKFAST = "breakfast"
    LUNCH = "lunch"
    DINNER = "dinner"
    SNACK = "snack"


class LightStatus(str, Enum):
    UNDER_MINIMUM = "under_minimum"
    IDEAL_DEFICIT = "ideal_deficit"
    NEAR_TARGET = "near_target"
    OVER_TARGET = "over_target"


ICON_KEYS: tuple[str, ...] = (
    "ic_food_cheese",
    "ic_food_olive",
    "ic_food_egg",
    "ic_food_bread",
    "ic_food_vegetable",
    "ic_food_fruit",
    "ic_food_dairy",
    "ic_food_drink",
    "ic_food_meat",
    "ic_food_oil",
    "ic_food_default",
)

FOOD_CATEGORIES: tuple[str, ...] = (
    "protein",
    "dairy",
    "grain",
    "vegetable",
    "fruit",
    "fat_nut",
    "legume",
    "beverage",
    "sweet",
    "prepared",
    "other",
)


def _validate_iso_date(value: str) -> str:
    """Validate YYYY-MM-DD date string strictly."""
    try:
        parsed = datetime.strptime(value, "%Y-%m-%d")
        if parsed.strftime("%Y-%m-%d") != value:
            raise ValueError
    except ValueError as exc:
        raise ValueError("Tarih YYYY-MM-DD formatında olmalıdır (örn. 2026-11-26).") from exc
    return value


# ---------------------------------------------------------------------------
# Shared Nutrition Models
# ---------------------------------------------------------------------------

class NutritionTotals(BaseModel):
    """Complete macro + 8 key micronutrient payload."""

    calories: float = Field(0.0, ge=0.0)
    protein_g: float = Field(0.0, ge=0.0)
    carbs_g: float = Field(0.0, ge=0.0)
    fat_g: float = Field(0.0, ge=0.0)
    fiber_g: float = Field(0.0, ge=0.0)
    sugar_g: float = Field(0.0, ge=0.0)
    sodium_mg: float = Field(0.0, ge=0.0)
    calcium_mg: float = Field(0.0, ge=0.0)
    iron_mg: float = Field(0.0, ge=0.0)
    vitamin_c_mg: float = Field(0.0, ge=0.0)
    vitamin_d_mcg: float = Field(0.0, ge=0.0)
    vitamin_b12_mcg: float = Field(0.0, ge=0.0)


class MacroTargets(BaseModel):
    """Recommended daily macro gram targets derived from daily_calorie_target."""

    protein_g: float = Field(..., ge=0.0)
    carbs_g: float = Field(..., ge=0.0)
    fat_g: float = Field(..., ge=0.0)


class MicronutrientProgress(BaseModel):
    """Single micronutrient daily intake vs reference value."""

    key: str
    label_tr: str
    unit: Literal["g", "mg", "mcg"]
    consumed: float
    daily_reference: float
    percent_of_daily: float
    is_upper_limit: bool


class DeleteResponse(BaseModel):
    """Consistent response body for DELETE endpoints."""

    deleted: bool = True
    id: int


class HealthResponse(BaseModel):
    """Service liveness response."""

    status: str = "ok"
    service: str = "mizan-api"
    version: str
    foods_seeded: int


# ---------------------------------------------------------------------------
# Profile & Metabolism Schemas
# ---------------------------------------------------------------------------

class ProfileUpdateRequest(BaseModel):
    """Input payload for updating profile or previewing BMR/TDEE/Target."""

    age: int = Field(..., ge=13, le=120)
    height_cm: float = Field(..., ge=100.0, le=250.0)
    weight_kg: float = Field(..., ge=30.0, le=300.0)
    sex: Sex
    activity_level: ActivityLevel
    target_deficit_kcal: float = Field(
        default=500.0,
        ge=-1500.0,
        le=2000.0,
        description="Positive for calorie deficit (weight loss), 0 for maintenance, negative for surplus.",
    )
    goal_type: Optional[GoalType] = None

    @model_validator(mode="after")
    def derive_goal_type(self) -> "ProfileUpdateRequest":
        if self.goal_type is None:
            if self.target_deficit_kcal > 0:
                self.goal_type = GoalType.LOSE_WEIGHT
            elif self.target_deficit_kcal < 0:
                self.goal_type = GoalType.GAIN_WEIGHT
            else:
                self.goal_type = GoalType.MAINTAIN
        return self


class MetabolismPreviewResponse(BaseModel):
    """Computed BMR, TDEE, safe daily target, and macro targets."""

    bmr: float
    tdee: float
    activity_multiplier: float
    target_deficit_kcal: float
    effective_deficit_kcal: float
    raw_target: float
    min_safe_kcal: float
    daily_calorie_target: float
    safety_warning: bool
    safety_warning_message_tr: Optional[str] = None
    macro_targets: MacroTargets


class ProfileResponse(MetabolismPreviewResponse):
    """Persisted user profile combined with live metabolism metrics."""

    id: int
    age: int
    height_cm: float
    weight_kg: float
    sex: Sex
    activity_level: ActivityLevel
    goal_type: GoalType
    is_onboarded: bool
    updated_at: datetime


# ---------------------------------------------------------------------------
# Food Catalog Schemas
# ---------------------------------------------------------------------------

class FoodCreateRequest(BaseModel):
    """Create a custom food item in the catalog (per-100g values)."""

    name_tr: str = Field(..., min_length=1, max_length=160)
    aliases: list[str] = Field(default_factory=list)
    category: str = Field(default="other", max_length=32)
    icon_key: str = Field(default="ic_food_default", max_length=64)
    nutrition_per_100g: NutritionTotals
    default_unit: str = Field(default="g", min_length=1, max_length=32)
    unit_grams_map: dict[str, float] = Field(default_factory=lambda: {"g": 1.0})

    @field_validator("icon_key")
    @classmethod
    def validate_icon_key(cls, value: str) -> str:
        return value if value in ICON_KEYS else "ic_food_default"

    @field_validator("unit_grams_map")
    @classmethod
    def ensure_gram_unit(cls, value: dict[str, float]) -> dict[str, float]:
        cleaned = {k.strip().lower(): float(v) for k, v in value.items() if float(v) > 0}
        cleaned.setdefault("g", 1.0)
        return cleaned


class FoodItemResponse(BaseModel):
    """Catalog food item returned by search and detail endpoints."""

    id: int
    name_tr: str
    aliases: list[str]
    category: str
    icon_key: str
    is_custom: bool
    nutrition_per_100g: NutritionTotals
    default_unit: str
    unit_grams_map: dict[str, float]

    model_config = ConfigDict(from_attributes=True)


class FoodSearchResponse(BaseModel):
    """Paginated food catalog search result."""

    items: list[FoodItemResponse]
    total: int


# ---------------------------------------------------------------------------
# Meal Entry & Composite Ingredient Schemas
# ---------------------------------------------------------------------------

class MealIngredientInput(BaseModel):
    """Ingredient input for creating or updating a composite meal or template."""

    food_item_id: Optional[int] = None
    name: Optional[str] = Field(default=None, max_length=160)
    icon_key: Optional[str] = Field(default=None, max_length=64)
    quantity: float = Field(default=1.0, gt=0.0)
    unit: str = Field(default="g", min_length=1, max_length=32)
    grams: Optional[float] = Field(default=None, gt=0.0)
    nutrition: Optional[NutritionTotals] = None

    @model_validator(mode="after")
    def validate_source(self) -> "MealIngredientInput":
        if self.food_item_id is None and not self.name:
            raise ValueError("Her malzeme için 'food_item_id' veya 'name' verilmelidir.")
        return self


class MealIngredientResponse(BaseModel):
    """Computed ingredient returned inside a composite meal."""

    id: int
    food_item_id: Optional[int] = None
    name: str
    icon_key: str
    quantity: float
    unit: str
    grams: float
    nutrition: NutritionTotals


class MealCreateRequest(BaseModel):
    """Create either a simple food entry or a composite meal with ingredients."""

    log_date: str = Field(..., description="YYYY-MM-DD")
    meal_type: MealType
    is_composite: bool = False
    name: Optional[str] = Field(default=None, max_length=200)
    icon_key: Optional[str] = Field(default=None, max_length=64)

    # Simple food fields
    food_item_id: Optional[int] = None
    quantity: float = Field(default=1.0, gt=0.0)
    unit: Optional[str] = Field(default=None, max_length=32)
    grams: Optional[float] = Field(default=None, gt=0.0)
    nutrition: Optional[NutritionTotals] = None

    # Composite meal fields
    ingredients: list[MealIngredientInput] = Field(default_factory=list)

    @field_validator("log_date")
    @classmethod
    def check_log_date(cls, value: str) -> str:
        return _validate_iso_date(value)

    @model_validator(mode="after")
    def validate_mode(self) -> "MealCreateRequest":
        if self.is_composite:
            if not self.name or not self.name.strip():
                raise ValueError("Bileşik öğünler için 'name' alanı zorunludur.")
            if not self.ingredients:
                raise ValueError("Bileşik öğün en az bir malzeme (ingredients) içermelidir.")
        else:
            if self.food_item_id is None and not (self.name and self.name.strip()):
                raise ValueError(
                    "Basit besin için 'food_item_id' veya 'name' alanı verilmelidir."
                )
        return self


class MealUpdateRequest(BaseModel):
    """Update an existing simple food or composite meal."""

    log_date: Optional[str] = None
    meal_type: Optional[MealType] = None
    is_composite: Optional[bool] = None
    name: Optional[str] = Field(default=None, max_length=200)
    icon_key: Optional[str] = Field(default=None, max_length=64)

    food_item_id: Optional[int] = None
    quantity: Optional[float] = Field(default=None, gt=0.0)
    unit: Optional[str] = Field(default=None, max_length=32)
    grams: Optional[float] = Field(default=None, gt=0.0)
    nutrition: Optional[NutritionTotals] = None

    ingredients: Optional[list[MealIngredientInput]] = None

    @field_validator("log_date")
    @classmethod
    def check_log_date(cls, value: Optional[str]) -> Optional[str]:
        if value is None:
            return None
        return _validate_iso_date(value)


class MealEntryResponse(BaseModel):
    """Persisted meal entry (composite or simple) with exact totals."""

    id: int
    log_date: str
    meal_type: MealType
    name: str
    is_composite: bool
    icon_key: str
    food_item_id: Optional[int] = None
    quantity: float
    unit: str
    grams: float
    nutrition: NutritionTotals
    ingredients: list[MealIngredientResponse] = Field(default_factory=list)
    created_at: datetime


# ---------------------------------------------------------------------------
# Natural Language Parser Schemas
# ---------------------------------------------------------------------------

class ParsedIngredientPreview(BaseModel):
    """Parsed ingredient inside a composite dish preview."""

    food_item_id: Optional[int] = None
    name: str
    icon_key: str
    quantity: float
    unit: str
    grams: float
    confidence: float = Field(..., ge=0.0, le=1.0)
    nutrition: NutritionTotals


class ParsedMealPreview(BaseModel):
    """Structured meal preview produced from natural Turkish input."""

    name: str
    is_composite: bool
    icon_key: str
    food_item_id: Optional[int] = None
    quantity: float
    unit: str
    grams: float
    confidence: float = Field(..., ge=0.0, le=1.0)
    nutrition: NutritionTotals
    ingredients: list[ParsedIngredientPreview] = Field(default_factory=list)


class ParseMealRequest(BaseModel):
    """Natural Turkish text input for meal parsing."""

    text: str = Field(..., min_length=1, max_length=1000)
    log_date: Optional[str] = Field(default=None, description="YYYY-MM-DD (required when save=true)")
    meal_type: Optional[MealType] = Field(default=None, description="Required when save=true")
    save: bool = False
    use_ai: Optional[bool] = Field(
        default=None,
        description="None=auto (recipe DB + Gemini fallback), True=prefer Gemini AI, False=local only.",
    )

    @field_validator("log_date")
    @classmethod
    def check_log_date(cls, value: Optional[str]) -> Optional[str]:
        if value is None:
            return None
        return _validate_iso_date(value)


class ParseMealResponse(BaseModel):
    """Structured parse output with optional immediate persistence."""

    raw_text: str
    parser_source: Literal[
        "deterministic", "recipe_db", "gemini", "ai_cache", "hybrid", "llm"
    ]
    parsed_meals: list[ParsedMealPreview]
    unrecognized_items: list[str]
    saved: bool
    saved_meal_ids: list[int] = Field(default_factory=list)
    ai_note_tr: Optional[str] = None
    gemini_configured: bool = False


# ---------------------------------------------------------------------------
# AI Settings Schemas
# ---------------------------------------------------------------------------

class AiSettingsResponse(BaseModel):
    """Current Gemini AI nutrition estimator configuration (with masked key)."""

    configured: bool
    masked_api_key: Optional[str] = None
    model: str = "gemini-2.5-flash"
    enable_search_grounding: bool = True
    cached_recipes_count: int = 0


class AiSettingsUpdateRequest(BaseModel):
    """Update Gemini API key or model settings (empty string clears key; null preserves)."""

    api_key: Optional[str] = Field(default=None, max_length=256)
    model: Optional[str] = Field(default=None, max_length=64)
    enable_search_grounding: Optional[bool] = None


class AiTestResponse(BaseModel):
    """Live connectivity verification result for Gemini API."""

    ok: bool
    model: str
    message_tr: str


# ---------------------------------------------------------------------------
# Daily Summary & History Schemas
# ---------------------------------------------------------------------------

class CalorieLightStatus(BaseModel):
    """Calorie Light indicator & Deficit Bar state for a given day."""

    consumed_kcal: float
    daily_calorie_target: float
    tdee: float
    target_deficit_kcal: float
    remaining_kcal: float
    excess_kcal: float
    actual_deficit_vs_tdee: float
    progress_ratio: float
    light_status: LightStatus
    status_message_tr: str


class MealsByType(BaseModel):
    """Meals grouped into the 4 standard Turkish meal slots."""

    breakfast: list[MealEntryResponse] = Field(default_factory=list)
    lunch: list[MealEntryResponse] = Field(default_factory=list)
    dinner: list[MealEntryResponse] = Field(default_factory=list)
    snack: list[MealEntryResponse] = Field(default_factory=list)


class MealTypeCalories(BaseModel):
    """Calorie subtotals per meal slot."""

    breakfast: float = 0.0
    lunch: float = 0.0
    dinner: float = 0.0
    snack: float = 0.0


class DailySummaryResponse(BaseModel):
    """Complete daily nutrition dashboard payload for GET /api/v1/days/{log_date}."""

    log_date: str
    calorie_status: CalorieLightStatus
    totals: NutritionTotals
    macro_targets: MacroTargets
    micronutrients: list[MicronutrientProgress]
    meals_by_type: MealsByType
    meal_type_calories: MealTypeCalories


class DayHistoryItem(BaseModel):
    """Compact single-day entry in 7-day adherence history."""

    log_date: str
    consumed_kcal: float
    daily_calorie_target: float
    tdee: float
    remaining_kcal: float
    actual_deficit_vs_tdee: float
    progress_ratio: float
    light_status: LightStatus
    meal_count: int
    protein_g: float
    carbs_g: float
    fat_g: float


class DailyHistoryResponse(BaseModel):
    """Multi-day adherence summary for GET /api/v1/days/history."""

    start_date: str
    end_date: str
    days_count: int
    avg_consumed_kcal: float
    avg_deficit_vs_tdee: float
    days_on_target: int
    days: list[DayHistoryItem]


# ---------------------------------------------------------------------------
# Saved Meal Template Schemas
# ---------------------------------------------------------------------------

class SavedTemplateCreateRequest(BaseModel):
    """Create a reusable composite meal template from ingredients or an existing meal."""

    name: Optional[str] = Field(default=None, max_length=200)
    icon_key: Optional[str] = Field(default=None, max_length=64)
    default_meal_type: Optional[MealType] = None
    source_meal_id: Optional[int] = None
    ingredients: list[MealIngredientInput] = Field(default_factory=list)

    @model_validator(mode="after")
    def validate_template_source(self) -> "SavedTemplateCreateRequest":
        if self.source_meal_id is None:
            if not self.name or not self.name.strip():
                raise ValueError("Tarif şablonu için 'name' zorunludur.")
            if not self.ingredients:
                raise ValueError(
                    "Tarif şablonu için 'ingredients' veya 'source_meal_id' verilmelidir."
                )
        return self


class SavedTemplateApplyRequest(BaseModel):
    """Apply a saved composite template to a day and meal slot."""

    log_date: str = Field(..., description="YYYY-MM-DD")
    meal_type: MealType
    servings: float = Field(default=1.0, gt=0.0, le=20.0)

    @field_validator("log_date")
    @classmethod
    def check_log_date(cls, value: str) -> str:
        return _validate_iso_date(value)


class SavedMealTemplateResponse(BaseModel):
    """Reusable composite recipe template with computed nutrition and ingredients."""

    id: int
    name: str
    icon_key: str
    default_meal_type: Optional[MealType] = None
    grams: float
    nutrition: NutritionTotals
    ingredients: list[MealIngredientResponse] = Field(default_factory=list)
    created_at: datetime

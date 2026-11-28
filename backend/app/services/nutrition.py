"""Exact nutrition calculation, unit conversion, aggregation, and serialization helpers."""

from typing import Iterable, Optional

from app.models import (
    FoodItem,
    MealEntry,
    MealIngredient,
    SavedMealTemplate,
    SavedMealTemplateIngredient,
)
from app.schemas import (
    FoodItemResponse,
    ICON_KEYS,
    MealEntryResponse,
    MealIngredientResponse,
    MealType,
    NutritionTotals,
    SavedMealTemplateResponse,
)

# Rounding precision per nutrient field
# Macros, calories, fiber, sugar, sodium, calcium -> 1 decimal place
# Trace micronutrients (iron, vitamin C, vitamin D, B12) -> 2 decimal places
NUTRIENT_DECIMALS: dict[str, int] = {
    "calories": 1,
    "protein_g": 1,
    "carbs_g": 1,
    "fat_g": 1,
    "fiber_g": 1,
    "sugar_g": 1,
    "sodium_mg": 1,
    "calcium_mg": 1,
    "iron_mg": 2,
    "vitamin_c_mg": 2,
    "vitamin_d_mcg": 2,
    "vitamin_b12_mcg": 2,
}

# Canonical unit aliases mapped to standard Turkish unit keys
UNIT_CANONICAL_MAP: dict[str, str] = {
    "g": "g",
    "gr": "g",
    "gram": "g",
    "kg": "kg",
    "kilogram": "kg",
    "ml": "ml",
    "mililitre": "ml",
    "l": "lt",
    "lt": "lt",
    "litre": "lt",
    "adet": "adet",
    "ad": "adet",
    "tane": "adet",
    "yk": "yemek kaşığı",
    "y.k.": "yemek kaşığı",
    "yemek kaşığı": "yemek kaşığı",
    "yemek kasigi": "yemek kaşığı",
    "çorba kaşığı": "yemek kaşığı",
    "corba kasigi": "yemek kaşığı",
    "tk": "tatlı kaşığı",
    "t.k.": "tatlı kaşığı",
    "tatlı kaşığı": "tatlı kaşığı",
    "tatli kasigi": "tatlı kaşığı",
    "çk": "çay kaşığı",
    "ck": "çay kaşığı",
    "ç.k.": "çay kaşığı",
    "çay kaşığı": "çay kaşığı",
    "cay kasigi": "çay kaşığı",
    "dilim": "dilim",
    "dlm": "dilim",
    "bardak": "su bardağı",
    "su bardağı": "su bardağı",
    "su bardagi": "su bardağı",
    "sb": "su bardağı",
    "çay bardağı": "çay bardağı",
    "cay bardagi": "çay bardağı",
    "cb": "çay bardağı",
    "fincan": "fincan",
    "kahve fincanı": "fincan",
    "kahve fincani": "fincan",
    "kupa": "kupa",
    "kase": "kase",
    "kâse": "kase",
    "avuç": "avuç",
    "avuc": "avuç",
    "porsiyon": "porsiyon",
    "prs": "porsiyon",
    "tabak": "tabak",
    "orta tabak": "tabak",
    "çukur tabak": "tabak",
    "cukur tabak": "tabak",
    "küçük tabak": "küçük tabak",
    "kucuk tabak": "küçük tabak",
    "büyük tabak": "büyük tabak",
    "buyuk tabak": "büyük tabak",
    "kepçe": "kepçe",
    "kepce": "kepçe",
    "kibrit kutusu": "kibrit kutusu",
    "tutam": "tutam",
    "demet": "demet",
    "dal": "dal",
}

# Sensible fallback gram weights when a food doesn't explicitly define a unit
GLOBAL_UNIT_FALLBACK_GRAMS: dict[str, float] = {
    "g": 1.0,
    "ml": 1.0,
    "yemek kaşığı": 15.0,
    "tatlı kaşığı": 8.0,
    "çay kaşığı": 5.0,
    "su bardağı": 200.0,
    "çay bardağı": 100.0,
    "fincan": 70.0,
    "kupa": 250.0,
    "kase": 220.0,
    "dilim": 30.0,
    "avuç": 30.0,
    "porsiyon": 220.0,
    "tabak": 250.0,
    "küçük tabak": 180.0,
    "büyük tabak": 330.0,
    "kepçe": 120.0,
    "kibrit kutusu": 30.0,
    "adet": 50.0,
    "tutam": 5.0,
    "demet": 50.0,
    "dal": 15.0,
}


def turkish_lower(text: str) -> str:
    """Lowercase text using Turkish dotted/dotless I rules."""
    return text.replace("İ", "i").replace("I", "ı").lower()


def normalize_unit(unit: Optional[str]) -> str:
    """Normalize Turkish unit aliases to canonical form."""
    if not unit:
        return "g"
    cleaned = " ".join(turkish_lower(unit).strip().split())
    return UNIT_CANONICAL_MAP.get(cleaned, cleaned)


def normalize_stored_quantity(
    quantity: float,
    requested_unit: str,
    canonical_unit: str,
) -> float:
    """Scale stored display quantity by 1000x when kg -> g or lt -> ml conversion occurs."""
    raw_canonical = normalize_unit(requested_unit)
    qty = float(quantity)
    if raw_canonical == "kg" and canonical_unit == "g":
        return round(qty * 1000.0, 2)
    if raw_canonical == "lt" and canonical_unit == "ml":
        return round(qty * 1000.0, 2)
    return round(qty, 2)


def resolve_grams(
    *,
    quantity: float,
    unit: str,
    unit_grams_map: Optional[dict[str, float]] = None,
    explicit_grams: Optional[float] = None,
) -> tuple[float, str]:
    """Convert (quantity, unit) to exact grams and return (grams, canonical_unit)."""
    raw_lower = " ".join(turkish_lower(unit or "g").strip().split())
    canonical = normalize_unit(unit)

    if explicit_grams is not None:
        return round(float(explicit_grams), 1), canonical

    if canonical == "kg":
        return round(float(quantity) * 1000.0, 1), "g"
    if canonical == "lt":
        return round(float(quantity) * 1000.0, 1), "ml"

    unit_map = unit_grams_map or {}
    # 1. Check food-specific raw unit key first (e.g. "bardak": 100.0 on Türk Çayı)
    grams_per_unit: Optional[float] = None
    resolved_unit = canonical
    if raw_lower in unit_map:
        grams_per_unit = float(unit_map[raw_lower])
        if canonical in unit_map and float(unit_map[canonical]) != grams_per_unit:
            resolved_unit = raw_lower

    # 2. Fall back to exact canonical unit key
    if grams_per_unit is None:
        grams_per_unit = unit_map.get(canonical)

    # 3. Fall back to normalized key scan in unit_map
    if grams_per_unit is None:
        for k, v in unit_map.items():
            if normalize_unit(k) == canonical:
                grams_per_unit = float(v)
                break

    if grams_per_unit is None:
        grams_per_unit = GLOBAL_UNIT_FALLBACK_GRAMS.get(canonical, 100.0)

    return round(float(quantity) * float(grams_per_unit), 1), resolved_unit


def scale_nutrition_from_per_100g(
    per_100g: NutritionTotals, grams: float
) -> NutritionTotals:
    """Scale per-100g nutrition linearly and deterministically by grams."""
    factor = float(grams) / 100.0
    data = {
        field: round(float(getattr(per_100g, field)) * factor, decimals)
        for field, decimals in NUTRIENT_DECIMALS.items()
    }
    return NutritionTotals(**data)


def scale_nutrition_by_factor(
    nutrition: NutritionTotals, factor: float
) -> NutritionTotals:
    """Scale an existing NutritionTotals object by a serving multiplier."""
    data = {
        field: round(float(getattr(nutrition, field)) * float(factor), decimals)
        for field, decimals in NUTRIENT_DECIMALS.items()
    }
    return NutritionTotals(**data)


def sum_nutrition(items: Iterable[NutritionTotals]) -> NutritionTotals:
    """Sum a sequence of NutritionTotals deterministically with consistent rounding."""
    accum = {field: 0.0 for field in NUTRIENT_DECIMALS}
    for item in items:
        for field in NUTRIENT_DECIMALS:
            accum[field] += float(getattr(item, field))
    rounded = {
        field: round(accum[field], decimals)
        for field, decimals in NUTRIENT_DECIMALS.items()
    }
    return NutritionTotals(**rounded)


def nutrition_from_orm(obj: object) -> NutritionTotals:
    """Extract NutritionTotals from any ORM model carrying the 12 nutrient columns."""
    return NutritionTotals(
        **{
            field: round(float(getattr(obj, field, 0.0)), decimals)
            for field, decimals in NUTRIENT_DECIMALS.items()
        }
    )


def apply_nutrition_to_orm(obj: object, nutrition: NutritionTotals) -> None:
    """Copy all 12 nutrient fields from NutritionTotals onto an ORM model instance."""
    for field, decimals in NUTRIENT_DECIMALS.items():
        setattr(obj, field, round(float(getattr(nutrition, field)), decimals))


def infer_composite_icon_key(
    name: str,
    explicit_icon_key: Optional[str] = None,
    ingredient_icons: Optional[list[str]] = None,
) -> str:
    """Pick a valid icon_key for a composite meal based on explicit input, name, or ingredients."""
    if explicit_icon_key and explicit_icon_key in ICON_KEYS:
        return explicit_icon_key

    lowered = turkish_lower(name)
    keyword_rules: tuple[tuple[tuple[str, ...], str], ...] = (
        (("yumurta", "omlet", "menemen", "sahanda"), "ic_food_egg"),
        (("salata", "çorba", "corba", "sebze", "ıspanak", "ispanak", "brokoli"), "ic_food_vegetable"),
        (("köfte", "kofte", "tavuk", "et", "kebap", "balık", "balik", "somon", "ton", "sucuk", "kıyma"), "ic_food_meat"),
        (("peynir", "tost"), "ic_food_cheese"),
        (("yoğurt", "yogurt", "süt", "sut", "ayran", "smoothie"), "ic_food_dairy"),
        (("yulaf", "pilav", "makarna", "ekmek", "sandviç", "sandvic", "börek", "borek"), "ic_food_bread"),
        (("kahve", "çay", "cay", "latte", "içecek"), "ic_food_drink"),
        (("meyve", "muz", "elma", "çilek", "cilek"), "ic_food_fruit"),
    )
    for keywords, icon_key in keyword_rules:
        if any(kw in lowered for kw in keywords):
            return icon_key

    if ingredient_icons:
        for icon in ingredient_icons:
            if icon in ICON_KEYS and icon != "ic_food_default":
                return icon

    return "ic_food_default"


def serialize_food_item(food: FoodItem) -> FoodItemResponse:
    """Serialize FoodItem ORM row to FoodItemResponse."""
    return FoodItemResponse(
        id=food.id,
        name_tr=food.name_tr,
        aliases=list(food.aliases or []),
        category=food.category,
        icon_key=food.icon_key,
        is_custom=food.is_custom,
        nutrition_per_100g=nutrition_from_orm(food),
        default_unit=food.default_unit,
        unit_grams_map=dict(food.unit_grams_map or {"g": 1.0}),
    )


def serialize_ingredient(
    ing: MealIngredient | SavedMealTemplateIngredient,
) -> MealIngredientResponse:
    """Serialize a MealIngredient or SavedMealTemplateIngredient row."""
    return MealIngredientResponse(
        id=ing.id,
        food_item_id=ing.food_item_id,
        name=ing.name,
        icon_key=ing.icon_key,
        quantity=round(float(ing.quantity), 2),
        unit=ing.unit,
        grams=round(float(ing.grams), 1),
        nutrition=nutrition_from_orm(ing),
    )


def serialize_meal_entry(meal: MealEntry) -> MealEntryResponse:
    """Serialize MealEntry ORM row with full child ingredients."""
    return MealEntryResponse(
        id=meal.id,
        log_date=meal.log_date,
        meal_type=MealType(meal.meal_type),
        name=meal.name,
        is_composite=meal.is_composite,
        icon_key=meal.icon_key,
        food_item_id=meal.food_item_id,
        quantity=round(float(meal.quantity), 2),
        unit=meal.unit,
        grams=round(float(meal.grams), 1),
        nutrition=nutrition_from_orm(meal),
        ingredients=[serialize_ingredient(ing) for ing in (meal.ingredients or [])],
        created_at=meal.created_at,
    )


def serialize_template(template: SavedMealTemplate) -> SavedMealTemplateResponse:
    """Serialize SavedMealTemplate ORM row with ingredients."""
    return SavedMealTemplateResponse(
        id=template.id,
        name=template.name,
        icon_key=template.icon_key,
        default_meal_type=MealType(template.default_meal_type)
        if template.default_meal_type
        else None,
        grams=round(float(template.grams), 1),
        nutrition=nutrition_from_orm(template),
        ingredients=[serialize_ingredient(ing) for ing in (template.ingredients or [])],
        created_at=template.created_at,
    )

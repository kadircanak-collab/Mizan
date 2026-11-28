"""Built-in Turkish composite dish & home-cooked recipe knowledge database.

Provides realistic per-plate ('1 tabak' / '1 porsiyon' / '1 kase') ingredient breakdowns
with exact macro + 8 key micronutrient profiles for 45+ popular Turkish dishes.
Works 100% offline/without an API key and pairs seamlessly with Gemini AI for any dish
not yet listed here.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Optional

from app.schemas import NutritionTotals


@dataclass(frozen=True)
class RecipeIngredientSpec:
    """Single ingredient inside a standard 1-serving Turkish dish recipe."""

    name: str
    quantity: float
    unit: str
    grams: float
    icon_key: str
    # Optional exact match to seeded FoodItem.name_tr for automatic DB linkage
    catalog_name_tr: Optional[str] = None
    # Per-100g nutrition fallback (used when ingredient is not in FoodItem catalog)
    per_100g: Optional[NutritionTotals] = None


@dataclass(frozen=True)
class TurkishRecipeSpec:
    """Standard 1-serving composite Turkish dish specification."""

    name_tr: str
    aliases: tuple[str, ...]
    icon_key: str
    default_unit: str  # "tabak", "kase", "porsiyon", "adet", "dilim"
    ingredients: tuple[RecipeIngredientSpec, ...]
    unit_multipliers: dict[str, float] = field(default_factory=dict)


# Shared per-100g nutritional profiles for common Turkish cooking staples not yet in FoodItem catalog
_N_DANA_KUSBASI = NutritionTotals(
    calories=215.0, protein_g=26.0, carbs_g=0.0, fat_g=12.0,
    fiber_g=0.0, sugar_g=0.0, sodium_mg=68.0, calcium_mg=14.0,
    iron_mg=2.6, vitamin_c_mg=0.0, vitamin_d_mcg=0.1, vitamin_b12_mcg=2.4,
)
_N_SALCA = NutritionTotals(
    calories=82.0, protein_g=4.3, carbs_g=18.9, fat_g=0.5,
    fiber_g=4.1, sugar_g=12.2, sodium_mg=790.0, calcium_mg=36.0,
    iron_mg=3.0, vitamin_c_mg=21.9, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_PATLICAN = NutritionTotals(
    calories=25.0, protein_g=1.0, carbs_g=5.9, fat_g=0.2,
    fiber_g=3.0, sugar_g=3.5, sodium_mg=2.0, calcium_mg=9.0,
    iron_mg=0.23, vitamin_c_mg=2.2, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_TAZE_FASULYE = NutritionTotals(
    calories=31.0, protein_g=1.8, carbs_g=7.0, fat_g=0.2,
    fiber_g=2.7, sugar_g=3.3, sodium_mg=6.0, calcium_mg=37.0,
    iron_mg=1.03, vitamin_c_mg=12.2, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_BEZELYE = NutritionTotals(
    calories=81.0, protein_g=5.4, carbs_g=14.5, fat_g=0.4,
    fiber_g=5.7, sugar_g=5.7, sodium_mg=5.0, calcium_mg=25.0,
    iron_mg=1.47, vitamin_c_mg=40.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_KABAK = NutritionTotals(
    calories=17.0, protein_g=1.2, carbs_g=3.1, fat_g=0.3,
    fiber_g=1.0, sugar_g=2.5, sodium_mg=8.0, calcium_mg=16.0,
    iron_mg=0.37, vitamin_c_mg=17.9, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_PIRASA = NutritionTotals(
    calories=61.0, protein_g=1.5, carbs_g=14.2, fat_g=0.3,
    fiber_g=1.8, sugar_g=3.9, sodium_mg=20.0, calcium_mg=59.0,
    iron_mg=2.1, vitamin_c_mg=12.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_BARBUNYA = NutritionTotals(
    calories=143.0, protein_g=9.0, carbs_g=26.2, fat_g=0.6,
    fiber_g=9.0, sugar_g=0.3, sodium_mg=2.0, calcium_mg=46.0,
    iron_mg=2.09, vitamin_c_mg=0.8, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_ASMA_YAPRAGI = NutritionTotals(
    calories=93.0, protein_g=5.6, carbs_g=17.3, fat_g=2.1,
    fiber_g=11.0, sugar_g=6.3, sodium_mg=9.0, calcium_mg=363.0,
    iron_mg=2.63, vitamin_c_mg=11.1, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_YUFKA = NutritionTotals(
    calories=275.0, protein_g=8.5, carbs_g=56.0, fat_g=1.6,
    fiber_g=2.4, sugar_g=1.2, sodium_mg=490.0, calcium_mg=20.0,
    iron_mg=1.4, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_HAMUR_MANTI = NutritionTotals(
    calories=260.0, protein_g=8.2, carbs_g=52.0, fat_g=1.8,
    fiber_g=2.2, sugar_g=1.0, sodium_mg=320.0, calcium_mg=18.0,
    iron_mg=1.5, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_PIDE_HAMURU = NutritionTotals(
    calories=268.0, protein_g=8.4, carbs_g=54.5, fat_g=1.5,
    fiber_g=2.3, sugar_g=2.0, sodium_mg=510.0, calcium_mg=22.0,
    iron_mg=1.3, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_DONER_ET = NutritionTotals(
    calories=248.0, protein_g=24.5, carbs_g=1.2, fat_g=16.0,
    fiber_g=0.0, sugar_g=0.3, sodium_mg=540.0, calcium_mg=16.0,
    iron_mg=2.5, vitamin_c_mg=0.0, vitamin_d_mcg=0.2, vitamin_b12_mcg=2.5,
)
_N_SERBET_BAKLAVA = NutritionTotals(
    calories=310.0, protein_g=0.0, carbs_g=78.0, fat_g=0.0,
    fiber_g=0.0, sugar_g=76.0, sodium_mg=2.0, calcium_mg=2.0,
    iron_mg=0.05, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_ANTEP_FISTIGI = NutritionTotals(
    calories=560.0, protein_g=20.2, carbs_g=27.2, fat_g=45.3,
    fiber_g=10.6, sugar_g=7.7, sodium_mg=1.0, calcium_mg=105.0,
    iron_mg=3.92, vitamin_c_mg=5.6, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_SEKER = NutritionTotals(
    calories=387.0, protein_g=0.0, carbs_g=100.0, fat_g=0.0,
    fiber_g=0.0, sugar_g=100.0, sodium_mg=1.0, calcium_mg=1.0,
    iron_mg=0.05, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_TARHANA_TOZ = NutritionTotals(
    calories=355.0, protein_g=13.5, carbs_g=64.0, fat_g=4.5,
    fiber_g=4.8, sugar_g=4.5, sodium_mg=1150.0, calcium_mg=95.0,
    iron_mg=2.2, vitamin_c_mg=8.0, vitamin_d_mcg=0.1, vitamin_b12_mcg=0.3,
)
_N_ENGINAR = NutritionTotals(
    calories=47.0, protein_g=3.3, carbs_g=10.5, fat_g=0.2,
    fiber_g=5.4, sugar_g=1.0, sodium_mg=94.0, calcium_mg=44.0,
    iron_mg=1.28, vitamin_c_mg=11.7, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_KISIR_BULGUR = NutritionTotals(
    calories=140.0, protein_g=4.8, carbs_g=29.0, fat_g=0.5,
    fiber_g=5.2, sugar_g=0.4, sodium_mg=8.0, calcium_mg=14.0,
    iron_mg=1.1, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_NAR_EKSISI = NutritionTotals(
    calories=260.0, protein_g=0.4, carbs_g=65.0, fat_g=0.0,
    fiber_g=0.2, sugar_g=52.0, sodium_mg=18.0, calcium_mg=20.0,
    iron_mg=0.4, vitamin_c_mg=5.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_KURU_FASULYE_HAS = NutritionTotals(
    calories=139.0, protein_g=9.7, carbs_g=25.1, fat_g=0.5,
    fiber_g=6.3, sugar_g=0.4, sodium_mg=2.0, calcium_mg=90.0,
    iron_mg=3.7, vitamin_c_mg=0.0, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)
_N_NOHUT_HAS = NutritionTotals(
    calories=164.0, protein_g=8.9, carbs_g=27.4, fat_g=2.6,
    fiber_g=7.6, sugar_g=4.8, sodium_mg=7.0, calcium_mg=49.0,
    iron_mg=2.89, vitamin_c_mg=1.3, vitamin_d_mcg=0.0, vitamin_b12_mcg=0.0,
)

DEFAULT_PLATE_MULTIPLIERS: dict[str, float] = {
    "tabak": 1.0,
    "porsiyon": 1.0,
    "küçük tabak": 0.72,
    "büyük tabak": 1.32,
    "kase": 0.85,
    "kepçe": 0.45,
    "adet": 1.0,
    "dilim": 1.0,
}

DEFAULT_BOWL_MULTIPLIERS: dict[str, float] = {
    "kase": 1.0,
    "tabak": 1.1,
    "porsiyon": 1.0,
    "küçük tabak": 0.8,
    "büyük tabak": 1.35,
    "kepçe": 0.5,
    "su bardağı": 0.85,
}

DEFAULT_PIECE_MULTIPLIERS: dict[str, float] = {
    "adet": 1.0,
    "porsiyon": 1.0,
    "tabak": 1.0,
    "dilim": 1.0,
}

TURKISH_RECIPES: tuple[TurkishRecipeSpec, ...] = (
    # -----------------------------------------------------------------------
    # 1. Tencere & Bakliyat Yemekleri (Stews & Legumes)
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Etli Kuru Fasulye",
        aliases=(
            "etli kuru fasulye",
            "etli kuru fasulyeli yemek",
            "etli kuru fasulye yemegi",
            "kuru fasulyeli etli yemek",
            "etli fasulye",
            "etli fasulye yemegi",
            "kuru fasulye etli",
            "kuru fasulyeli yemek",
            "kuru fasulye yemegi",
        ),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Kuru Fasulye (Haşlanmış)", 150.0, "g", 150.0, "ic_food_bread", per_100g=_N_KURU_FASULYE_HAS),
            RecipeIngredientSpec("Dana Kuşbaşı", 60.0, "g", 60.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 18.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Zeytinyağlı Kuru Fasulye",
        aliases=(
            "zeytinyagli kuru fasulye",
            "etsiz kuru fasulye",
            "sade kuru fasulye",
        ),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Kuru Fasulye (Haşlanmış)", 180.0, "g", 180.0, "ic_food_bread", per_100g=_N_KURU_FASULYE_HAS),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 18.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Etli Nohut Yemeği",
        aliases=(
            "etli nohut",
            "etli nohut yemegi",
            "nohutlu etli yemek",
            "nohut yemegi",
            "etli nohutlu yemek",
        ),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Nohut (Haşlanmış)", 150.0, "g", 150.0, "ic_food_bread", per_100g=_N_NOHUT_HAS),
            RecipeIngredientSpec("Dana Kuşbaşı", 55.0, "g", 55.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Kuru Soğan", 30.0, "g", 30.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Barbunya Pilaki",
        aliases=("barbunya pilaki", "zeytinyagli barbunya", "barbunya yemegi", "barbunya"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Barbunya (Haşlanmış)", 150.0, "g", 150.0, "ic_food_bread", per_100g=_N_BARBUNYA),
            RecipeIngredientSpec("Havuç", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Havuç"),
            RecipeIngredientSpec("Haşlanmış Patates", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Domates", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Domates"),
        ),
    ),
    # -----------------------------------------------------------------------
    # 2. Sebze & Kıymalı Ev Yemekleri
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Karnıyarık",
        aliases=("karniyarik", "karniyarik yemegi", "kiymali karniyarik"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Patlıcan", 140.0, "g", 140.0, "ic_food_vegetable", per_100g=_N_PATLICAN),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 75.0, "g", 75.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Ayçiçek Yağı", 1.5, "yemek kaşığı", 20.0, "ic_food_oil", catalog_name_tr="Ayçiçek Yağı"),
            RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
            RecipeIngredientSpec("Yeşil Biber", 25.0, "g", 25.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="İmam Bayıldı",
        aliases=("imam bayildi", "imambayildi", "zeytinyagli imam bayildi"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Patlıcan", 160.0, "g", 160.0, "ic_food_vegetable", per_100g=_N_PATLICAN),
            RecipeIngredientSpec("Kuru Soğan", 60.0, "g", 60.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
            RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Zeytinyağı", 1.5, "yemek kaşığı", 20.0, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Patlıcan Musakka",
        aliases=("patlican musakka", "musakka", "kiymali musakka"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Patlıcan", 140.0, "g", 140.0, "ic_food_vegetable", per_100g=_N_PATLICAN),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 70.0, "g", 70.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Ayçiçek Yağı", 1.5, "yemek kaşığı", 20.0, "ic_food_oil", catalog_name_tr="Ayçiçek Yağı"),
            RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Kuru Soğan", 30.0, "g", 30.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Zeytinyağlı Taze Fasulye",
        aliases=("taze fasulye yemegi", "zeytinyagli taze fasulye", "taze fasulye"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Taze Fasulye", 170.0, "g", 170.0, "ic_food_vegetable", per_100g=_N_TAZE_FASULYE),
            RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Etli Taze Fasulye",
        aliases=("etli taze fasulye", "etli taze fasulye yemegi"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Taze Fasulye", 150.0, "g", 150.0, "ic_food_vegetable", per_100g=_N_TAZE_FASULYE),
            RecipeIngredientSpec("Dana Kuşbaşı", 55.0, "g", 55.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kıymalı Ispanak Yemeği",
        aliases=("kiymali ispanak", "ispanak yemegi", "etli ispanak", "kiymali ispanak yemegi"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Ispanak", 180.0, "g", 180.0, "ic_food_vegetable", catalog_name_tr="Ispanak"),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 55.0, "g", 55.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Pirinç Pilavı", 30.0, "g", 30.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Kuru Soğan", 30.0, "g", 30.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Etli Bezelye Yemeği",
        aliases=("bezelye yemegi", "etli bezelye", "bezelye", "etli bezelye yemegi"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Bezelye", 110.0, "g", 110.0, "ic_food_vegetable", per_100g=_N_BEZELYE),
            RecipeIngredientSpec("Haşlanmış Patates", 60.0, "g", 60.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Havuç", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Havuç"),
            RecipeIngredientSpec("Dana Kuşbaşı", 45.0, "g", 45.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Sebzeli Türlü",
        aliases=("turlu", "sebzeli turlu", "etli turlu", "turlu yemegi"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Patlıcan", 65.0, "g", 65.0, "ic_food_vegetable", per_100g=_N_PATLICAN),
            RecipeIngredientSpec("Kabak", 65.0, "g", 65.0, "ic_food_vegetable", per_100g=_N_KABAK),
            RecipeIngredientSpec("Taze Fasulye", 55.0, "g", 55.0, "ic_food_vegetable", per_100g=_N_TAZE_FASULYE),
            RecipeIngredientSpec("Haşlanmış Patates", 55.0, "g", 55.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Dana Kuşbaşı", 45.0, "g", 45.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Zeytinyağlı Pırasa Yemeği",
        aliases=("pirasa yemegi", "zeytinyagli pirasa", "pirasa"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Pırasa", 160.0, "g", 160.0, "ic_food_vegetable", per_100g=_N_PIRASA),
            RecipeIngredientSpec("Havuç", 50.0, "g", 50.0, "ic_food_vegetable", catalog_name_tr="Havuç"),
            RecipeIngredientSpec("Pirinç Pilavı", 30.0, "g", 30.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kıymalı Kabak Yemeği",
        aliases=("kabak yemegi", "kiymali kabak", "zeytinyagli kabak"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Kabak", 180.0, "g", 180.0, "ic_food_vegetable", per_100g=_N_KABAK),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 50.0, "g", 50.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Patates Oturtma",
        aliases=("patates oturtma", "kiymali patates", "kiymali patates yemegi", "patates yemegi"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Haşlanmış Patates", 170.0, "g", 170.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 75.0, "g", 75.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Ayçiçek Yağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Ayçiçek Yağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Zeytinyağlı Enginar",
        aliases=("zeytinyagli enginar", "enginar yemegi", "enginar"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Enginar", 140.0, "g", 140.0, "ic_food_vegetable", per_100g=_N_ENGINAR),
            RecipeIngredientSpec("Bezelye", 40.0, "g", 40.0, "ic_food_vegetable", per_100g=_N_BEZELYE),
            RecipeIngredientSpec("Havuç", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Havuç"),
            RecipeIngredientSpec("Haşlanmış Patates", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Zeytinyağlı Yaprak Sarma",
        aliases=("yaprak sarma", "zeytinyagli sarma", "sarma", "zeytinyagli yaprak sarma"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers={"tabak": 1.0, "porsiyon": 1.0, "küçük tabak": 0.7, "büyük tabak": 1.35, "adet": 0.16},
        ingredients=(
            RecipeIngredientSpec("Asma Yaprağı", 45.0, "g", 45.0, "ic_food_vegetable", per_100g=_N_ASMA_YAPRAGI),
            RecipeIngredientSpec("Pirinç Pilavı", 110.0, "g", 110.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Kuru Soğan", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kıymalı Biber Dolması",
        aliases=("biber dolmasi", "biber dolma", "kiymali biber dolma", "dolma", "etli biber dolmasi"),
        icon_key="ic_food_vegetable",
        default_unit="tabak",
        unit_multipliers={"tabak": 1.0, "porsiyon": 1.0, "adet": 0.5, "küçük tabak": 0.75, "büyük tabak": 1.3},
        ingredients=(
            RecipeIngredientSpec("Yeşil Biber", 110.0, "g", 110.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 65.0, "g", 65.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Pirinç Pilavı", 90.0, "g", 90.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Domates", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Domates"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kabak Mücveri",
        aliases=("mucver", "kabak mucveri", "kabak mucver"),
        icon_key="ic_food_vegetable",
        default_unit="porsiyon",
        unit_multipliers={"porsiyon": 1.0, "tabak": 1.0, "adet": 0.35},
        ingredients=(
            RecipeIngredientSpec("Kabak", 130.0, "g", 130.0, "ic_food_vegetable", per_100g=_N_KABAK),
            RecipeIngredientSpec("Yumurta", 0.5, "adet", 27.5, "ic_food_egg", catalog_name_tr="Yumurta"),
            RecipeIngredientSpec("Beyaz Peynir", 25.0, "g", 25.0, "ic_food_cheese", catalog_name_tr="Beyaz Peynir"),
            RecipeIngredientSpec("Ayçiçek Yağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Ayçiçek Yağı"),
            RecipeIngredientSpec("Beyaz Ekmek", 25.0, "g", 25.0, "ic_food_bread", catalog_name_tr="Beyaz Ekmek"),
        ),
    ),
    # -----------------------------------------------------------------------
    # 3. Et, Tavuk, Köfte & Kebap Yemekleri
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Et Sote",
        aliases=("et sote", "dana sote", "sac kavurma", "kavurma"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Dana Kuşbaşı", 130.0, "g", 130.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Domates", 55.0, "g", 55.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Yeşil Biber", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
            RecipeIngredientSpec("Kuru Soğan", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Tavuk Sote",
        aliases=("tavuk sote", "sebzeli tavuk sote", "korili tavuk", "mantarli tavuk sote"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Tavuk Göğsü (Izgara)", 140.0, "g", 140.0, "ic_food_meat", catalog_name_tr="Tavuk Göğsü (Izgara)"),
            RecipeIngredientSpec("Yeşil Biber", 45.0, "g", 45.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
            RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Kültür Mantarı", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Kültür Mantarı"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Tas Kebabı",
        aliases=("tas kebabi", "orman kebabi", "etli patates yemegi"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Dana Kuşbaşı", 110.0, "g", 110.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Haşlanmış Patates", 85.0, "g", 85.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Havuç", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Havuç"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Tereyağı", 1.0, "tatlı kaşığı", 8.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Hünkar Beğendi",
        aliases=("hunkar begendi", "hunkarbegendi"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Dana Kuşbaşı", 110.0, "g", 110.0, "ic_food_meat", per_100g=_N_DANA_KUSBASI),
            RecipeIngredientSpec("Patlıcan", 130.0, "g", 130.0, "ic_food_vegetable", per_100g=_N_PATLICAN),
            RecipeIngredientSpec("Süt (Yarım Yağlı)", 70.0, "ml", 72.0, "ic_food_dairy", catalog_name_tr="Süt (Yarım Yağlı)"),
            RecipeIngredientSpec("Kaşar Peyniri", 25.0, "g", 25.0, "ic_food_cheese", catalog_name_tr="Kaşar Peyniri"),
            RecipeIngredientSpec("Tereyağı", 1.0, "yemek kaşığı", 14.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="İzmir Köfte",
        aliases=("izmir kofte", "sulu kofte", "patatesli kofte", "fırında kofte patates"),
        icon_key="ic_food_meat",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Izgara Köfte", 110.0, "g", 110.0, "ic_food_meat", catalog_name_tr="Izgara Köfte"),
            RecipeIngredientSpec("Haşlanmış Patates", 100.0, "g", 100.0, "ic_food_vegetable", catalog_name_tr="Haşlanmış Patates"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 18.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Ayçiçek Yağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Ayçiçek Yağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="İskender Kebap",
        aliases=("iskender", "iskender kebap", "bursa iskender"),
        icon_key="ic_food_meat",
        default_unit="porsiyon",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Yaprak Et Döner", 130.0, "g", 130.0, "ic_food_meat", per_100g=_N_DONER_ET),
            RecipeIngredientSpec("Pide Ekmeği", 90.0, "g", 90.0, "ic_food_bread", per_100g=_N_PIDE_HAMURU),
            RecipeIngredientSpec("Tereyağı", 1.5, "yemek kaşığı", 21.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
            RecipeIngredientSpec("Yoğurt (Tam Yağlı)", 75.0, "g", 75.0, "ic_food_dairy", catalog_name_tr="Yoğurt (Tam Yağlı)"),
            RecipeIngredientSpec("Domates Salçası", 1.5, "yemek kaşığı", 25.0, "ic_food_vegetable", per_100g=_N_SALCA),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Adana / Urfa Kebap",
        aliases=("adana kebap", "urfa kebap", "adana durum", "kebap"),
        icon_key="ic_food_meat",
        default_unit="porsiyon",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 160.0, "g", 160.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Lavaş Ekmeği", 1.0, "adet", 60.0, "ic_food_bread", catalog_name_tr="Lavaş Ekmeği"),
            RecipeIngredientSpec("Domates", 60.0, "g", 60.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Yeşil Biber", 30.0, "g", 30.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Et Döner Dürüm",
        aliases=("et doner durum", "doner durum", "et doner", "tavuk doner durum"),
        icon_key="ic_food_meat",
        default_unit="adet",
        unit_multipliers=DEFAULT_PIECE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Yaprak Et Döner", 100.0, "g", 100.0, "ic_food_meat", per_100g=_N_DONER_ET),
            RecipeIngredientSpec("Lavaş Ekmeği", 1.0, "adet", 70.0, "ic_food_bread", catalog_name_tr="Lavaş Ekmeği"),
            RecipeIngredientSpec("Domates", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Marul / Yeşil Salata", 25.0, "g", 25.0, "ic_food_vegetable", catalog_name_tr="Marul / Yeşil Salata"),
        ),
    ),
    # -----------------------------------------------------------------------
    # 4. Hamur İşleri, Mantı, Pide & Makarnalar
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Kayseri Mantısı (Yoğurtlu)",
        aliases=("manti", "kayseri mantisi", "yogurtlu manti", "ev mantisi", "manti yemegi"),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Mantı Hamuru", 120.0, "g", 120.0, "ic_food_bread", per_100g=_N_HAMUR_MANTI),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 55.0, "g", 55.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Yoğurt (Tam Yağlı)", 80.0, "g", 80.0, "ic_food_dairy", catalog_name_tr="Yoğurt (Tam Yağlı)"),
            RecipeIngredientSpec("Tereyağı", 1.0, "yemek kaşığı", 14.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "tatlı kaşığı", 10.0, "ic_food_vegetable", per_100g=_N_SALCA),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Lahmacun",
        aliases=("lahmacun", "fındık lahmacun"),
        icon_key="ic_food_meat",
        default_unit="adet",
        unit_multipliers=DEFAULT_PIECE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Lahmacun Hamuru", 85.0, "g", 85.0, "ic_food_bread", per_100g=_N_PIDE_HAMURU),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 45.0, "g", 45.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Domates", 30.0, "g", 30.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Maydanoz", 10.0, "g", 10.0, "ic_food_vegetable", catalog_name_tr="Maydanoz"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kıymalı Pide",
        aliases=("kiymali pide", "kusbasili pide", "etli ekmek", "pide"),
        icon_key="ic_food_bread",
        default_unit="porsiyon",
        unit_multipliers=DEFAULT_PIECE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Pide Hamuru", 150.0, "g", 150.0, "ic_food_bread", per_100g=_N_PIDE_HAMURU),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 85.0, "g", 85.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Tereyağı", 1.0, "tatlı kaşığı", 8.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
            RecipeIngredientSpec("Domates", 35.0, "g", 35.0, "ic_food_vegetable", catalog_name_tr="Domates"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kaşarlı Pide",
        aliases=("kasarli pide", "peynirli pide", "karisik pide"),
        icon_key="ic_food_cheese",
        default_unit="porsiyon",
        unit_multipliers=DEFAULT_PIECE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Pide Hamuru", 150.0, "g", 150.0, "ic_food_bread", per_100g=_N_PIDE_HAMURU),
            RecipeIngredientSpec("Kaşar Peyniri", 75.0, "g", 75.0, "ic_food_cheese", catalog_name_tr="Kaşar Peyniri"),
            RecipeIngredientSpec("Tereyağı", 1.0, "tatlı kaşığı", 8.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Peynirli Su Böreği",
        aliases=("su boregi", "peynirli borek", "tepsi boregi", "borek", "sigara boregi"),
        icon_key="ic_food_bread",
        default_unit="dilim",
        unit_multipliers={"dilim": 1.0, "porsiyon": 1.2, "tabak": 1.3, "adet": 1.0},
        ingredients=(
            RecipeIngredientSpec("Yufka", 85.0, "g", 85.0, "ic_food_bread", per_100g=_N_YUFKA),
            RecipeIngredientSpec("Beyaz Peynir", 45.0, "g", 45.0, "ic_food_cheese", catalog_name_tr="Beyaz Peynir"),
            RecipeIngredientSpec("Yumurta", 0.5, "adet", 27.5, "ic_food_egg", catalog_name_tr="Yumurta"),
            RecipeIngredientSpec("Tereyağı", 1.0, "tatlı kaşığı", 10.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kıymalı Makarna",
        aliases=("kiymali makarna", "bolonez makarna", "soslu makarna", "salcali makarna"),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Haşlanmış Makarna", 180.0, "g", 180.0, "ic_food_bread", catalog_name_tr="Haşlanmış Makarna"),
            RecipeIngredientSpec("Dana Kıyma (Orta Yağlı)", 65.0, "g", 65.0, "ic_food_meat", catalog_name_tr="Dana Kıyma (Orta Yağlı)"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 10.0, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Fırında Makarna",
        aliases=("firinda makarna", "besamelli makarna", "kasarli firin makarna"),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers={"tabak": 1.0, "porsiyon": 1.0, "dilim": 0.9, "küçük tabak": 0.75, "büyük tabak": 1.3},
        ingredients=(
            RecipeIngredientSpec("Haşlanmış Makarna", 170.0, "g", 170.0, "ic_food_bread", catalog_name_tr="Haşlanmış Makarna"),
            RecipeIngredientSpec("Kaşar Peyniri", 45.0, "g", 45.0, "ic_food_cheese", catalog_name_tr="Kaşar Peyniri"),
            RecipeIngredientSpec("Süt (Yarım Yağlı)", 80.0, "ml", 82.0, "ic_food_dairy", catalog_name_tr="Süt (Yarım Yağlı)"),
            RecipeIngredientSpec("Tereyağı", 1.0, "yemek kaşığı", 14.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Şehriyeli Pirinç Pilavı",
        aliases=("sehriyeli pirinc pilavi", "tereyagli pirinc pilavi", "pilav", "tavuklu pilav"),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Pirinç Pilavı", 170.0, "g", 170.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Tereyağı", 1.0, "tatlı kaşığı", 8.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Domatesli Bulgur Pilavı",
        aliases=("domatesli bulgur pilavi", "meyhane pilavi", "sebzeli bulgur pilavi"),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Bulgur Pilavı", 160.0, "g", 160.0, "ic_food_bread", catalog_name_tr="Bulgur Pilavı"),
            RecipeIngredientSpec("Domates", 50.0, "g", 50.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Yeşil Biber", 25.0, "g", 25.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "tatlı kaşığı", 8.0, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    # -----------------------------------------------------------------------
    # 5. Çorbalar (Soups)
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Ezogelin Çorbası",
        aliases=("ezogelin corbasi", "ezogelin"),
        icon_key="ic_food_vegetable",
        default_unit="kase",
        unit_multipliers=DEFAULT_BOWL_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Kırmızı Mercimek Çorbası", 180.0, "g", 180.0, "ic_food_vegetable", catalog_name_tr="Kırmızı Mercimek Çorbası"),
            RecipeIngredientSpec("Bulgur Pilavı", 25.0, "g", 25.0, "ic_food_bread", catalog_name_tr="Bulgur Pilavı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "çay kaşığı", 6.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Tereyağı", 1.0, "çay kaşığı", 5.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Tarhana Çorbası",
        aliases=("tarhana corbasi", "tarhana"),
        icon_key="ic_food_vegetable",
        default_unit="kase",
        unit_multipliers=DEFAULT_BOWL_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Ev Tarhanası", 32.0, "g", 32.0, "ic_food_bread", per_100g=_N_TARHANA_TOZ),
            RecipeIngredientSpec("Tereyağı", 1.0, "çay kaşığı", 5.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "çay kaşığı", 6.0, "ic_food_vegetable", per_100g=_N_SALCA),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Yayla Çorbası",
        aliases=("yayla corbasi", "yogurt corbasi"),
        icon_key="ic_food_dairy",
        default_unit="kase",
        unit_multipliers=DEFAULT_BOWL_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Yoğurt (Tam Yağlı)", 80.0, "g", 80.0, "ic_food_dairy", catalog_name_tr="Yoğurt (Tam Yağlı)"),
            RecipeIngredientSpec("Pirinç Pilavı", 40.0, "g", 40.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Yumurta", 0.25, "adet", 14.0, "ic_food_egg", catalog_name_tr="Yumurta"),
            RecipeIngredientSpec("Tereyağı", 1.0, "çay kaşığı", 5.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    # -----------------------------------------------------------------------
    # 6. Kahvaltılık & Salatalar & Mezeler
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Sucuklu Yumurta",
        aliases=("sucuklu yumurta",),
        icon_key="ic_food_egg",
        default_unit="porsiyon",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Yumurta", 2.0, "adet", 110.0, "ic_food_egg", catalog_name_tr="Yumurta"),
            RecipeIngredientSpec("Dana Sucuk", 50.0, "g", 50.0, "ic_food_meat", catalog_name_tr="Dana Sucuk"),
            RecipeIngredientSpec("Tereyağı", 1.0, "tatlı kaşığı", 10.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Menemen",
        aliases=("menemen", "peynirli menemen", "kasarli menemen"),
        icon_key="ic_food_egg",
        default_unit="porsiyon",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Yumurta", 2.0, "adet", 110.0, "ic_food_egg", catalog_name_tr="Yumurta"),
            RecipeIngredientSpec("Domates", 120.0, "g", 120.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Yeşil Biber", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Çoban Salata",
        aliases=("coban salata", "coban salatasi", "mevsim salata", "salata"),
        icon_key="ic_food_vegetable",
        default_unit="kase",
        unit_multipliers=DEFAULT_BOWL_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Domates", 90.0, "g", 90.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Salatalık", 80.0, "g", 80.0, "ic_food_vegetable", catalog_name_tr="Salatalık"),
            RecipeIngredientSpec("Yeşil Biber", 30.0, "g", 30.0, "ic_food_vegetable", catalog_name_tr="Yeşil Biber"),
            RecipeIngredientSpec("Kuru Soğan", 25.0, "g", 25.0, "ic_food_vegetable", catalog_name_tr="Kuru Soğan"),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "tatlı kaşığı", 8.0, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Kısır",
        aliases=("kisir", "kisir salatasi"),
        icon_key="ic_food_bread",
        default_unit="tabak",
        unit_multipliers=DEFAULT_PLATE_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("İnce Bulgur (Şişmiş)", 130.0, "g", 130.0, "ic_food_bread", per_100g=_N_KISIR_BULGUR),
            RecipeIngredientSpec("Zeytinyağı", 1.0, "yemek kaşığı", 13.5, "ic_food_oil", catalog_name_tr="Zeytinyağı"),
            RecipeIngredientSpec("Domates Salçası", 1.0, "yemek kaşığı", 15.0, "ic_food_vegetable", per_100g=_N_SALCA),
            RecipeIngredientSpec("Nar Ekşisi", 1.0, "tatlı kaşığı", 10.0, "ic_food_oil", per_100g=_N_NAR_EKSISI),
            RecipeIngredientSpec("Domates", 40.0, "g", 40.0, "ic_food_vegetable", catalog_name_tr="Domates"),
            RecipeIngredientSpec("Maydanoz", 15.0, "g", 15.0, "ic_food_vegetable", catalog_name_tr="Maydanoz"),
        ),
    ),
    # -----------------------------------------------------------------------
    # 7. Geleneksel Tatlılar
    # -----------------------------------------------------------------------
    TurkishRecipeSpec(
        name_tr="Fırın Sütlaç",
        aliases=("sutlac", "firin sutlac"),
        icon_key="ic_food_dairy",
        default_unit="kase",
        unit_multipliers=DEFAULT_BOWL_MULTIPLIERS,
        ingredients=(
            RecipeIngredientSpec("Süt (Yarım Yağlı)", 180.0, "ml", 185.0, "ic_food_dairy", catalog_name_tr="Süt (Yarım Yağlı)"),
            RecipeIngredientSpec("Pirinç Pilavı", 45.0, "g", 45.0, "ic_food_bread", catalog_name_tr="Pirinç Pilavı"),
            RecipeIngredientSpec("Toz Şeker", 28.0, "g", 28.0, "ic_food_default", per_100g=_N_SEKER),
        ),
    ),
    TurkishRecipeSpec(
        name_tr="Fıstıklı Baklava",
        aliases=("baklava", "fistikli baklava", "cevizli baklava"),
        icon_key="ic_food_default",
        default_unit="dilim",
        unit_multipliers={"dilim": 1.0, "adet": 1.0, "porsiyon": 3.0, "tabak": 3.0},
        ingredients=(
            RecipeIngredientSpec("Baklava Yufkası", 14.0, "g", 14.0, "ic_food_bread", per_100g=_N_YUFKA),
            RecipeIngredientSpec("Antep Fıstığı", 8.0, "g", 8.0, "ic_food_oil", per_100g=_N_ANTEP_FISTIGI),
            RecipeIngredientSpec("Tereyağı", 6.0, "g", 6.0, "ic_food_oil", catalog_name_tr="Tereyağı"),
            RecipeIngredientSpec("Şerbet", 16.0, "g", 16.0, "ic_food_default", per_100g=_N_SERBET_BAKLAVA),
        ),
    ),
)

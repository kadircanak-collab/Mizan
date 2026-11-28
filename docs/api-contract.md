# Mizan REST API Contract (v1.0.0)

Authoritative REST API contract shared between **Mizan Backend (`backend/`)**, **Mizan Android App (`android/`)**, and **QA Test Suite**.

- **Base URL (Local):** `http://localhost:8000`
- **Base URL (Android Emulator):** `http://10.0.2.2:8000`
- **Content-Type:** `application/json; charset=utf-8`
- **Date Format:** ISO-8601 `YYYY-MM-DD` (e.g., `"2026-11-26"`)
- **Timestamp Format:** ISO-8601 UTC (e.g., `"2026-11-26T08:30:00Z"`)

---

## 1. Shared Enums & Constants

### `Sex`
- `"male"` — Erkek (min safe floor: `1500.0 kcal`)
- `"female"` — Kadın (min safe floor: `1200.0 kcal`)

### `ActivityLevel` & Multipliers
| Enum Value | Turkish Label | Multiplier |
|---|---|---|
| `"sedentary"` | Hareketsiz | `1.2` |
| `"light"` | Az Aktif | `1.375` |
| `"moderate"` | Orta Aktif | `1.55` |
| `"active"` | Çok Aktif | `1.725` |
| `"very_active"` | Sporcu / Aşırı Aktif | `1.9` |

### `GoalType`
- `"lose_weight"` (`target_deficit_kcal > 0`)
- `"maintain"` (`target_deficit_kcal == 0`)
- `"gain_weight"` (`target_deficit_kcal < 0`)

### `MealType`
- `"breakfast"` — Kahvaltı
- `"lunch"` — Öğle
- `"dinner"` — Akşam
- `"snack"` — Ara Öğün

### `LightStatus` (Calorie Light Indicator)
Deterministic status derived from `consumed_kcal` vs `daily_calorie_target`:
| `light_status` | Condition | Example `status_message_tr` |
|---|---|---|
| `"under_minimum"` | `consumed_kcal == 0` | `"Henüz öğün eklemedin"` |
| `"under_minimum"` | `0 < consumed_kcal < 0.60 * target` | `"1620 kcal açığın kaldı"` |
| `"ideal_deficit"` | `0.60 * target <= consumed_kcal <= 0.90 * target` | `"420 kcal açığın kaldı"` |
| `"near_target"` | `0.90 * target < consumed_kcal <= target` | `"120 kcal açığın kaldı"` or `"Günlük hedefine tam ulaştın!"` |
| `"over_target"` | `consumed_kcal > target` | `"180 kcal fazla tükettin"` |

### Shared `icon_key` Registry
All `FoodItem`, `MealEntry`, `MealIngredient`, and `SavedMealTemplate` records strictly return one of these 11 icon keys:
- `ic_food_cheese`
- `ic_food_olive`
- `ic_food_egg`
- `ic_food_bread`
- `ic_food_vegetable`
- `ic_food_fruit`
- `ic_food_dairy`
- `ic_food_drink`
- `ic_food_meat`
- `ic_food_oil`
- `ic_food_default`

### `FoodCategory` Values
`"protein"`, `"dairy"`, `"grain"`, `"vegetable"`, `"fruit"`, `"fat_nut"`, `"legume"`, `"beverage"`, `"sweet"`, `"prepared"`, `"other"`

### Shared `NutritionTotals` Object
Used uniformly in `FoodItem.nutrition_per_100g`, `MealIngredient.nutrition`, `MealEntry.nutrition`, `DailySummary.totals`, and `SavedMealTemplate.nutrition`:
```json
{
  "calories": 442.6,
  "protein_g": 23.7,
  "carbs_g": 1.6,
  "fat_g": 37.8,
  "fiber_g": 0.0,
  "sugar_g": 0.6,
  "sodium_mg": 781.5,
  "calcium_mg": 70.7,
  "iron_mg": 3.06,
  "vitamin_c_mg": 0.0,
  "vitamin_d_mcg": 2.35,
  "vitamin_b12_mcg": 1.88
}
```
Rounding precision: 1 decimal place for `calories`, `protein_g`, `carbs_g`, `fat_g`, `fiber_g`, `sugar_g`, `sodium_mg`, `calcium_mg`; 2 decimal places for `iron_mg`, `vitamin_c_mg`, `vitamin_d_mcg`, `vitamin_b12_mcg`.

### 8 Key Micronutrients Daily Reference Values (Sex-Specific DRVs)
Used by `GET /api/v1/days/{log_date}` (`micronutrients` array, computed in `app/services/metabolism.py`):

| `key` | `label_tr` | `unit` | Male (`male`) Reference | Female (`female`) Reference | `is_upper_limit` |
|---|---|---|---|---|---|
| `fiber_g` | Lif | `g` | `30.0` | `25.0` | `false` |
| `sugar_g` | Şeker | `g` | `36.0` | `25.0` | `true` |
| `sodium_mg` | Sodyum | `mg` | `2300.0` | `2300.0` | `true` |
| `calcium_mg` | Kalsiyum | `mg` | `1000.0` | `1000.0` | `false` |
| `iron_mg` | Demir | `mg` | `8.0` | `18.0` | `false` |
| `vitamin_c_mg` | C Vitamini | `mg` | `90.0` | `75.0` | `false` |
| `vitamin_d_mcg` | D Vitamini | `mcg` | `15.0` | `15.0` | `false` |
| `vitamin_b12_mcg` | B12 Vitamini | `mcg` | `2.4` | `2.4` | `false` |

`percent_of_daily = round((consumed / daily_reference) * 100.0, 1)`. When `is_upper_limit` is `true` (`sugar_g`, `sodium_mg`), values approaching or exceeding `100%` indicate a warning ceiling rather than a target goal.

---

## 2. Health Endpoint

### `GET /health`
**Response `200 OK`**
```json
{
  "status": "ok",
  "service": "mizan-api",
  "version": "1.0.0",
  "foods_seeded": 82
}
```

---

## 3. Profile & Metabolism Endpoints

### Formulas (Mifflin-St Jeor)
- **Male BMR:** `round(10 * weight_kg + 6.25 * height_cm - 5 * age + 5, 1)`
- **Female BMR:** `round(10 * weight_kg + 6.25 * height_cm - 5 * age - 161, 1)`
- **TDEE:** `round(bmr * activity_multiplier, 1)`
- **Raw Target:** `round(tdee - target_deficit_kcal, 1)`
- **Daily Target:** `max(min_safe_kcal, raw_target)` (`1500.0` male, `1200.0` female)
- **Safety Warning:** `true` if `raw_target < min_safe_kcal`
- **Macro Targets (25% P / 45% C / 30% F):**
  - `protein_g = round((daily_calorie_target * 0.25) / 4.0, 1)`
  - `carbs_g = round((daily_calorie_target * 0.45) / 4.0, 1)`
  - `fat_g = round((daily_calorie_target * 0.30) / 9.0, 1)`

### `GET /api/v1/profile`
Returns persisted user profile (creates a default profile with `is_onboarded: false` on first run) + live computed metrics.

**Response `200 OK`**
```json
{
  "id": 1,
  "age": 28,
  "height_cm": 175.0,
  "weight_kg": 78.0,
  "sex": "male",
  "activity_level": "moderate",
  "goal_type": "lose_weight",
  "is_onboarded": true,
  "updated_at": "2026-11-26T08:00:00Z",
  "bmr": 1738.8,
  "tdee": 2695.1,
  "activity_multiplier": 1.55,
  "target_deficit_kcal": 500.0,
  "effective_deficit_kcal": 500.0,
  "raw_target": 2195.1,
  "min_safe_kcal": 1500.0,
  "daily_calorie_target": 2195.1,
  "safety_warning": false,
  "safety_warning_message_tr": null,
  "macro_targets": {
    "protein_g": 137.2,
    "carbs_g": 246.9,
    "fat_g": 73.2
  }
}
```

### `PUT /api/v1/profile`
Persists profile changes and sets `is_onboarded = true`.

**Request Body**
```json
{
  "age": 28,
  "height_cm": 175.0,
  "weight_kg": 78.0,
  "sex": "male",
  "activity_level": "moderate",
  "target_deficit_kcal": 500.0,
  "goal_type": "lose_weight"
}
```
> Note: `goal_type` is optional; if omitted, it is derived automatically from the sign of `target_deficit_kcal`.

**Validation Bounds:** `age` (13..120), `height_cm` (100..250), `weight_kg` (30..300), `target_deficit_kcal` (-1500..2000).

**Response `200 OK`** — Same schema as `GET /api/v1/profile`.

### `POST /api/v1/profile/preview`
Calculates live BMR/TDEE/target and safety warning without modifying the database. Ideal for interactive sliders during onboarding.

**Request Body** — Same as `PUT /api/v1/profile`.

**Response `200 OK` (Unsafe deficit example — female requesting 1200 kcal deficit from 1800 TDEE)**
```json
{
  "bmr": 1320.0,
  "tdee": 1584.0,
  "activity_multiplier": 1.2,
  "target_deficit_kcal": 700.0,
  "effective_deficit_kcal": 384.0,
  "raw_target": 884.0,
  "min_safe_kcal": 1200.0,
  "daily_calorie_target": 1200.0,
  "safety_warning": true,
  "safety_warning_message_tr": "Seçtiğin kalori açığı güvenli alt sınırın (1200 kcal) altına düşüyor. Günlük hedefin sağlığın için 1200 kcal olarak sınırlandı.",
  "macro_targets": {
    "protein_g": 75.0,
    "carbs_g": 135.0,
    "fat_g": 40.0
  }
}
```

---

## 4. Food Catalog Endpoints

### `GET /api/v1/foods`
Search the 82+ seeded Turkish & custom foods with Turkish/ASCII folding (`"kasar"` matches `"Kaşar Peyniri"`, `"zeytinyagi"` matches `"Zeytinyağı"`).

**Query Parameters:**
- `q` (optional, string): search term
- `category` (optional, string): filter by category
- `limit` (optional, int, default `50`, `1..200`)
- `offset` (optional, int, default `0`, `>= 0`)

**Response `200 OK`**
```json
{
  "items": [
    {
      "id": 15,
      "name_tr": "Beyaz Peynir",
      "aliases": ["beyaz peyniri", "ezine peyniri", "tam yağlı beyaz peynir", "peynir", "feta"],
      "category": "dairy",
      "icon_key": "ic_food_cheese",
      "is_custom": false,
      "nutrition_per_100g": {
        "calories": 264.0,
        "protein_g": 14.2,
        "carbs_g": 4.1,
        "fat_g": 21.3,
        "fiber_g": 0.0,
        "sugar_g": 4.1,
        "sodium_mg": 917.0,
        "calcium_mg": 493.0,
        "iron_mg": 0.65,
        "vitamin_c_mg": 0.0,
        "vitamin_d_mcg": 0.4,
        "vitamin_b12_mcg": 1.69
      },
      "default_unit": "dilim",
      "unit_grams_map": {
        "g": 1.0,
        "dilim": 30.0,
        "kibrit kutusu": 30.0,
        "adet": 30.0,
        "porsiyon": 40.0
      }
    }
  ],
  "total": 1
}
```

### `GET /api/v1/foods/{food_id}`
Returns a single `FoodItemResponse` (`200 OK`) or `404 Not Found`.

### `POST /api/v1/foods`
Create a custom food item (`is_custom = true`).

**Request Body**
```json
{
  "name_tr": "Ev Yapımı Granola",
  "aliases": ["granola", "yulaflı granola"],
  "category": "grain",
  "icon_key": "ic_food_bread",
  "nutrition_per_100g": {
    "calories": 445.0,
    "protein_g": 11.5,
    "carbs_g": 58.0,
    "fat_g": 18.0,
    "fiber_g": 7.5,
    "sugar_g": 14.0,
    "sodium_mg": 35.0,
    "calcium_mg": 65.0,
    "iron_mg": 3.1,
    "vitamin_c_mg": 0.0,
    "vitamin_d_mcg": 0.0,
    "vitamin_b12_mcg": 0.0
  },
  "default_unit": "yemek kaşığı",
  "unit_grams_map": {
    "g": 1.0,
    "yemek kaşığı": 15.0,
    "kase": 45.0
  }
}
```
**Responses:** `201 Created` (`FoodItemResponse`), `409 Conflict` if `name_tr` already exists.

---

## 5. Daily Summary & History Endpoints

### `GET /api/v1/days/{log_date}`
Returns the complete daily nutrition dashboard for `YYYY-MM-DD`, including Calorie Light status, daily macro & 8-micro progress, and meals grouped into `breakfast`, `lunch`, `dinner`, `snack`.

**Response `200 OK`**
```json
{
  "log_date": "2026-11-26",
  "calorie_status": {
    "consumed_kcal": 575.8,
    "daily_calorie_target": 2195.1,
    "tdee": 2695.1,
    "target_deficit_kcal": 500.0,
    "remaining_kcal": 1619.3,
    "excess_kcal": 0.0,
    "actual_deficit_vs_tdee": 2119.3,
    "progress_ratio": 0.2623,
    "light_status": "under_minimum",
    "status_message_tr": "1619 kcal açığın kaldı"
  },
  "totals": {
    "calories": 575.8,
    "protein_g": 29.6,
    "carbs_g": 4.7,
    "fat_g": 48.9,
    "fiber_g": 0.8,
    "sugar_g": 2.2,
    "sodium_mg": 1324.7,
    "calcium_mg": 289.0,
    "iron_mg": 4.11,
    "vitamin_c_mg": 0.22,
    "vitamin_d_mcg": 2.51,
    "vitamin_b12_mcg": 2.56
  },
  "macro_targets": {
    "protein_g": 137.2,
    "carbs_g": 246.9,
    "fat_g": 73.2
  },
  "micronutrients": [
    {
      "key": "fiber_g",
      "label_tr": "Lif",
      "unit": "g",
      "consumed": 0.8,
      "daily_reference": 30.0,
      "percent_of_daily": 2.7,
      "is_upper_limit": false
    },
    {
      "key": "sugar_g",
      "label_tr": "Şeker",
      "unit": "g",
      "consumed": 2.2,
      "daily_reference": 36.0,
      "percent_of_daily": 6.1,
      "is_upper_limit": true
    },
    {
      "key": "sodium_mg",
      "label_tr": "Sodyum",
      "unit": "mg",
      "consumed": 1324.7,
      "daily_reference": 2300.0,
      "percent_of_daily": 57.6,
      "is_upper_limit": true
    },
    {
      "key": "calcium_mg",
      "label_tr": "Kalsiyum",
      "unit": "mg",
      "consumed": 289.0,
      "daily_reference": 1000.0,
      "percent_of_daily": 28.9,
      "is_upper_limit": false
    },
    {
      "key": "iron_mg",
      "label_tr": "Demir",
      "unit": "mg",
      "consumed": 4.11,
      "daily_reference": 8.0,
      "percent_of_daily": 51.4,
      "is_upper_limit": false
    },
    {
      "key": "vitamin_c_mg",
      "label_tr": "C Vitamini",
      "unit": "mg",
      "consumed": 0.22,
      "daily_reference": 90.0,
      "percent_of_daily": 0.2,
      "is_upper_limit": false
    },
    {
      "key": "vitamin_d_mcg",
      "label_tr": "D Vitamini",
      "unit": "mcg",
      "consumed": 2.51,
      "daily_reference": 15.0,
      "percent_of_daily": 16.7,
      "is_upper_limit": false
    },
    {
      "key": "vitamin_b12_mcg",
      "label_tr": "B12 Vitamini",
      "unit": "mcg",
      "consumed": 2.56,
      "daily_reference": 2.4,
      "percent_of_daily": 106.7,
      "is_upper_limit": false
    }
  ],
  "meals_by_type": {
    "breakfast": [
      {
        "id": 1,
        "log_date": "2026-11-26",
        "meal_type": "breakfast",
        "name": "Sucuklu Yumurta",
        "is_composite": true,
        "icon_key": "ic_food_egg",
        "food_item_id": null,
        "quantity": 1.0,
        "unit": "porsiyon",
        "grams": 173.5,
        "nutrition": {
          "calories": 442.6,
          "protein_g": 23.7,
          "carbs_g": 1.6,
          "fat_g": 37.8,
          "fiber_g": 0.0,
          "sugar_g": 0.6,
          "sodium_mg": 781.5,
          "calcium_mg": 70.7,
          "iron_mg": 3.06,
          "vitamin_c_mg": 0.0,
          "vitamin_d_mcg": 2.35,
          "vitamin_b12_mcg": 1.88
        },
        "ingredients": [
          {
            "id": 1,
            "food_item_id": 1,
            "name": "Yumurta",
            "icon_key": "ic_food_egg",
            "quantity": 2.0,
            "unit": "adet",
            "grams": 110.0,
            "nutrition": {
              "calories": 157.3,
              "protein_g": 13.9,
              "carbs_g": 0.8,
              "fat_g": 10.5,
              "fiber_g": 0.0,
              "sugar_g": 0.4,
              "sodium_mg": 156.2,
              "calcium_mg": 61.6,
              "iron_mg": 1.93,
              "vitamin_c_mg": 0.0,
              "vitamin_d_mcg": 2.2,
              "vitamin_b12_mcg": 0.98
            }
          },
          {
            "id": 2,
            "food_item_id": 3,
            "name": "Dana Sucuk",
            "icon_key": "ic_food_meat",
            "quantity": 50.0,
            "unit": "g",
            "grams": 50.0,
            "nutrition": {
              "calories": 166.0,
              "protein_g": 9.8,
              "carbs_g": 0.8,
              "fat_g": 13.8,
              "fiber_g": 0.0,
              "sugar_g": 0.2,
              "sodium_mg": 625.0,
              "calcium_mg": 9.0,
              "iron_mg": 1.05,
              "vitamin_c_mg": 0.0,
              "vitamin_d_mcg": 0.15,
              "vitamin_b12_mcg": 0.9
            }
          },
          {
            "id": 3,
            "food_item_id": 26,
            "name": "Zeytinyağı",
            "icon_key": "ic_food_oil",
            "quantity": 1.0,
            "unit": "yemek kaşığı",
            "grams": 13.5,
            "nutrition": {
              "calories": 119.3,
              "protein_g": 0.0,
              "carbs_g": 0.0,
              "fat_g": 13.5,
              "fiber_g": 0.0,
              "sugar_g": 0.0,
              "sodium_mg": 0.3,
              "calcium_mg": 0.1,
              "iron_mg": 0.08,
              "vitamin_c_mg": 0.0,
              "vitamin_d_mcg": 0.0,
              "vitamin_b12_mcg": 0.0
            }
          }
        ],
        "created_at": "2026-11-26T08:15:00Z"
      },
      {
        "id": 2,
        "log_date": "2026-11-26",
        "meal_type": "breakfast",
        "name": "Beyaz Peynir",
        "is_composite": false,
        "icon_key": "ic_food_cheese",
        "food_item_id": 15,
        "quantity": 40.0,
        "unit": "g",
        "grams": 40.0,
        "nutrition": {
          "calories": 105.6,
          "protein_g": 5.7,
          "carbs_g": 1.6,
          "fat_g": 8.5,
          "fiber_g": 0.0,
          "sugar_g": 1.6,
          "sodium_mg": 366.8,
          "calcium_mg": 197.2,
          "iron_mg": 0.26,
          "vitamin_c_mg": 0.0,
          "vitamin_d_mcg": 0.16,
          "vitamin_b12_mcg": 0.68
        },
        "ingredients": [],
        "created_at": "2026-11-26T08:16:00Z"
      },
      {
        "id": 3,
        "log_date": "2026-11-26",
        "meal_type": "breakfast",
        "name": "Siyah Zeytin",
        "is_composite": false,
        "icon_key": "ic_food_olive",
        "food_item_id": 20,
        "quantity": 6.0,
        "unit": "adet",
        "grams": 24.0,
        "nutrition": {
          "calories": 27.6,
          "protein_g": 0.2,
          "carbs_g": 1.5,
          "fat_g": 2.6,
          "fiber_g": 0.8,
          "sugar_g": 0.0,
          "sodium_mg": 176.4,
          "calcium_mg": 21.1,
          "iron_mg": 0.79,
          "vitamin_c_mg": 0.22,
          "vitamin_d_mcg": 0.0,
          "vitamin_b12_mcg": 0.0
        },
        "ingredients": [],
        "created_at": "2026-11-26T08:16:30Z"
      }
    ],
    "lunch": [],
    "dinner": [],
    "snack": []
  },
  "meal_type_calories": {
    "breakfast": 575.8,
    "lunch": 0.0,
    "dinner": 0.0,
    "snack": 0.0
  }
}
```

### `GET /api/v1/days/history`
Returns multi-day adherence history chronologically (`start_date` -> `end_date`).

**Query Parameters:**
- `end_date` (optional, `YYYY-MM-DD`, defaults to today)
- `days` (optional, int, default `7`, range `1..90`)

**Response `200 OK`**
```json
{
  "start_date": "2026-11-20",
  "end_date": "2026-11-26",
  "days_count": 7,
  "avg_consumed_kcal": 1842.4,
  "avg_deficit_vs_tdee": 852.7,
  "days_on_target": 5,
  "days": [
    {
      "log_date": "2026-11-20",
      "consumed_kcal": 1950.0,
      "daily_calorie_target": 2195.1,
      "tdee": 2695.1,
      "remaining_kcal": 245.1,
      "actual_deficit_vs_tdee": 745.1,
      "progress_ratio": 0.8883,
      "light_status": "ideal_deficit",
      "meal_count": 6,
      "protein_g": 128.4,
      "carbs_g": 198.2,
      "fat_g": 69.5
    }
  ]
}
```

---

## 6. Meals & Hybrid Turkish NLP Endpoints

### `POST /api/v1/meals`
Creates either a **composite meal** (`is_composite: true` with `ingredients`) or a **simple food** (`is_composite: false`). Server auto-computes grams, macros, and all 8 micros from `food_item_id` unless manual `nutrition` overrides are supplied.

#### Example A — Composite Meal (`Sucuklu Yumurta`)
**Request Body**
```json
{
  "log_date": "2026-11-26",
  "meal_type": "breakfast",
  "is_composite": true,
  "name": "Sucuklu Yumurta",
  "ingredients": [
    { "food_item_id": 1, "quantity": 2, "unit": "adet" },
    { "food_item_id": 3, "quantity": 50, "unit": "g" },
    { "food_item_id": 26, "quantity": 1, "unit": "yemek kaşığı" }
  ]
}
```
**Response `201 Created`** — `MealEntryResponse` with `is_composite: true`, exact summed `nutrition`, and full `ingredients` array.

#### Example B — Simple Food (`40g Beyaz Peynir`)
**Request Body**
```json
{
  "log_date": "2026-11-26",
  "meal_type": "breakfast",
  "is_composite": false,
  "food_item_id": 15,
  "quantity": 40,
  "unit": "g"
}
```
**Response `201 Created`** — `MealEntryResponse` with `is_composite: false`, `icon_key: "ic_food_cheese"`, `ingredients: []`.

### `PUT /api/v1/meals/{meal_id}`
Updates an existing meal entry (slot, name, simple quantity/unit, or composite ingredients list) and deterministically recalculates totals.

**Request Body (all fields optional)**
```json
{
  "name": "Bol Sucuklu Yumurta",
  "meal_type": "breakfast",
  "ingredients": [
    { "food_item_id": 1, "quantity": 2, "unit": "adet" },
    { "food_item_id": 3, "quantity": 70, "unit": "g" },
    { "food_item_id": 26, "quantity": 1, "unit": "yemek kaşığı" }
  ]
}
```
**Responses:** `200 OK` (`MealEntryResponse`), `404 Not Found`.

### `DELETE /api/v1/meals/{meal_id}`
Deletes a meal (cascading child ingredients if composite).

**Response `200 OK`**
```json
{
  "deleted": true,
  "id": 1
}
```

### `POST /api/v1/meals/parse`
Deterministic Turkish natural language meal parser (with optional `LLMParserHook` when configured).

Supports:
- **Composite dishes:** `"Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yemek kaşığı zeytinyağı"`, `"Sucuklu yumurta yaptım içinde 2 adet yumurta 50 gr sucuk 1 yk tereyağı var"`, `"Yulaf lapası (50g yulaf ezmesi, 200ml süt, 1 muz)"`
- **Multiple simple foods:** `"40g beyaz peynir ve 6 adet siyah zeytin, 1 dilim tam buğday ekmek"`
- **Turkish fractions & numbers:** `yarım` (`0.5`), `çeyrek` (`0.25`), `1,5` (`1.5`), `1 buçuk` (`1.5`), `bir`..`on`
- **Preview vs Immediate Save:** Set `save: false` to preview & confirm in UI, or `save: true` (with `log_date` and `meal_type`) to persist immediately.

**Request Body**
```json
{
  "text": "Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yemek kaşığı zeytinyağı",
  "log_date": "2026-11-26",
  "meal_type": "breakfast",
  "save": false
}
```

**Response `200 OK`**
```json
{
  "raw_text": "Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yemek kaşığı zeytinyağı",
  "parser_source": "deterministic",
  "parsed_meals": [
    {
      "name": "Sucuklu Yumurta",
      "is_composite": true,
      "icon_key": "ic_food_egg",
      "food_item_id": null,
      "quantity": 1.0,
      "unit": "porsiyon",
      "grams": 173.5,
      "confidence": 1.0,
      "nutrition": {
        "calories": 442.6,
        "protein_g": 23.7,
        "carbs_g": 1.6,
        "fat_g": 37.8,
        "fiber_g": 0.0,
        "sugar_g": 0.6,
        "sodium_mg": 781.5,
        "calcium_mg": 70.7,
        "iron_mg": 3.06,
        "vitamin_c_mg": 0.0,
        "vitamin_d_mcg": 2.35,
        "vitamin_b12_mcg": 1.88
      },
      "ingredients": [
        {
          "food_item_id": 1,
          "name": "Yumurta",
          "icon_key": "ic_food_egg",
          "quantity": 2.0,
          "unit": "adet",
          "grams": 110.0,
          "confidence": 1.0,
          "nutrition": {
            "calories": 157.3,
            "protein_g": 13.9,
            "carbs_g": 0.8,
            "fat_g": 10.5,
            "fiber_g": 0.0,
            "sugar_g": 0.4,
            "sodium_mg": 156.2,
            "calcium_mg": 61.6,
            "iron_mg": 1.93,
            "vitamin_c_mg": 0.0,
            "vitamin_d_mcg": 2.2,
            "vitamin_b12_mcg": 0.98
          }
        },
        {
          "food_item_id": 3,
          "name": "Dana Sucuk",
          "icon_key": "ic_food_meat",
          "quantity": 50.0,
          "unit": "g",
          "grams": 50.0,
          "confidence": 0.99,
          "nutrition": {
            "calories": 166.0,
            "protein_g": 9.8,
            "carbs_g": 0.8,
            "fat_g": 13.8,
            "fiber_g": 0.0,
            "sugar_g": 0.2,
            "sodium_mg": 625.0,
            "calcium_mg": 9.0,
            "iron_mg": 1.05,
            "vitamin_c_mg": 0.0,
            "vitamin_d_mcg": 0.15,
            "vitamin_b12_mcg": 0.9
          }
        },
        {
          "food_item_id": 26,
          "name": "Zeytinyağı",
          "icon_key": "ic_food_oil",
          "quantity": 1.0,
          "unit": "yemek kaşığı",
          "grams": 13.5,
          "confidence": 1.0,
          "nutrition": {
            "calories": 119.3,
            "protein_g": 0.0,
            "carbs_g": 0.0,
            "fat_g": 13.5,
            "fiber_g": 0.0,
            "sugar_g": 0.0,
            "sodium_mg": 0.3,
            "calcium_mg": 0.1,
            "iron_mg": 0.08,
            "vitamin_c_mg": 0.0,
            "vitamin_d_mcg": 0.0,
            "vitamin_b12_mcg": 0.0
          }
        }
      ]
    }
  ],
  "unrecognized_items": [],
  "saved": false,
  "saved_meal_ids": []
}
```

#### Example — Multiple Simple Foods
Input: `"40g beyaz peynir ve 6 adet siyah zeytin"` -> returns `parsed_meals` containing 2 entries (`is_composite: false`, `Beyaz Peynir` with `ic_food_cheese` and `Siyah Zeytin` with `ic_food_olive`). Any unknown segment is returned verbatim in `unrecognized_items`.

---

## 7. Saved Meal Templates Endpoints

### `GET /api/v1/templates`
Lists all saved reusable composite recipes.

**Response `200 OK`** — `SavedMealTemplateResponse[]`
```json
[
  {
    "id": 1,
    "name": "Benim Sucuklu Yumurtam",
    "icon_key": "ic_food_egg",
    "default_meal_type": "breakfast",
    "grams": 173.5,
    "nutrition": {
      "calories": 442.6,
      "protein_g": 23.7,
      "carbs_g": 1.6,
      "fat_g": 37.8,
      "fiber_g": 0.0,
      "sugar_g": 0.6,
      "sodium_mg": 781.5,
      "calcium_mg": 70.7,
      "iron_mg": 3.06,
      "vitamin_c_mg": 0.0,
      "vitamin_d_mcg": 2.35,
      "vitamin_b12_mcg": 1.88
    },
    "ingredients": [ ... ],
    "created_at": "2026-11-26T08:20:00Z"
  }
]
```

### `POST /api/v1/templates`
Creates a saved template either from `ingredients` OR by cloning an existing `source_meal_id`.

**Request Body (Option A — from ingredients)**
```json
{
  "name": "Benim Sucuklu Yumurtam",
  "default_meal_type": "breakfast",
  "ingredients": [
    { "food_item_id": 1, "quantity": 2, "unit": "adet" },
    { "food_item_id": 3, "quantity": 50, "unit": "g" },
    { "food_item_id": 26, "quantity": 1, "unit": "yemek kaşığı" }
  ]
}
```

**Request Body (Option B — clone existing meal)**
```json
{
  "source_meal_id": 1,
  "name": "Benim Sucuklu Yumurtam"
}
```
**Response `201 Created`** — `SavedMealTemplateResponse`.

### `POST /api/v1/templates/{template_id}/apply`
Logs a saved composite recipe directly onto a day & meal slot, optionally scaled by `servings`.

**Request Body**
```json
{
  "log_date": "2026-11-27",
  "meal_type": "breakfast",
  "servings": 1.0
}
```
**Response `201 Created`** — `MealEntryResponse` (composite meal with all ingredients scaled by `servings`).

### `DELETE /api/v1/templates/{template_id}`
**Response `200 OK`**
```json
{
  "deleted": true,
  "id": 1
}
```

---

## 8. Standard Error Responses

| HTTP Status | Meaning | Body Shape |
|---|---|---|
| `404 Not Found` | Resource ID does not exist | `{ "detail": "Öğün bulunamadı (id=99)." }` |
| `409 Conflict` | Duplicate custom food `name_tr` | `{ "detail": "'...' adında bir besin zaten katalogda mevcut." }` |
| `422 Unprocessable Entity` | Validation error (invalid date, out-of-range value, missing required field) | FastAPI standard `{ "detail": [...] }` or `{ "detail": "..." }` |


---

## 9. Gemini AI Settings & Hybrid Recipe Parsing Extensions (v1.1.0)

### `POST /api/v1/meals/parse` Extensions
- **Optional Request Field:** `use_ai: boolean | null` (`null` = auto: Deterministic + 38+ Built-in Turkish Composite Recipes + SQLite `AiRecipeCache` + Gemini AI fallback; `true` = prefer Gemini AI; `false` = local only).
- **Household Dish Units Supported:** `tabak`, `küçük tabak`, `büyük tabak`, `çukur tabak`, `kepçe`, `kase`, `porsiyon`, plus Turkish conversational verbs & suffixes (`"etli kuru fasulyeli yemekten bir tabak yedim"`).
- **Additional Response Fields:**
  - `parser_source`: `"deterministic" | "recipe_db" | "gemini" | "ai_cache" | "hybrid"`
  - `ai_note_tr`: `string | null` (Turkish explanation shown above the editable preview)
  - `gemini_configured`: `boolean`
- **Ingredient Linkage:** `ParsedIngredientPreview.food_item_id` is `int | null` (non-catalog/AI-estimated ingredients return `null` with complete `nutrition` and `grams`).

### `GET /api/v1/settings/ai`
Returns current Gemini configuration with masked API key:
```json
{
  "configured": true,
  "masked_api_key": "AIza...7890",
  "model": "gemini-2.5-flash",
  "enable_search_grounding": true,
  "cached_recipes_count": 3
}
```

### `PUT /api/v1/settings/ai`
Updates Gemini API key, model, or Google Search Grounding toggle (`api_key: ""` clears saved key; omitting `api_key` preserves existing key). Returns `AiSettingsResponse`.

### `POST /api/v1/settings/ai/test`
Runs a lightweight ping against Gemini API and returns `{ "ok": true, "model": "gemini-2.5-flash", "message_tr": "..." }`.

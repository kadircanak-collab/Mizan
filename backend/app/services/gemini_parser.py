"""Gemini AI nutrition & composite Turkish recipe estimator with SQLite caching."""

from __future__ import annotations

import json
import re
from dataclasses import dataclass
from typing import Any, Optional

import httpx
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.config import settings
from app.models import AiRecipeCache, AppSetting, FoodItem
from app.schemas import (
    AiSettingsResponse,
    AiSettingsUpdateRequest,
    AiTestResponse,
    ICON_KEYS,
    NutritionTotals,
    ParsedIngredientPreview,
    ParsedMealPreview,
)
from app.services.nutrition import (
    NUTRIENT_DECIMALS,
    infer_composite_icon_key,
    normalize_unit,
    scale_nutrition_by_factor,
    sum_nutrition,
    turkish_lower,
)

SETTING_API_KEY = "gemini_api_key"
SETTING_MODEL = "gemini_model"
SETTING_SEARCH_GROUNDING = "gemini_search_grounding"

DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
FALLBACK_GEMINI_MODELS: tuple[str, ...] = (
    "gemini-3.5-flash-lite",
    "gemini-3.5-flash",
    "gemini-3.8-flash",
    "gemini-flash-latest",
)

_SYSTEM_PROMPT = """Sen uzman bir Türk diyetisyen ve beslenme veritabanı asistanısın.
Kullanıcı Türkçe olarak yediği yemeği, tarifi veya öğünü doğal dille anlatacak (örn. "etli kuru fasulyeli yemekten bir tabak yedim", "1 porsiyon beyran çorbası", "yarım tabak hamsili pilav").

Görevin:
1. Kullanıcının yediği yemek(ler)i tanımla ve her biri için gerçekçi, bilimsel (USDA / TürKomp / Türk mutfağı standart porsiyonları) kalori, makro ve 8 mikro besin değerini hesapla.
2. Ev yemeği, tencere yemeği, restoran yemeği veya birden fazla malzemeden oluşan her yemeği `is_composite: true` yap ve içindeki gerçekçi malzemeleri (`ingredients`) gramaj + birim + makro + 8 mikro besin değerleriyle tek tek dök.
   - Örnek porsiyon rehberi: 1 normal tabak tencere yemeği ~250-280g, 1 küçük tabak ~180g, 1 büyük tabak ~330g, 1 kepçe ~120g, 1 kase çorba ~220-250g.
3. Peynir, zeytin, meyve, çay gibi tek bileşenli besinler için `is_composite: false` ve `ingredients: []` döndür.
4. `icon_key` SADECE şu 11 değerden biri olmalıdır:
   ic_food_cheese, ic_food_olive, ic_food_egg, ic_food_bread, ic_food_vegetable, ic_food_fruit, ic_food_dairy, ic_food_drink, ic_food_meat, ic_food_oil, ic_food_default.
5. YANITIN YALNIZCA GEÇERLİ JSON OLMALIDIR (markdown açıklaması veya ekstra metin ekleme).

JSON şeması:
{
  "ai_note_tr": "Kısa Türkçe açıklama (örn: Standart 1 tabak ev yapımı tarife göre tahmin edildi.)",
  "meals": [
    {
      "name": "Etli Kuru Fasulye",
      "is_composite": true,
      "icon_key": "ic_food_meat",
      "quantity": 1.0,
      "unit": "tabak",
      "grams": 275.0,
      "nutrition": {
        "calories": 395.0, "protein_g": 31.2, "carbs_g": 41.8, "fat_g": 11.4,
        "fiber_g": 10.6, "sugar_g": 3.8, "sodium_mg": 380.0, "calcium_mg": 155.0,
        "iron_mg": 7.65, "vitamin_c_mg": 5.5, "vitamin_d_mcg": 0.06, "vitamin_b12_mcg": 1.44
      },
      "ingredients": [
        {
          "name": "Kuru Fasulye (Haşlanmış)",
          "icon_key": "ic_food_bread",
          "quantity": 150.0,
          "unit": "g",
          "grams": 150.0,
          "nutrition": {
            "calories": 208.5, "protein_g": 14.6, "carbs_g": 37.7, "fat_g": 0.8,
            "fiber_g": 9.5, "sugar_g": 0.6, "sodium_mg": 3.0, "calcium_mg": 135.0,
            "iron_mg": 5.55, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.0, "vitamin_b12_mcg": 0.0
          }
        }
      ]
    }
  ]
}"""


@dataclass
class GeminiConfig:
    api_key: Optional[str]
    model: str
    enable_search_grounding: bool

    @property
    def is_configured(self) -> bool:
        return bool(self.api_key and self.api_key.strip())


@dataclass
class GeminiParseResult:
    meals: list[ParsedMealPreview]
    source: str  # "gemini" | "ai_cache"
    ai_note_tr: str


def _get_setting(db: Session, key: str) -> Optional[str]:
    row = db.get(AppSetting, key)
    return row.value if row is not None else None


def _upsert_setting(db: Session, key: str, value: str) -> None:
    row = db.get(AppSetting, key)
    if row is None:
        db.add(AppSetting(key=key, value=value))
    else:
        row.value = value


def mask_api_key(key: Optional[str]) -> Optional[str]:
    if not key or not key.strip():
        return None
    k = key.strip()
    if len(k) <= 8:
        return "****"
    return f"{k[:4]}...{k[-4:]}"


def load_gemini_config(db: Session) -> GeminiConfig:
    """Resolve active Gemini configuration (SQLite AppSetting overrides env)."""
    db_key = _get_setting(db, SETTING_API_KEY)
    if db_key is not None:
        api_key = db_key.strip() or None
    else:
        api_key = (settings.GEMINI_API_KEY or "").strip() or None

    model = (_get_setting(db, SETTING_MODEL) or settings.GEMINI_MODEL or DEFAULT_GEMINI_MODEL).strip()
    raw_grounding = _get_setting(db, SETTING_SEARCH_GROUNDING)
    if raw_grounding is not None:
        grounding = raw_grounding.lower() in ("1", "true", "yes", "on")
    else:
        grounding = bool(settings.GEMINI_SEARCH_GROUNDING)

    return GeminiConfig(
        api_key=api_key,
        model=model or DEFAULT_GEMINI_MODEL,
        enable_search_grounding=grounding,
    )


def get_ai_settings_response(db: Session) -> AiSettingsResponse:
    cfg = load_gemini_config(db)
    cached_count = int(db.scalar(select(func.count(AiRecipeCache.id))) or 0)
    return AiSettingsResponse(
        configured=cfg.is_configured,
        masked_api_key=mask_api_key(cfg.api_key),
        model=cfg.model,
        enable_search_grounding=cfg.enable_search_grounding,
        cached_recipes_count=cached_count,
    )


def update_ai_settings(db: Session, payload: AiSettingsUpdateRequest) -> AiSettingsResponse:
    if payload.api_key is not None:
        _upsert_setting(db, SETTING_API_KEY, payload.api_key.strip())
    if payload.model is not None and payload.model.strip():
        _upsert_setting(db, SETTING_MODEL, payload.model.strip())
    if payload.enable_search_grounding is not None:
        _upsert_setting(
            db,
            SETTING_SEARCH_GROUNDING,
            "true" if payload.enable_search_grounding else "false",
        )
    db.commit()
    return get_ai_settings_response(db)


def _normalize_cache_key(text: str) -> str:
    tr_map = str.maketrans({"ç": "c", "ğ": "g", "ı": "i", "ö": "o", "ş": "s", "ü": "u"})
    low = turkish_lower(text).translate(tr_map)
    low = re.sub(r"[^a-z0-9\s.,]+", " ", low)
    return " ".join(low.split())[:250]


def _clamp_nutrition(raw: Any) -> NutritionTotals:
    if not isinstance(raw, dict):
        return NutritionTotals()
    values: dict[str, float] = {}
    for field, decimals in NUTRIENT_DECIMALS.items():
        try:
            v = max(0.0, float(raw.get(field, 0.0) or 0.0))
        except (TypeError, ValueError):
            v = 0.0
        values[field] = round(v, decimals)
    return NutritionTotals(**values)


def _extract_json_object(text: str) -> Optional[dict[str, Any]]:
    """Extract a JSON object from Gemini output (stripping markdown fences if present)."""
    cleaned = text.strip()
    if cleaned.startswith("```"):
        cleaned = re.sub(r"^```(?:json)?\s*", "", cleaned, flags=re.IGNORECASE)
        cleaned = re.sub(r"\s*```$", "", cleaned)
    try:
        parsed = json.loads(cleaned)
        if isinstance(parsed, dict):
            return parsed
    except json.JSONDecodeError:
        pass

    match = re.search(r"\{.*\}", cleaned, flags=re.DOTALL)
    if match:
        try:
            parsed = json.loads(match.group(0))
            if isinstance(parsed, dict):
                return parsed
        except json.JSONDecodeError:
            return None
    return None


def _convert_ai_meals(
    raw_meals: list[Any],
    catalog_matcher: Any = None,
) -> list[ParsedMealPreview]:
    """Validate and normalize raw Gemini JSON meal dicts into ParsedMealPreview objects."""
    result: list[ParsedMealPreview] = []
    for item in raw_meals:
        if not isinstance(item, dict):
            continue
        name = str(item.get("name") or "").strip()
        if not name:
            continue

        is_composite = bool(item.get("is_composite", False))
        raw_icon = str(item.get("icon_key") or "ic_food_default")
        icon_key = raw_icon if raw_icon in ICON_KEYS else infer_composite_icon_key(name)

        try:
            qty = max(0.1, round(float(item.get("quantity", 1.0) or 1.0), 2))
        except (TypeError, ValueError):
            qty = 1.0
        unit = normalize_unit(str(item.get("unit") or ("tabak" if is_composite else "porsiyon")))
        try:
            grams = max(1.0, round(float(item.get("grams", 200.0) or 200.0), 1))
        except (TypeError, ValueError):
            grams = 200.0

        ingredients: list[ParsedIngredientPreview] = []
        raw_ings = item.get("ingredients") or []
        if is_composite and isinstance(raw_ings, list):
            for ing in raw_ings:
                if not isinstance(ing, dict):
                    continue
                ing_name = str(ing.get("name") or "").strip()
                if not ing_name:
                    continue
                ing_icon = str(ing.get("icon_key") or "ic_food_default")
                if ing_icon not in ICON_KEYS:
                    ing_icon = infer_composite_icon_key(ing_name)
                try:
                    ing_qty = max(0.1, round(float(ing.get("quantity", 1.0) or 1.0), 2))
                except (TypeError, ValueError):
                    ing_qty = 1.0
                ing_unit = normalize_unit(str(ing.get("unit") or "g"))
                try:
                    ing_grams = max(1.0, round(float(ing.get("grams", ing_qty) or ing_qty), 1))
                except (TypeError, ValueError):
                    ing_grams = max(1.0, ing_qty)

                matched_id: Optional[int] = None
                if catalog_matcher is not None:
                    matched_food, conf = catalog_matcher.match(ing_name)
                    if matched_food is not None and conf >= 0.88:
                        matched_id = matched_food.id
                        if ing_icon == "ic_food_default":
                            ing_icon = matched_food.icon_key

                ing_nutrition = _clamp_nutrition(ing.get("nutrition"))
                ingredients.append(
                    ParsedIngredientPreview(
                        food_item_id=matched_id,
                        name=ing_name,
                        icon_key=ing_icon,
                        quantity=ing_qty,
                        unit=ing_unit,
                        grams=ing_grams,
                        confidence=0.85,
                        nutrition=ing_nutrition,
                    )
                )

        if is_composite and ingredients:
            nutrition = sum_nutrition(i.nutrition for i in ingredients)
            grams = round(sum(i.grams for i in ingredients), 1)
            icon_key = infer_composite_icon_key(
                name,
                explicit_icon_key=icon_key if icon_key != "ic_food_default" else None,
                ingredient_icons=[i.icon_key for i in ingredients],
            )
            food_item_id = None
        else:
            is_composite = False
            nutrition = _clamp_nutrition(item.get("nutrition"))
            food_item_id = None
            if catalog_matcher is not None:
                matched_food, conf = catalog_matcher.match(name)
                if matched_food is not None and conf >= 0.88:
                    food_item_id = matched_food.id

        result.append(
            ParsedMealPreview(
                name=name,
                is_composite=is_composite,
                icon_key=icon_key,
                food_item_id=food_item_id,
                quantity=qty,
                unit=unit,
                grams=grams,
                confidence=0.85,
                nutrition=nutrition,
                ingredients=ingredients,
            )
        )
    return result


def lookup_ai_cache(
    db: Session,
    text: str,
    catalog_matcher: Any = None,
) -> Optional[GeminiParseResult]:
    """Check if this exact normalized meal description was previously estimated by Gemini."""
    key = _normalize_cache_key(text)
    if not key:
        return None
    cached = db.scalar(select(AiRecipeCache).where(AiRecipeCache.normalized_query == key))
    if cached is None:
        return None
    payload = cached.payload_json or {}
    meals = _convert_ai_meals(payload.get("meals") or [], catalog_matcher=catalog_matcher)
    if not meals:
        return None
    note = payload.get("ai_note_tr") or "Daha önce Gemini AI ile hesaplanan tariftir; malzemeleri düzenleyebilirsin."
    return GeminiParseResult(meals=meals, source="ai_cache", ai_note_tr=note)


def _save_to_ai_cache(
    db: Session,
    text: str,
    meals: list[ParsedMealPreview],
    ai_note_tr: str,
) -> None:
    """Persist AI-estimated dish breakdown into AiRecipeCache for fast future reuse."""
    key = _normalize_cache_key(text)
    if not key or not meals:
        return
    primary = meals[0]
    payload = {
        "ai_note_tr": ai_note_tr,
        "meals": [m.model_dump() for m in meals],
    }
    existing = db.scalar(select(AiRecipeCache).where(AiRecipeCache.normalized_query == key))
    if existing is None:
        db.add(
            AiRecipeCache(
                normalized_query=key,
                dish_name=primary.name,
                icon_key=primary.icon_key,
                base_unit=primary.unit,
                base_grams=primary.grams,
                payload_json=payload,
                source="gemini",
            )
        )
    else:
        existing.dish_name = primary.name
        existing.icon_key = primary.icon_key
        existing.base_unit = primary.unit
        existing.base_grams = primary.grams
        existing.payload_json = payload
    db.commit()


def _call_gemini_generate(
    *,
    api_key: str,
    model: str,
    user_text: str,
    use_search: bool,
) -> dict[str, Any]:
    """Execute a synchronous Gemini generateContent REST call via httpx."""
    url = (
        f"https://generativelanguage.googleapis.com/v1beta/models/"
        f"{model}:generateContent?key={api_key}"
    )
    body: dict[str, Any] = {
        "systemInstruction": {"parts": [{"text": _SYSTEM_PROMPT}]},
        "contents": [
            {
                "role": "user",
                "parts": [
                    {
                        "text": (
                            f"Kullanıcı öğün girişi: \"{user_text}\"\n"
                            "Bu girişi analiz et ve sadece geçerli JSON formatında kalori, "
                            "makro ve 8 mikro besin dökümü döndür."
                        )
                    }
                ],
            }
        ],
        "generationConfig": {
            "temperature": 0.2,
            "maxOutputTokens": 4096,
        },
    }
    if use_search:
        body["tools"] = [{"google_search": {}}]
    else:
        body["generationConfig"]["responseMimeType"] = "application/json"

    with httpx.Client(timeout=settings.GEMINI_TIMEOUT_SECONDS) as client:
        resp = client.post(url, json=body)
        resp.raise_for_status()
        return resp.json()


def _extract_gemini_text(data: dict[str, Any]) -> str:
    candidates = data.get("candidates") or []
    if not candidates:
        return ""
    parts = (candidates[0].get("content") or {}).get("parts") or []
    return "\n".join(str(p.get("text") or "") for p in parts if p.get("text")).strip()


def parse_with_gemini(
    db: Session,
    text: str,
    catalog_matcher: Any = None,
    *,
    bypass_cache: bool = False,
) -> Optional[GeminiParseResult]:
    """Estimate calories, ingredients, macros, and 8 micros using Gemini AI + SQLite cache."""
    if not bypass_cache:
        cached = lookup_ai_cache(db, text, catalog_matcher=catalog_matcher)
        if cached is not None:
            return cached

    cfg = load_gemini_config(db)
    if not cfg.is_configured or not cfg.api_key:
        return None

    # Build ordered unique model chain: configured model first, then reliable fallbacks
    candidate_models = list(dict.fromkeys([cfg.model, *FALLBACK_GEMINI_MODELS]))
    data: Optional[dict[str, Any]] = None
    used_model = cfg.model

    for model_name in candidate_models:
        used_model = model_name
        try:
            data = _call_gemini_generate(
                api_key=cfg.api_key,
                model=model_name,
                user_text=text,
                use_search=cfg.enable_search_grounding,
            )
            break
        except httpx.HTTPStatusError as exc:
            code = exc.response.status_code
            # Search grounding unsupported or rate-limited on free tier -> retry pure JSON mode
            if cfg.enable_search_grounding and code in (400, 403, 429):
                try:
                    data = _call_gemini_generate(
                        api_key=cfg.api_key,
                        model=model_name,
                        user_text=text,
                        use_search=False,
                    )
                    break
                except Exception:
                    continue
            # Auth error without grounding -> stop immediately
            if code in (401, 403):
                return None
            # 404 (deprecated) or 503/429 (busy) -> try next fallback model
            continue
        except Exception:
            continue

    if not data:
        return None

    raw_text = _extract_gemini_text(data)
    parsed_json = _extract_json_object(raw_text)
    if not parsed_json:
        return None

    meals = _convert_ai_meals(
        parsed_json.get("meals") or [],
        catalog_matcher=catalog_matcher,
    )
    if not meals:
        return None

    ai_note = str(
        parsed_json.get("ai_note_tr")
        or f"Gemini AI ({used_model}) tarafından ortalama porsiyon ve malzemelere göre tahmin edildi. Onaylamadan önce düzenleyebilirsin."
    ).strip()

    try:
        _save_to_ai_cache(db, text, meals, ai_note)
    except Exception:
        db.rollback()

    return GeminiParseResult(meals=meals, source="gemini", ai_note_tr=ai_note)


def test_gemini_connection(db: Session) -> AiTestResponse:
    """Verify the saved Gemini API key with a minimal live ping."""
    cfg = load_gemini_config(db)
    if not cfg.is_configured or not cfg.api_key:
        return AiTestResponse(
            ok=False,
            model=cfg.model,
            message_tr="Gemini API anahtarı henüz girilmedi. aistudio.google.com/apikey adresinden ücretsiz anahtar alıp kaydedebilirsin.",
        )

    payload = {
        "contents": [{"role": "user", "parts": [{"text": "Sadece OK yaz."}]}],
        "generationConfig": {"maxOutputTokens": 32, "temperature": 0.0},
    }
    candidate_models = list(dict.fromkeys([cfg.model, *FALLBACK_GEMINI_MODELS]))
    last_status: Optional[int] = None
    last_error: Optional[str] = None
    try:
        with httpx.Client(timeout=20.0) as client:
            for model_name in candidate_models:
                url = (
                    f"https://generativelanguage.googleapis.com/v1beta/models/"
                    f"{model_name}:generateContent?key={cfg.api_key}"
                )
                try:
                    resp = client.post(url, json=payload)
                except Exception as exc:
                    last_error = str(exc)
                    continue
                last_status = resp.status_code
                if resp.status_code == 200:
                    if model_name != cfg.model:
                        _upsert_setting(db, SETTING_MODEL, model_name)
                        db.commit()
                    return AiTestResponse(
                        ok=True,
                        model=model_name,
                        message_tr=f"Gemini bağlantısı başarılı! ({model_name})",
                    )
                if resp.status_code in (401, 403):
                    return AiTestResponse(
                        ok=False,
                        model=model_name,
                        message_tr="API anahtarı geçersiz veya yetkisiz. Lütfen anahtarı kontrol et.",
                    )
                # 404/503/429 -> try next fallback model
                continue
    except Exception as exc:
        last_error = str(exc)

    if last_status == 429:
        return AiTestResponse(
            ok=False,
            model=cfg.model,
            message_tr="Gemini kullanım limitine ulaşıldı (429). Bir süre sonra tekrar dene.",
        )
    if last_status is not None:
        return AiTestResponse(
            ok=False,
            model=cfg.model,
            message_tr=f"Gemini API geçici olarak yanıt vermedi (HTTP {last_status}).",
        )
    return AiTestResponse(
        ok=False,
        model=cfg.model,
        message_tr=f"Gemini sunucusuna bağlanılamadı: {last_error}",
    )


def scale_cached_preview(meal: ParsedMealPreview, factor: float) -> ParsedMealPreview:
    """Scale a ParsedMealPreview and its ingredients by a factor."""
    if factor == 1.0:
        return meal
    scaled_ings = [
        ParsedIngredientPreview(
            food_item_id=ing.food_item_id,
            name=ing.name,
            icon_key=ing.icon_key,
            quantity=round(ing.quantity * factor, 2),
            unit=ing.unit,
            grams=round(ing.grams * factor, 1),
            confidence=ing.confidence,
            nutrition=scale_nutrition_by_factor(ing.nutrition, factor),
        )
        for ing in meal.ingredients
    ]
    nutrition = (
        sum_nutrition(i.nutrition for i in scaled_ings)
        if scaled_ings
        else scale_nutrition_by_factor(meal.nutrition, factor)
    )
    grams = (
        round(sum(i.grams for i in scaled_ings), 1)
        if scaled_ings
        else round(meal.grams * factor, 1)
    )
    return ParsedMealPreview(
        name=meal.name,
        is_composite=meal.is_composite,
        icon_key=meal.icon_key,
        food_item_id=meal.food_item_id,
        quantity=round(meal.quantity * factor, 2),
        unit=meal.unit,
        grams=grams,
        confidence=meal.confidence,
        nutrition=nutrition,
        ingredients=scaled_ings,
    )

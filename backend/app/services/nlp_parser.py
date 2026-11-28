"""Hybrid Turkish natural language meal parser: Deterministic + Recipe DB + Gemini AI."""

from __future__ import annotations

import re
from abc import ABC, abstractmethod
from dataclasses import dataclass
from difflib import SequenceMatcher
from typing import Optional

from sqlalchemy.orm import Session

from app.config import settings
from app.data.turkish_recipes import TURKISH_RECIPES, TurkishRecipeSpec
from app.models import FoodItem
from app.schemas import (
    ParsedIngredientPreview,
    ParsedMealPreview,
)
from app.services.gemini_parser import (
    load_gemini_config,
    lookup_ai_cache,
    parse_with_gemini,
)
from app.services.nutrition import (
    infer_composite_icon_key,
    normalize_stored_quantity,
    normalize_unit,
    nutrition_from_orm,
    resolve_grams,
    scale_nutrition_from_per_100g,
    sum_nutrition,
)

# ---------------------------------------------------------------------------
# Turkish Text Normalization Utilities
# ---------------------------------------------------------------------------

_TR_ASCII_MAP = str.maketrans(
    {
        "ç": "c",
        "ğ": "g",
        "ı": "i",
        "ö": "o",
        "ş": "s",
        "ü": "u",
        "â": "a",
        "î": "i",
        "û": "u",
    }
)

_TR_UPPER_MAP = {
    "i": "İ",
    "ı": "I",
    "ç": "Ç",
    "ğ": "Ğ",
    "ö": "Ö",
    "ş": "Ş",
    "ü": "Ü",
}

TURKISH_NUMBER_WORDS: dict[str, float] = {
    "yarım": 0.5,
    "yarim": 0.5,
    "çeyrek": 0.25,
    "ceyrek": 0.25,
    "bir": 1.0,
    "iki": 2.0,
    "üç": 3.0,
    "uc": 3.0,
    "dört": 4.0,
    "dort": 4.0,
    "beş": 5.0,
    "bes": 5.0,
    "altı": 6.0,
    "alti": 6.0,
    "yedi": 7.0,
    "sekiz": 8.0,
    "dokuz": 9.0,
    "on": 10.0,
}

# Multi-word units MUST appear before single-word units so longest matches first
UNIT_PATTERNS: tuple[str, ...] = (
    "yemek kaşığı",
    "yemek kasigi",
    "çorba kaşığı",
    "corba kasigi",
    "tatlı kaşığı",
    "tatli kasigi",
    "çay kaşığı",
    "cay kasigi",
    "su bardağı",
    "su bardagi",
    "çay bardağı",
    "cay bardagi",
    "kahve fincanı",
    "kahve fincani",
    "kibrit kutusu",
    "küçük tabak",
    "kucuk tabak",
    "büyük tabak",
    "buyuk tabak",
    "çukur tabak",
    "cukur tabak",
    "orta tabak",
    "y.k.",
    "t.k.",
    "ç.k.",
    "kilogram",
    "mililitre",
    "porsiyon",
    "bardak",
    "fincan",
    "dilim",
    "demet",
    "tutam",
    "tabak",
    "kepçe",
    "kepce",
    "gram",
    "litre",
    "adet",
    "tane",
    "kase",
    "kâse",
    "kupa",
    "avuç",
    "avuc",
    "dal",
    "dlm",
    "prs",
    "kg",
    "gr",
    "ml",
    "lt",
    "yk",
    "tk",
    "çk",
    "ck",
    "sb",
    "cb",
    "ad",
    "g",
    "l",
)

# Trailing conversational filler words stripped from composite meal titles or food chunks
FILLER_TRAILING_WORDS: tuple[str, ...] = (
    "yaptım",
    "yaptim",
    "yedim",
    "içtim",
    "ictim",
    "hazırladım",
    "hazirladim",
    "pişirdim",
    "pisirdim",
    "aldım",
    "aldim",
    "tükettim",
    "tukettim",
    "koydum",
    "ekledim",
    "kullandım",
    "kullandim",
    "var",
    "vardı",
    "vardi",
    "oldu",
)

NOISE_TOKENS: set[str] = {
    "var",
    "koydum",
    "ekledim",
    "kullandim",
    "yedim",
    "ictim",
    "aldim",
    "yaptim",
    "tukettim",
    "taze",
    "orta",
    "boy",
    "buyuk",
    "kucuk",
    "kadar",
    "yaklasik",
    "civarı",
    "civari",
    "ben",
    "bugun",
    "sabah",
    "ogle",
    "aksam",
}

RECIPE_NOISE_TOKENS: set[str] = NOISE_TOKENS | {
    "yemek",
    "yemekten",
    "yemeginden",
    "yemegi",
    "yemegimden",
    "tarif",
    "tarifinden",
    "ev",
    "yapimi",
    "evyapimi",
    "tencere",
}

# Regex for splitting a text into quantity-prefixed segments when commas are omitted
_NUM_WORD_ALT = "|".join(sorted(TURKISH_NUMBER_WORDS.keys(), key=len, reverse=True))
_QTY_BOUNDARY_RE = re.compile(
    rf"(?<=[^\s\d,\.\+])\s+(?=(?:\d+(?:[.,]\d+)?(?:\s*(?:gr|gram|g|ml|kg|lt|yk|tk|çk|ck)\b|\s|$))|(?:(?:{_NUM_WORD_ALT})\b))",
    re.IGNORECASE,
)

# Regex for matching leading quantity + optional "buçuk" + optional unit
_UNIT_ALT = "|".join(re.escape(u) for u in UNIT_PATTERNS)
_LEADING_QTY_RE = re.compile(
    rf"^\s*(?P<num>\d+(?:[.,]\d+)?|(?:{_NUM_WORD_ALT})\b)"
    rf"(?:\s+(?P<half>buçuk|bucuk))?"
    rf"(?:\s*(?P<unit>{_UNIT_ALT})(?=\s|$))?"
    rf"\s*(?P<rest>.*)$",
    re.IGNORECASE,
)

# Regex for matching trailing quantity + explicit unit (e.g., "etli kuru fasulyeli yemekten bir tabak")
_TRAILING_QTY_UNIT_RE = re.compile(
    rf"^(?P<dish>.+?)\s+"
    rf"(?P<num>\d+(?:[.,]\d+)?|(?:{_NUM_WORD_ALT})\b)"
    rf"(?:\s+(?P<half>buçuk|bucuk))?"
    rf"\s*(?P<unit>{_UNIT_ALT})\s*$",
    re.IGNORECASE,
)

# Composite patterns:
# 1) "Sucuklu yumurta: 2 yumurta, 50g sucuk..."
_COLON_COMPOSITE_RE = re.compile(r"^\s*([^:]{2,120}?)\s*:\s*(.+?)\s*$")
# 2) "Yulaf lapası (50g yulaf, 200ml süt, 1 muz)"
_PAREN_COMPOSITE_RE = re.compile(r"^\s*([^\(\)]{2,120}?)\s*\(([^\(\)]{3,})\)\s*$")
# 3) "Sucuklu yumurta yaptım içinde 2 adet yumurta 50 gr sucuk var"
_ICINDE_COMPOSITE_RE = re.compile(
    r"^\s*(?P<title>.+?)\s+(?:[iİ]çinde|icinde|[iİ]çerisinde|icerisinde|malzemeleri?|[iİ]le\s+yapt[ıi]m)\s*:?\s*(?P<body>.+?)\s*$",
    re.IGNORECASE,
)


def turkish_lower(text: str) -> str:
    """Lowercase text using Turkish dotted/dotless I rules."""
    return text.replace("İ", "i").replace("I", "ı").lower()


def ascii_fold_tr(text: str) -> str:
    """Convert Turkish text to lowercase ASCII-folded form for resilient matching."""
    lowered = turkish_lower(text)
    folded = lowered.translate(_TR_ASCII_MAP)
    folded = re.sub(r"[^a-z0-9\s]+", " ", folded)
    return " ".join(folded.split())


def turkish_title(text: str) -> str:
    """Title-case Turkish phrases accurately (e.g., 'ıspanak' -> 'Ispanak', 'izgara' -> 'Izgara')."""
    words = text.strip().split()
    titled: list[str] = []
    for word in words:
        low = turkish_lower(word)
        if not low:
            continue
        first = _TR_UPPER_MAP.get(low[0], low[0].upper())
        titled.append(first + low[1:])
    return " ".join(titled)


def _strip_trailing_fillers(text: str) -> str:
    """Remove trailing Turkish filler verbs like 'yaptım', 'var', 'yedim'."""
    tokens = text.strip().rstrip(".,;!?").split()
    while tokens and turkish_lower(tokens[-1]) in FILLER_TRAILING_WORDS:
        tokens.pop()
    return " ".join(tokens).strip()


def _stem_turkish_food_word(word: str) -> str:
    """Lightly normalize common Turkish possessive & ablative suffixes on food nouns (ASCII-folded)."""
    replacements = (
        ("peyniri", "peynir"),
        ("peynirden", "peynir"),
        ("ekmegi", "ekmek"),
        ("ekmekten", "ekmek"),
        ("yumurtasi", "yumurta"),
        ("yumurtadan", "yumurta"),
        ("zeytinyagi", "zeytinyagi"),
        ("tereyagi", "tereyagi"),
        ("zeytini", "zeytin"),
        ("zeytinden", "zeytin"),
        ("yogurdu", "yogurt"),
        ("yogurttan", "yogurt"),
        ("sutu", "sut"),
        ("sutten", "sut"),
        ("pilavi", "pilav"),
        ("pilavdan", "pilav"),
        ("pilavindan", "pilav"),
        ("corbasi", "corba"),
        ("corbadan", "corba"),
        ("corbasindan", "corba"),
        ("yemegi", "yemek"),
        ("domatesi", "domates"),
        ("biberi", "biber"),
        ("suyu", "su"),
        ("cayi", "cay"),
        ("bali", "bal"),
        ("fasulyeli", "fasulye"),
        ("fasulyeden", "fasulye"),
        ("fasulyesi", "fasulye"),
        ("nohutlu", "nohut"),
        ("nohuttan", "nohut"),
        ("mantisi", "manti"),
        ("mantidan", "manti"),
        ("mantisindan", "manti"),
        ("karniyariktan", "karniyarik"),
        ("musakkadan", "musakka"),
        ("sarmadan", "sarma"),
        ("dolmadan", "dolma"),
        ("dolmasindan", "dolma"),
        ("borekten", "borek"),
        ("boregi", "borek"),
        ("makarnadan", "makarna"),
        ("kebabi", "kebap"),
        ("kebaptan", "kebap"),
        ("salatadan", "salata"),
        ("salatasi", "salata"),
        ("caciktan", "cacik"),
        ("kisirdan", "kisir"),
        ("sutlactan", "sutlac"),
        ("baklavadan", "baklava"),
        ("iskenderden", "iskender"),
        ("lahmacundan", "lahmacun"),
        ("pideden", "pide"),
        ("ispanaktan", "ispanak"),
        ("bezelyeden", "bezelye"),
        ("turluden", "turlu"),
        ("barbunyadan", "barbunya"),
    )
    for src, dst in replacements:
        if word == src:
            return dst
    # Generic safe Turkish ablative stripping for longer food nouns (e.g., "soteden" -> "sote")
    for suffix in ("ndan", "nden", "dan", "den", "tan", "ten"):
        if len(word) >= 7 and word.endswith(suffix):
            return word[: -len(suffix)]
    return word


def _normalize_for_match(text: str) -> str:
    folded = ascii_fold_tr(text)
    tokens = [_stem_turkish_food_word(t) for t in folded.split() if t not in NOISE_TOKENS]
    return " ".join(tokens)


def _normalize_for_recipe(text: str) -> str:
    folded = ascii_fold_tr(text)
    tokens = [
        _stem_turkish_food_word(t)
        for t in folded.split()
        if t not in RECIPE_NOISE_TOKENS
    ]
    return " ".join(tokens)


def _rewrite_trailing_qty_unit(part: str) -> str:
    """Convert 'etli kuru fasulyeli yemekten bir tabak' -> 'bir tabak etli kuru fasulyeli yemekten'."""
    cleaned = _strip_trailing_fillers(part)
    if not cleaned:
        return cleaned
    # Only rewrite if it does NOT already start with a leading quantity
    lead = _LEADING_QTY_RE.match(turkish_lower(cleaned))
    if lead and lead.group("rest").strip():
        return cleaned
    trail = _TRAILING_QTY_UNIT_RE.match(cleaned)
    if trail:
        dish = trail.group("dish").strip()
        num = trail.group("num").strip()
        half = f" {trail.group('half').strip()}" if trail.group("half") else ""
        unit = trail.group("unit").strip()
        if dish:
            return f"{num}{half} {unit} {dish}"
    return cleaned


# ---------------------------------------------------------------------------
# Pluggable Optional LLM Hook Interface
# ---------------------------------------------------------------------------

@dataclass
class ParseOutcome:
    """Internal result returned by deterministic, recipe DB, or Gemini AI parser."""

    parser_source: str  # "deterministic" | "recipe_db" | "gemini" | "ai_cache" | "hybrid" | "llm"
    parsed_meals: list[ParsedMealPreview]
    unrecognized_items: list[str]
    ai_note_tr: Optional[str] = None


class LLMParserHook(ABC):
    """Optional extension point for external LLM-assisted meal parsing."""

    @abstractmethod
    def is_configured(self) -> bool:
        """Return True when an API key / provider is configured and ready."""

    @abstractmethod
    def parse(self, text: str, catalog: list[FoodItem]) -> Optional[ParseOutcome]:
        """Attempt to parse natural language text; return None to fall back cleanly."""


class OpenAICompatibleLLMHook(LLMParserHook):
    """Default no-op unless MIZAN_LLM_API_KEY is explicitly set in environment."""

    def is_configured(self) -> bool:
        return bool(settings.LLM_API_KEY and settings.LLM_API_KEY.strip())

    def parse(self, text: str, catalog: list[FoodItem]) -> Optional[ParseOutcome]:
        if not self.is_configured():
            return None
        return None


# ---------------------------------------------------------------------------
# Food Catalog Matcher & Turkish Recipe Matcher
# ---------------------------------------------------------------------------

class FoodCatalogMatcher:
    """Fast, deterministic Turkish & ASCII-folded fuzzy matcher over FoodItem rows."""

    def __init__(self, catalog: list[FoodItem]) -> None:
        self._entries: list[tuple[FoodItem, list[str]]] = []
        self._by_name_tr: dict[str, FoodItem] = {}
        for food in catalog:
            self._by_name_tr[food.name_tr] = food
            candidates = [food.name_tr, *(food.aliases or [])]
            norm_candidates = list(
                dict.fromkeys(
                    c for c in (_normalize_for_match(cand) for cand in candidates) if c
                )
            )
            self._entries.append((food, norm_candidates))

    def get_by_name_tr(self, name_tr: str) -> Optional[FoodItem]:
        return self._by_name_tr.get(name_tr)

    def match(self, query: str) -> tuple[Optional[FoodItem], float]:
        """Find best matching FoodItem and confidence score in [0.0, 1.0]."""
        norm_q = _normalize_for_match(query)
        if not norm_q:
            return None, 0.0

        q_tokens = set(norm_q.split())
        best_food: Optional[FoodItem] = None
        best_score = 0.0

        for food, candidates in self._entries:
            food_best = 0.0
            for idx, cand in enumerate(candidates):
                if norm_q == cand:
                    score = 1.0 if idx == 0 else 0.99
                else:
                    cand_tokens = set(cand.split())
                    if q_tokens == cand_tokens:
                        score = 0.96
                    elif q_tokens and q_tokens.issubset(cand_tokens):
                        coverage = len(q_tokens) / len(cand_tokens)
                        score = 0.84 + 0.10 * coverage
                    elif len(cand_tokens) >= 2 and cand_tokens.issubset(q_tokens):
                        coverage = len(cand_tokens) / len(q_tokens)
                        score = 0.82 + 0.10 * coverage
                    else:
                        seq_ratio = SequenceMatcher(None, norm_q, cand).ratio()
                        overlap = (
                            len(q_tokens & cand_tokens) / max(len(q_tokens | cand_tokens), 1)
                        )
                        score = max(seq_ratio, 0.55 * overlap + 0.45 * seq_ratio)

                if score > food_best:
                    food_best = score

            if food_best > best_score:
                best_score = food_best
                best_food = food

        if best_food is None or best_score < 0.72:
            return None, round(best_score, 2)

        return best_food, round(min(best_score, 1.0), 2)


class TurkishRecipeMatcher:
    """Matches cooked/mixed Turkish dish descriptions against built-in TURKISH_RECIPES."""

    def __init__(self, catalog_matcher: FoodCatalogMatcher) -> None:
        self._catalog_matcher = catalog_matcher
        self._entries: list[tuple[TurkishRecipeSpec, list[str]]] = []
        for recipe in TURKISH_RECIPES:
            raw_cands = [recipe.name_tr, *recipe.aliases]
            norm_cands = list(
                dict.fromkeys(
                    c for c in (_normalize_for_recipe(cand) for cand in raw_cands) if c
                )
            )
            self._entries.append((recipe, norm_cands))

    def match(self, query: str) -> tuple[Optional[TurkishRecipeSpec], float]:
        norm_q = _normalize_for_recipe(query)
        if not norm_q:
            return None, 0.0

        q_tokens = set(norm_q.split())
        best_recipe: Optional[TurkishRecipeSpec] = None
        best_score = 0.0

        for recipe, candidates in self._entries:
            rec_best = 0.0
            for idx, cand in enumerate(candidates):
                if norm_q == cand:
                    score = 1.0 if idx == 0 else 0.99
                else:
                    cand_tokens = set(cand.split())
                    if q_tokens == cand_tokens:
                        score = 0.97
                    elif cand_tokens and cand_tokens.issubset(q_tokens) and len(cand_tokens) >= 2:
                        coverage = len(cand_tokens) / len(q_tokens)
                        score = 0.88 + 0.08 * coverage
                    elif q_tokens and q_tokens.issubset(cand_tokens) and len(q_tokens) >= 2:
                        coverage = len(q_tokens) / len(cand_tokens)
                        score = 0.85 + 0.08 * coverage
                    else:
                        seq_ratio = SequenceMatcher(None, norm_q, cand).ratio()
                        overlap = (
                            len(q_tokens & cand_tokens) / max(len(q_tokens | cand_tokens), 1)
                        )
                        score = max(seq_ratio, 0.60 * overlap + 0.40 * seq_ratio)
                if score > rec_best:
                    rec_best = score

            if rec_best > best_score:
                best_score = rec_best
                best_recipe = recipe

        if best_recipe is None or best_score < 0.80:
            return None, round(best_score, 2)
        return best_recipe, round(min(best_score, 1.0), 2)

    def build_preview(
        self,
        recipe: TurkishRecipeSpec,
        *,
        quantity: float,
        unit_token: Optional[str],
        confidence: float,
    ) -> ParsedMealPreview:
        """Build an expandable composite ParsedMealPreview scaled by requested plate/portion/grams."""
        canonical_unit = normalize_unit(unit_token) if unit_token else recipe.default_unit
        base_total_grams = sum(ing.grams for ing in recipe.ingredients)

        if canonical_unit in ("g", "ml"):
            scale_factor = max(0.1, float(quantity) / max(base_total_grams, 1.0))
            display_qty = round(float(quantity), 1)
            display_unit = canonical_unit
        elif canonical_unit in ("kg", "lt"):
            grams_req = float(quantity) * 1000.0
            scale_factor = max(0.1, grams_req / max(base_total_grams, 1.0))
            display_qty = round(grams_req, 1)
            display_unit = "g" if canonical_unit == "kg" else "ml"
        else:
            unit_mult = recipe.unit_multipliers.get(canonical_unit, 1.0)
            scale_factor = max(0.1, float(quantity) * unit_mult)
            display_qty = round(float(quantity), 2)
            display_unit = canonical_unit

        ingredients: list[ParsedIngredientPreview] = []
        for spec in recipe.ingredients:
            scaled_qty = round(spec.quantity * scale_factor, 2)
            scaled_grams = round(spec.grams * scale_factor, 1)

            food: Optional[FoodItem] = None
            if spec.catalog_name_tr:
                food = self._catalog_matcher.get_by_name_tr(spec.catalog_name_tr)

            if food is not None:
                per_100g = nutrition_from_orm(food)
                food_item_id: Optional[int] = food.id
                ing_icon = food.icon_key
            elif spec.per_100g is not None:
                per_100g = spec.per_100g
                food_item_id = None
                ing_icon = spec.icon_key
            else:
                continue

            ing_nutrition = scale_nutrition_from_per_100g(per_100g, scaled_grams)
            ingredients.append(
                ParsedIngredientPreview(
                    food_item_id=food_item_id,
                    name=spec.name,
                    icon_key=ing_icon,
                    quantity=scaled_qty,
                    unit=spec.unit,
                    grams=scaled_grams,
                    confidence=confidence,
                    nutrition=ing_nutrition,
                )
            )

        total_nutrition = sum_nutrition(i.nutrition for i in ingredients)
        total_grams = round(sum(i.grams for i in ingredients), 1)

        return ParsedMealPreview(
            name=recipe.name_tr,
            is_composite=True,
            icon_key=recipe.icon_key,
            food_item_id=None,
            quantity=display_qty,
            unit=display_unit,
            grams=total_grams,
            confidence=confidence,
            nutrition=total_nutrition,
            ingredients=ingredients,
        )


# ---------------------------------------------------------------------------
# Deterministic + Recipe DB Turkish NLP Parser
# ---------------------------------------------------------------------------

class TurkishMealParser:
    """Parses Turkish natural language meal logs into structured composite/simple entries."""

    def __init__(
        self,
        catalog: list[FoodItem],
        llm_hook: Optional[LLMParserHook] = None,
    ) -> None:
        self.catalog = catalog
        self.matcher = FoodCatalogMatcher(catalog)
        self.recipe_matcher = TurkishRecipeMatcher(self.matcher)
        self.llm_hook = llm_hook or OpenAICompatibleLLMHook()

    def parse(self, text: str) -> ParseOutcome:
        """Parse input text using optional LLM hook if configured, else deterministic + recipe DB."""
        cleaned = " ".join(text.strip().split())
        if not cleaned:
            return ParseOutcome(
                parser_source="deterministic",
                parsed_meals=[],
                unrecognized_items=[],
            )

        if self.llm_hook.is_configured():
            llm_result = self.llm_hook.parse(cleaned, self.catalog)
            if llm_result is not None:
                return llm_result

        return self._parse_deterministic(cleaned)

    def _parse_deterministic(self, text: str) -> ParseOutcome:
        composite = self._detect_composite(text)
        if composite is not None:
            title, body = composite
            return self._build_composite_outcome(title, body)

        segments = self._split_item_segments(text)
        parsed_meals: list[ParsedMealPreview] = []
        unrecognized: list[str] = []
        used_recipe_db = False
        used_catalog = False

        for seg in segments:
            meal, from_recipe = self._parse_segment_to_meal(seg)
            if meal is None:
                if seg.strip():
                    unrecognized.append(seg.strip())
                continue
            if from_recipe:
                used_recipe_db = True
            else:
                used_catalog = True
            parsed_meals.append(meal)

        if used_recipe_db and used_catalog:
            source = "hybrid"
            note = "Yerleşik Türk yemek tarifleri ve besin kataloğu ile hesaplandı. Malzemeleri aşağıdan düzenleyebilirsin."
        elif used_recipe_db:
            source = "recipe_db"
            note = "Standart ev yapımı Türk mutfağı tarifine göre porsiyon ve malzemeler hesaplandı. Onaylamadan önce düzenleyebilirsin."
        else:
            source = "deterministic"
            note = None

        return ParseOutcome(
            parser_source=source,
            parsed_meals=parsed_meals,
            unrecognized_items=unrecognized,
            ai_note_tr=note,
        )

    def _detect_composite(self, text: str) -> Optional[tuple[str, str]]:
        """Detect explicit composite meal syntax and return (dish_title, ingredients_text)."""
        for pattern in (_COLON_COMPOSITE_RE, _PAREN_COMPOSITE_RE):
            match = pattern.match(text)
            if match:
                raw_title = _strip_trailing_fillers(match.group(1))
                body = _strip_trailing_fillers(match.group(2))
                if raw_title and body:
                    return turkish_title(raw_title), body

        icinde_match = _ICINDE_COMPOSITE_RE.match(text)
        if icinde_match:
            raw_title = _strip_trailing_fillers(icinde_match.group("title"))
            body = _strip_trailing_fillers(icinde_match.group("body"))
            if raw_title and body:
                return turkish_title(raw_title), body

        return None

    def _build_composite_outcome(self, title: str, body: str) -> ParseOutcome:
        segments = self._split_item_segments(body)
        ingredients: list[ParsedIngredientPreview] = []
        unrecognized: list[str] = []

        for seg in segments:
            parsed_ing = self._parse_single_segment(seg)
            if parsed_ing is None:
                if seg.strip():
                    unrecognized.append(seg.strip())
                continue
            ingredients.append(parsed_ing)

        if not ingredients:
            return ParseOutcome(
                parser_source="deterministic",
                parsed_meals=[],
                unrecognized_items=unrecognized or [body],
            )

        total_nutrition = sum_nutrition(ing.nutrition for ing in ingredients)
        total_grams = round(sum(ing.grams for ing in ingredients), 1)
        avg_confidence = round(
            sum(ing.confidence for ing in ingredients) / len(ingredients), 2
        )
        icon_key = infer_composite_icon_key(
            title,
            ingredient_icons=[ing.icon_key for ing in ingredients],
        )

        meal = ParsedMealPreview(
            name=title,
            is_composite=True,
            icon_key=icon_key,
            food_item_id=None,
            quantity=1.0,
            unit="porsiyon",
            grams=total_grams,
            confidence=avg_confidence,
            nutrition=total_nutrition,
            ingredients=ingredients,
        )
        return ParseOutcome(
            parser_source="deterministic",
            parsed_meals=[meal],
            unrecognized_items=unrecognized,
        )

    def _split_item_segments(self, text: str) -> list[str]:
        """Split a Turkish list of foods on punctuation, conjunctions, and quantity boundaries."""
        raw_parts = re.split(
            r"(?<!\d),|,(?!\d)|;|\+|\n|\s+\b(?:ve|ile|yanında|yaninda|artı|arti)\b\s+",
            text,
            flags=re.IGNORECASE,
        )

        segments: list[str] = []
        for part in raw_parts:
            cleaned = _rewrite_trailing_qty_unit(part)
            if not cleaned:
                continue
            sub_parts = _QTY_BOUNDARY_RE.split(cleaned)
            for sub in sub_parts:
                s = _strip_trailing_fillers(sub)
                if s:
                    segments.append(s)

        return segments

    def _extract_qty_unit_phrase(
        self, segment: str
    ) -> tuple[float, Optional[str], str]:
        """Extract (quantity, unit_token, food_phrase) handling leading or trailing qty+unit."""
        text = _rewrite_trailing_qty_unit(segment)
        lowered_text = turkish_lower(text)
        quantity = 1.0
        unit_token: Optional[str] = None
        food_phrase = lowered_text

        match = _LEADING_QTY_RE.match(lowered_text)
        if match and match.group("rest").strip():
            raw_num = match.group("num")
            if raw_num in TURKISH_NUMBER_WORDS:
                quantity = TURKISH_NUMBER_WORDS[raw_num]
            else:
                quantity = float(raw_num.replace(",", "."))

            if match.group("half"):
                quantity += 0.5

            if match.group("unit"):
                unit_token = " ".join(match.group("unit").strip().split())

            food_phrase = match.group("rest").strip()

        return quantity, unit_token, food_phrase

    def _parse_segment_to_meal(
        self, segment: str
    ) -> tuple[Optional[ParsedMealPreview], bool]:
        """Match a segment against both Built-in Turkish Recipes (composite) and Food Catalog."""
        text = _strip_trailing_fillers(segment)
        if not text:
            return None, False

        quantity, unit_token, food_phrase = self._extract_qty_unit_phrase(text)
        canonical_unit = normalize_unit(unit_token) if unit_token else None

        recipe, recipe_conf = self.recipe_matcher.match(food_phrase)
        food, food_conf = self.matcher.match(food_phrase)

        # Prefer composite recipe when:
        # 1) Recipe matched strongly (>= 0.80) AND catalog didn't match, OR
        # 2) Recipe matched >= catalog (or user used a dish unit like tabak/kepçe/porsiyon/kase
        #    and did NOT give an exact plain catalog food match like 'Kırmızı Mercimek Çorbası' or 'Cacık')
        use_recipe = False
        if recipe is not None:
            if food is None:
                use_recipe = True
            elif recipe_conf > food_conf:
                use_recipe = True
            elif (
                canonical_unit in ("tabak", "küçük tabak", "büyük tabak", "kepçe", "porsiyon")
                and recipe_conf >= 0.88
                and food_conf < 0.99
            ):
                use_recipe = True

        if use_recipe and recipe is not None:
            return (
                self.recipe_matcher.build_preview(
                    recipe,
                    quantity=quantity,
                    unit_token=unit_token,
                    confidence=recipe_conf,
                ),
                True,
            )

        if food is None:
            return None, False

        resolved_unit = unit_token or food.default_unit or "g"
        grams, out_unit = resolve_grams(
            quantity=quantity,
            unit=resolved_unit,
            unit_grams_map=food.unit_grams_map,
        )
        display_qty = normalize_stored_quantity(quantity, resolved_unit, out_unit)
        nutrition = scale_nutrition_from_per_100g(nutrition_from_orm(food), grams)

        return (
            ParsedMealPreview(
                name=food.name_tr,
                is_composite=False,
                icon_key=food.icon_key,
                food_item_id=food.id,
                quantity=display_qty,
                unit=out_unit,
                grams=grams,
                confidence=food_conf,
                nutrition=nutrition,
                ingredients=[],
            ),
            False,
        )

    def _parse_single_segment(self, segment: str) -> Optional[ParsedIngredientPreview]:
        """Extract (quantity, unit, food_name), match catalog, and calculate nutrition."""
        text = _strip_trailing_fillers(segment)
        if not text:
            return None

        quantity, unit_token, food_phrase = self._extract_qty_unit_phrase(text)
        food, confidence = self.matcher.match(food_phrase)
        if food is None:
            return None

        resolved_unit = unit_token or food.default_unit or "g"
        grams, canonical_unit = resolve_grams(
            quantity=quantity,
            unit=resolved_unit,
            unit_grams_map=food.unit_grams_map,
        )
        display_qty = normalize_stored_quantity(quantity, resolved_unit, canonical_unit)
        per_100g = nutrition_from_orm(food)
        nutrition = scale_nutrition_from_per_100g(per_100g, grams)

        return ParsedIngredientPreview(
            food_item_id=food.id,
            name=food.name_tr,
            icon_key=food.icon_key,
            quantity=display_qty,
            unit=canonical_unit,
            grams=grams,
            confidence=confidence,
            nutrition=nutrition,
        )


# ---------------------------------------------------------------------------
# Hybrid Orchestrator: Explicit -> Recipe DB / Catalog -> AI Cache -> Gemini AI
# ---------------------------------------------------------------------------

def parse_meal_hybrid(
    db: Session,
    text: str,
    catalog: list[FoodItem],
    *,
    use_ai: Optional[bool] = None,
) -> tuple[ParseOutcome, bool]:
    """Orchestrate Deterministic + Recipe DB + SQLite AI Cache + Gemini AI estimation."""
    parser = TurkishMealParser(catalog)
    gemini_cfg = load_gemini_config(db)
    cleaned = " ".join(text.strip().split())

    if not cleaned:
        return (
            ParseOutcome(parser_source="deterministic", parsed_meals=[], unrecognized_items=[]),
            gemini_cfg.is_configured,
        )

    # Mode 1: Explicit AI request (use_ai=True) -> prefer Gemini (or AI cache), fallback to local
    if use_ai is True:
        ai_res = parse_with_gemini(db, cleaned, catalog_matcher=parser.matcher)
        if ai_res is not None:
            return (
                ParseOutcome(
                    parser_source=ai_res.source,
                    parsed_meals=ai_res.meals,
                    unrecognized_items=[],
                    ai_note_tr=ai_res.ai_note_tr,
                ),
                gemini_cfg.is_configured,
            )
        local = parser.parse(cleaned)
        if not gemini_cfg.is_configured and not local.ai_note_tr:
            local.ai_note_tr = (
                "Gemini API anahtarı henüz eklenmedi; yerleşik veritabanı ile hesaplandı. "
                "Profil > Yapay Zeka (Gemini API) bölümünden ücretsiz anahtar ekleyebilirsin."
            )
        return local, gemini_cfg.is_configured

    # Mode 2: Local-only (use_ai=False)
    if use_ai is False:
        return parser.parse(cleaned), gemini_cfg.is_configured

    # Mode 3: Auto (use_ai=None)
    # Explicit colon/parentheses/içinde composite syntax is ALWAYS exact deterministic
    if parser._detect_composite(cleaned) is not None:
        return parser.parse(cleaned), gemini_cfg.is_configured

    local = parser.parse(cleaned)
    if not local.unrecognized_items:
        return local, gemini_cfg.is_configured

    # Some or all segments were not recognized locally -> check AI cache, then Gemini AI
    if not local.parsed_meals:
        ai_res = parse_with_gemini(db, cleaned, catalog_matcher=parser.matcher)
        if ai_res is not None:
            return (
                ParseOutcome(
                    parser_source=ai_res.source,
                    parsed_meals=ai_res.meals,
                    unrecognized_items=[],
                    ai_note_tr=ai_res.ai_note_tr,
                ),
                gemini_cfg.is_configured,
            )
    else:
        # Partial match: try AI cache / Gemini only for unrecognized segments
        remaining_unrecognized: list[str] = []
        ai_meals: list[ParsedMealPreview] = []
        used_gemini = False
        used_cache = False
        last_ai_note: Optional[str] = None

        for seg in local.unrecognized_items:
            ai_res = parse_with_gemini(db, seg, catalog_matcher=parser.matcher)
            if ai_res is not None:
                ai_meals.extend(ai_res.meals)
                last_ai_note = ai_res.ai_note_tr
                if ai_res.source == "gemini":
                    used_gemini = True
                else:
                    used_cache = True
            else:
                remaining_unrecognized.append(seg)

        if ai_meals:
            return (
                ParseOutcome(
                    parser_source="hybrid" if local.parsed_meals else ("gemini" if used_gemini else "ai_cache"),
                    parsed_meals=[*local.parsed_meals, *ai_meals],
                    unrecognized_items=remaining_unrecognized,
                    ai_note_tr=last_ai_note or local.ai_note_tr,
                ),
                gemini_cfg.is_configured,
            )

    # Fallback when Gemini is not configured and items remain unrecognized
    if not gemini_cfg.is_configured and not local.ai_note_tr:
        # Check cache alone one last time for partial/full normalized text
        cached = lookup_ai_cache(db, cleaned, catalog_matcher=parser.matcher)
        if cached is not None:
            return (
                ParseOutcome(
                    parser_source="ai_cache",
                    parsed_meals=cached.meals,
                    unrecognized_items=[],
                    ai_note_tr=cached.ai_note_tr,
                ),
                False,
            )
        local.ai_note_tr = (
            "Bazı yemekler yerleşik tarif veritabanında bulunamadı. "
            "Profil > Yapay Zeka (Gemini API) bölümünden ücretsiz anahtar ekleyerek "
            "istediğin her yemeğin ortalama kalorisini yapay zeka ile hesaplatabilirsin."
        )

    return local, gemini_cfg.is_configured

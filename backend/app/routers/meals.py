"""Meal CRUD (composite meals & simple foods) and Turkish NLP hybrid entry endpoints."""

from datetime import date

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import select
from sqlalchemy.orm import Session, selectinload

from app.database import get_db
from app.models import FoodItem, MealEntry, MealIngredient
from app.schemas import (
    DeleteResponse,
    ICON_KEYS,
    MealCreateRequest,
    MealEntryResponse,
    MealIngredientInput,
    MealType,
    MealUpdateRequest,
    NutritionTotals,
    ParsedMealPreview,
    ParseMealRequest,
    ParseMealResponse,
)
from app.services.nlp_parser import parse_meal_hybrid
from app.services.nutrition import (
    apply_nutrition_to_orm,
    infer_composite_icon_key,
    normalize_stored_quantity,
    normalize_unit,
    nutrition_from_orm,
    resolve_grams,
    scale_nutrition_from_per_100g,
    serialize_meal_entry,
    sum_nutrition,
)

router = APIRouter(prefix="/api/v1/meals", tags=["Meals & Hybrid NLP"])


def _build_meal_ingredient(db: Session, ing: MealIngredientInput) -> MealIngredient:
    """Resolve a single MealIngredientInput into a computed MealIngredient ORM instance."""
    food: FoodItem | None = None
    if ing.food_item_id is not None:
        food = db.get(FoodItem, ing.food_item_id)
        if food is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Malzeme besini bulunamadı (food_item_id={ing.food_item_id}).",
            )

    if food is not None:
        name = ing.name.strip() if ing.name else food.name_tr
        icon_key = (
            ing.icon_key
            if (ing.icon_key and ing.icon_key in ICON_KEYS)
            else food.icon_key
        )
        requested_unit = ing.unit or food.default_unit
        grams, canonical_unit = resolve_grams(
            quantity=ing.quantity,
            unit=requested_unit,
            unit_grams_map=food.unit_grams_map,
            explicit_grams=ing.grams,
        )
        stored_quantity = normalize_stored_quantity(
            ing.quantity, requested_unit, canonical_unit
        )
        nutrition = (
            ing.nutrition
            if ing.nutrition is not None
            else scale_nutrition_from_per_100g(nutrition_from_orm(food), grams)
        )
    else:
        name = (ing.name or "Malzeme").strip()
        icon_key = (
            ing.icon_key
            if (ing.icon_key and ing.icon_key in ICON_KEYS)
            else "ic_food_default"
        )
        requested_unit = ing.unit or "g"
        canonical_unit = normalize_unit(requested_unit)
        if canonical_unit in ("kg", "lt") and ing.grams is None:
            grams, canonical_unit = resolve_grams(
                quantity=ing.quantity,
                unit=requested_unit,
            )
            stored_quantity = normalize_stored_quantity(
                ing.quantity, requested_unit, canonical_unit
            )
        else:
            stored_quantity = round(float(ing.quantity), 2)
            grams = round(float(ing.grams if ing.grams is not None else ing.quantity), 1)
        nutrition = ing.nutrition or NutritionTotals()

    row = MealIngredient(
        food_item_id=food.id if food is not None else None,
        name=name,
        icon_key=icon_key,
        quantity=stored_quantity,
        unit=canonical_unit,
        grams=grams,
    )
    apply_nutrition_to_orm(row, nutrition)
    return row


def _persist_parsed_preview(
    db: Session,
    preview: ParsedMealPreview,
    log_date: str,
    meal_type: MealType,
) -> MealEntry:
    """Persist a ParsedMealPreview as a composite or simple MealEntry."""
    if preview.is_composite:
        ing_rows: list[MealIngredient] = []
        for ing in preview.ingredients:
            row = MealIngredient(
                food_item_id=ing.food_item_id,
                name=ing.name,
                icon_key=ing.icon_key,
                quantity=ing.quantity,
                unit=ing.unit,
                grams=ing.grams,
            )
            apply_nutrition_to_orm(row, ing.nutrition)
            ing_rows.append(row)

        entry = MealEntry(
            log_date=log_date,
            meal_type=meal_type.value,
            name=preview.name,
            is_composite=True,
            icon_key=preview.icon_key,
            food_item_id=None,
            quantity=preview.quantity,
            unit=preview.unit or "porsiyon",
            grams=preview.grams,
            ingredients=ing_rows,
        )
        apply_nutrition_to_orm(entry, preview.nutrition)
    else:
        entry = MealEntry(
            log_date=log_date,
            meal_type=meal_type.value,
            name=preview.name,
            is_composite=False,
            icon_key=preview.icon_key,
            food_item_id=preview.food_item_id,
            quantity=preview.quantity,
            unit=preview.unit,
            grams=preview.grams,
        )
        apply_nutrition_to_orm(entry, preview.nutrition)

    db.add(entry)
    return entry


@router.post("", response_model=MealEntryResponse, status_code=status.HTTP_201_CREATED)
def create_meal(
    payload: MealCreateRequest,
    db: Session = Depends(get_db),
) -> MealEntryResponse:
    """Create either a composite meal (with child ingredients) or a simple food entry."""
    if payload.is_composite:
        ing_rows = [_build_meal_ingredient(db, ing) for ing in payload.ingredients]
        totals = sum_nutrition(nutrition_from_orm(i) for i in ing_rows)
        total_grams = round(sum(i.grams for i in ing_rows), 1)
        clean_name = (payload.name or "").strip()
        icon_key = infer_composite_icon_key(
            clean_name,
            explicit_icon_key=payload.icon_key,
            ingredient_icons=[i.icon_key for i in ing_rows],
        )

        entry = MealEntry(
            log_date=payload.log_date,
            meal_type=payload.meal_type.value,
            name=clean_name,
            is_composite=True,
            icon_key=icon_key,
            food_item_id=None,
            quantity=round(float(payload.quantity), 2),
            unit=normalize_unit(payload.unit) if payload.unit else "porsiyon",
            grams=total_grams,
            ingredients=ing_rows,
        )
        apply_nutrition_to_orm(entry, totals)
    else:
        food: FoodItem | None = None
        if payload.food_item_id is not None:
            food = db.get(FoodItem, payload.food_item_id)
            if food is None:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail=f"Besin bulunamadı (food_item_id={payload.food_item_id}).",
                )

        if food is not None:
            name = payload.name.strip() if payload.name else food.name_tr
            icon_key = (
                payload.icon_key
                if (payload.icon_key and payload.icon_key in ICON_KEYS)
                else food.icon_key
            )
            requested_unit = payload.unit or food.default_unit or "g"
            grams, canonical_unit = resolve_grams(
                quantity=payload.quantity,
                unit=requested_unit,
                unit_grams_map=food.unit_grams_map,
                explicit_grams=payload.grams,
            )
            stored_quantity = normalize_stored_quantity(
                payload.quantity, requested_unit, canonical_unit
            )
            nutrition = (
                payload.nutrition
                if payload.nutrition is not None
                else scale_nutrition_from_per_100g(nutrition_from_orm(food), grams)
            )
        else:
            name = (payload.name or "").strip()
            icon_key = (
                payload.icon_key
                if (payload.icon_key and payload.icon_key in ICON_KEYS)
                else "ic_food_default"
            )
            requested_unit = payload.unit or "porsiyon"
            canonical_unit = normalize_unit(requested_unit)
            if canonical_unit in ("kg", "lt") and payload.grams is None:
                grams, canonical_unit = resolve_grams(
                    quantity=payload.quantity,
                    unit=requested_unit,
                )
                stored_quantity = normalize_stored_quantity(
                    payload.quantity, requested_unit, canonical_unit
                )
            else:
                stored_quantity = round(float(payload.quantity), 2)
                grams = round(
                    float(payload.grams if payload.grams is not None else payload.quantity),
                    1,
                )
            nutrition = payload.nutrition or NutritionTotals()

        entry = MealEntry(
            log_date=payload.log_date,
            meal_type=payload.meal_type.value,
            name=name,
            is_composite=False,
            icon_key=icon_key,
            food_item_id=food.id if food is not None else None,
            quantity=stored_quantity,
            unit=canonical_unit,
            grams=grams,
        )
        apply_nutrition_to_orm(entry, nutrition)

    db.add(entry)
    db.commit()
    db.refresh(entry)
    return serialize_meal_entry(entry)


@router.post("/parse", response_model=ParseMealResponse)
def parse_natural_language_meal(
    payload: ParseMealRequest,
    db: Session = Depends(get_db),
) -> ParseMealResponse:
    """Parse natural Turkish meal text using Deterministic + Recipe DB + Gemini AI.

    Supports both preview-only mode (save=false) and one-step parse-and-save (save=true).
    """
    catalog = list(db.scalars(select(FoodItem)).all())
    outcome, gemini_configured = parse_meal_hybrid(
        db,
        payload.text,
        catalog,
        use_ai=payload.use_ai,
    )

    saved_ids: list[int] = []
    did_save = False
    if payload.save and outcome.parsed_meals:
        target_date = payload.log_date or date.today().isoformat()
        target_meal_type = payload.meal_type or MealType.SNACK
        created_entries: list[MealEntry] = []
        for preview in outcome.parsed_meals:
            created_entries.append(
                _persist_parsed_preview(db, preview, target_date, target_meal_type)
            )
        db.commit()
        for entry in created_entries:
            db.refresh(entry)
            saved_ids.append(entry.id)
        did_save = True

    return ParseMealResponse(
        raw_text=payload.text,
        parser_source=outcome.parser_source,  # type: ignore[arg-type]
        parsed_meals=outcome.parsed_meals,
        unrecognized_items=outcome.unrecognized_items,
        saved=did_save,
        saved_meal_ids=saved_ids,
        ai_note_tr=outcome.ai_note_tr,
        gemini_configured=gemini_configured,
    )


@router.put("/{meal_id}", response_model=MealEntryResponse)
def update_meal(
    meal_id: int,
    payload: MealUpdateRequest,
    db: Session = Depends(get_db),
) -> MealEntryResponse:
    """Update a simple food or composite meal and recalculate totals deterministically."""
    entry = db.scalar(
        select(MealEntry)
        .options(selectinload(MealEntry.ingredients))
        .where(MealEntry.id == meal_id)
    )
    if entry is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Öğün bulunamadı (id={meal_id}).",
        )

    if payload.log_date is not None:
        entry.log_date = payload.log_date
    if payload.meal_type is not None:
        entry.meal_type = payload.meal_type.value
    was_composite = entry.is_composite
    if payload.is_composite is not None:
        entry.is_composite = payload.is_composite
        if was_composite and not entry.is_composite and entry.ingredients:
            entry.ingredients.clear()
            db.flush()
    if payload.name is not None and payload.name.strip():
        entry.name = payload.name.strip()

    if entry.is_composite:
        if payload.ingredients is not None:
            if not payload.ingredients:
                raise HTTPException(
                    status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                    detail="Bileşik öğün en az bir malzeme içermelidir.",
                )
            entry.ingredients.clear()
            db.flush()
            new_ingredients = [
                _build_meal_ingredient(db, ing) for ing in payload.ingredients
            ]
            entry.ingredients.extend(new_ingredients)

            totals = sum_nutrition(nutrition_from_orm(i) for i in new_ingredients)
            entry.grams = round(sum(i.grams for i in new_ingredients), 1)
            apply_nutrition_to_orm(entry, totals)

        if payload.icon_key is not None and payload.icon_key in ICON_KEYS:
            entry.icon_key = payload.icon_key
        elif payload.name is not None:
            entry.icon_key = infer_composite_icon_key(
                entry.name,
                explicit_icon_key=payload.icon_key,
                ingredient_icons=[i.icon_key for i in entry.ingredients],
            )
    else:
        # Simple food update
        if payload.food_item_id is not None:
            entry.food_item_id = payload.food_item_id
        if payload.quantity is not None:
            entry.quantity = round(float(payload.quantity), 2)
        raw_unit = payload.unit if payload.unit is not None else entry.unit

        food: FoodItem | None = (
            db.get(FoodItem, entry.food_item_id)
            if entry.food_item_id is not None
            else None
        )
        if payload.food_item_id is not None and food is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Besin bulunamadı (food_item_id={payload.food_item_id}).",
            )

        recalc_needed = any(
            v is not None
            for v in (
                payload.food_item_id,
                payload.quantity,
                payload.unit,
                payload.grams,
                payload.nutrition,
            )
        )

        if payload.icon_key is not None and payload.icon_key in ICON_KEYS:
            entry.icon_key = payload.icon_key
        elif food is not None and payload.food_item_id is not None:
            entry.icon_key = food.icon_key

        if recalc_needed:
            if food is not None:
                grams, canonical_unit = resolve_grams(
                    quantity=entry.quantity,
                    unit=raw_unit,
                    unit_grams_map=food.unit_grams_map,
                    explicit_grams=payload.grams,
                )
                entry.quantity = normalize_stored_quantity(
                    entry.quantity, raw_unit, canonical_unit
                )
                entry.unit = canonical_unit
                entry.grams = grams
                nutrition = (
                    payload.nutrition
                    if payload.nutrition is not None
                    else scale_nutrition_from_per_100g(nutrition_from_orm(food), grams)
                )
                apply_nutrition_to_orm(entry, nutrition)
            else:
                canonical_unit = normalize_unit(raw_unit)
                if canonical_unit in ("kg", "lt") and payload.grams is None:
                    grams, canonical_unit = resolve_grams(
                        quantity=entry.quantity,
                        unit=raw_unit,
                    )
                    entry.quantity = normalize_stored_quantity(
                        entry.quantity, raw_unit, canonical_unit
                    )
                    entry.unit = canonical_unit
                    entry.grams = grams
                else:
                    if payload.unit is not None:
                        entry.unit = canonical_unit
                    if payload.grams is not None:
                        entry.grams = round(float(payload.grams), 1)
                if payload.nutrition is not None:
                    apply_nutrition_to_orm(entry, payload.nutrition)

    db.commit()
    db.refresh(entry)
    return serialize_meal_entry(entry)


@router.delete("/{meal_id}", response_model=DeleteResponse)
def delete_meal(
    meal_id: int,
    db: Session = Depends(get_db),
) -> DeleteResponse:
    """Delete a meal entry (and cascade-delete child ingredients if composite)."""
    entry = db.get(MealEntry, meal_id)
    if entry is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Öğün bulunamadı (id={meal_id}).",
        )
    db.delete(entry)
    db.commit()
    return DeleteResponse(deleted=True, id=meal_id)

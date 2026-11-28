"""Saved composite meal templates (reusable custom recipes) endpoints."""

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import select
from sqlalchemy.orm import Session, selectinload

from app.database import get_db
from app.models import (
    FoodItem,
    MealEntry,
    MealIngredient,
    SavedMealTemplate,
    SavedMealTemplateIngredient,
)
from app.schemas import (
    DeleteResponse,
    ICON_KEYS,
    MealEntryResponse,
    MealIngredientInput,
    NutritionTotals,
    SavedMealTemplateResponse,
    SavedTemplateApplyRequest,
    SavedTemplateCreateRequest,
)
from app.services.nutrition import (
    apply_nutrition_to_orm,
    infer_composite_icon_key,
    normalize_stored_quantity,
    normalize_unit,
    nutrition_from_orm,
    resolve_grams,
    scale_nutrition_by_factor,
    scale_nutrition_from_per_100g,
    serialize_meal_entry,
    serialize_template,
    sum_nutrition,
)

router = APIRouter(prefix="/api/v1/templates", tags=["Saved Meal Templates"])


def _build_template_ingredient(
    db: Session, ing: MealIngredientInput
) -> SavedMealTemplateIngredient:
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

    row = SavedMealTemplateIngredient(
        food_item_id=food.id if food is not None else None,
        name=name,
        icon_key=icon_key,
        quantity=stored_quantity,
        unit=canonical_unit,
        grams=grams,
    )
    apply_nutrition_to_orm(row, nutrition)
    return row


@router.get("", response_model=list[SavedMealTemplateResponse])
def list_templates(db: Session = Depends(get_db)) -> list[SavedMealTemplateResponse]:
    """List all saved custom composite meal templates."""
    stmt = (
        select(SavedMealTemplate)
        .options(selectinload(SavedMealTemplate.ingredients))
        .order_by(SavedMealTemplate.created_at.desc(), SavedMealTemplate.id.desc())
    )
    templates = list(db.scalars(stmt).all())
    return [serialize_template(t) for t in templates]


@router.post(
    "",
    response_model=SavedMealTemplateResponse,
    status_code=status.HTTP_201_CREATED,
)
def create_template(
    payload: SavedTemplateCreateRequest,
    db: Session = Depends(get_db),
) -> SavedMealTemplateResponse:
    """Create a reusable composite meal template from ingredients or an existing MealEntry."""
    template_ingredients: list[SavedMealTemplateIngredient] = []

    if payload.source_meal_id is not None:
        source_meal = db.scalar(
            select(MealEntry)
            .options(selectinload(MealEntry.ingredients))
            .where(MealEntry.id == payload.source_meal_id)
        )
        if source_meal is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Kaynak öğün bulunamadı (id={payload.source_meal_id}).",
            )

        name = (payload.name or source_meal.name).strip()
        default_meal_type = (
            payload.default_meal_type.value
            if payload.default_meal_type
            else source_meal.meal_type
        )
        explicit_icon = payload.icon_key or source_meal.icon_key

        if source_meal.ingredients:
            for src_ing in source_meal.ingredients:
                row = SavedMealTemplateIngredient(
                    food_item_id=src_ing.food_item_id,
                    name=src_ing.name,
                    icon_key=src_ing.icon_key,
                    quantity=src_ing.quantity,
                    unit=src_ing.unit,
                    grams=src_ing.grams,
                )
                apply_nutrition_to_orm(row, nutrition_from_orm(src_ing))
                template_ingredients.append(row)
        else:
            row = SavedMealTemplateIngredient(
                food_item_id=source_meal.food_item_id,
                name=source_meal.name,
                icon_key=source_meal.icon_key,
                quantity=source_meal.quantity,
                unit=source_meal.unit,
                grams=source_meal.grams,
            )
            apply_nutrition_to_orm(row, nutrition_from_orm(source_meal))
            template_ingredients.append(row)
    else:
        name = (payload.name or "").strip()
        default_meal_type = (
            payload.default_meal_type.value if payload.default_meal_type else None
        )
        explicit_icon = payload.icon_key
        for ing in payload.ingredients:
            template_ingredients.append(_build_template_ingredient(db, ing))

    totals = sum_nutrition(nutrition_from_orm(i) for i in template_ingredients)
    total_grams = round(sum(i.grams for i in template_ingredients), 1)
    icon_key = infer_composite_icon_key(
        name,
        explicit_icon_key=explicit_icon,
        ingredient_icons=[i.icon_key for i in template_ingredients],
    )

    template = SavedMealTemplate(
        name=name,
        icon_key=icon_key,
        default_meal_type=default_meal_type,
        grams=total_grams,
        ingredients=template_ingredients,
    )
    apply_nutrition_to_orm(template, totals)

    db.add(template)
    db.commit()
    db.refresh(template)
    return serialize_template(template)


@router.post(
    "/{template_id}/apply",
    response_model=MealEntryResponse,
    status_code=status.HTTP_201_CREATED,
)
def apply_template(
    template_id: int,
    payload: SavedTemplateApplyRequest,
    db: Session = Depends(get_db),
) -> MealEntryResponse:
    """Instantiate a saved composite recipe template onto a specific day and meal slot."""
    template = db.scalar(
        select(SavedMealTemplate)
        .options(selectinload(SavedMealTemplate.ingredients))
        .where(SavedMealTemplate.id == template_id)
    )
    if template is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Tarif şablonu bulunamadı (id={template_id}).",
        )

    servings = float(payload.servings)
    meal_ingredients: list[MealIngredient] = []
    for tmpl_ing in template.ingredients:
        scaled_nutrition = scale_nutrition_by_factor(
            nutrition_from_orm(tmpl_ing), servings
        )
        meal_ing = MealIngredient(
            food_item_id=tmpl_ing.food_item_id,
            name=tmpl_ing.name,
            icon_key=tmpl_ing.icon_key,
            quantity=round(tmpl_ing.quantity * servings, 2),
            unit=tmpl_ing.unit,
            grams=round(tmpl_ing.grams * servings, 1),
        )
        apply_nutrition_to_orm(meal_ing, scaled_nutrition)
        meal_ingredients.append(meal_ing)

    totals = sum_nutrition(nutrition_from_orm(i) for i in meal_ingredients)
    total_grams = round(sum(i.grams for i in meal_ingredients), 1)

    entry = MealEntry(
        log_date=payload.log_date,
        meal_type=payload.meal_type.value,
        name=template.name,
        is_composite=True,
        icon_key=template.icon_key,
        food_item_id=None,
        quantity=round(servings, 2),
        unit="porsiyon",
        grams=total_grams,
        ingredients=meal_ingredients,
    )
    apply_nutrition_to_orm(entry, totals)

    db.add(entry)
    db.commit()
    db.refresh(entry)
    return serialize_meal_entry(entry)


@router.delete("/{template_id}", response_model=DeleteResponse)
def delete_template(
    template_id: int,
    db: Session = Depends(get_db),
) -> DeleteResponse:
    """Delete a saved composite meal template."""
    template = db.get(SavedMealTemplate, template_id)
    if template is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Tarif şablonu bulunamadı (id={template_id}).",
        )
    db.delete(template)
    db.commit()
    return DeleteResponse(deleted=True, id=template_id)

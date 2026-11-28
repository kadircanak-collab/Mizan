"""Turkish & custom food catalog search and creation endpoints."""

from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.database import get_db
from app.models import FoodItem
from app.schemas import FoodCreateRequest, FoodItemResponse, FoodSearchResponse
from app.services.nlp_parser import ascii_fold_tr
from app.services.nutrition import apply_nutrition_to_orm, serialize_food_item

router = APIRouter(prefix="/api/v1/foods", tags=["Food Catalog"])


def _search_rank(food: FoodItem, query_folded: str) -> Optional[tuple[int, str]]:
    """Return a sort key if food matches query_folded (lower rank = better match), else None."""
    name_folded = ascii_fold_tr(food.name_tr)
    if name_folded == query_folded:
        return (0, name_folded)
    if name_folded.startswith(query_folded):
        return (1, name_folded)
    if query_folded in name_folded:
        return (2, name_folded)

    for alias in food.aliases or []:
        alias_folded = ascii_fold_tr(alias)
        if alias_folded == query_folded:
            return (1, name_folded)
        if alias_folded.startswith(query_folded):
            return (2, name_folded)
        if query_folded in alias_folded:
            return (3, name_folded)

    query_tokens = query_folded.split()
    if len(query_tokens) > 1:
        searchable = " ".join([name_folded, *(ascii_fold_tr(a) for a in (food.aliases or []))])
        if all(tok in searchable for tok in query_tokens):
            return (4, name_folded)

    return None


@router.get("", response_model=FoodSearchResponse)
def search_foods(
    q: Optional[str] = Query(default=None, description="Turkish or ASCII-folded food search query"),
    category: Optional[str] = Query(default=None, description="Filter by category key"),
    limit: int = Query(default=50, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    db: Session = Depends(get_db),
) -> FoodSearchResponse:
    """Search the Turkish & custom food catalog with Turkish character folding."""
    stmt = select(FoodItem)
    if category:
        stmt = stmt.where(FoodItem.category == category.strip().lower())

    all_foods = list(db.scalars(stmt).all())

    if q and q.strip():
        query_folded = ascii_fold_tr(q)
        ranked: list[tuple[tuple[int, str], FoodItem]] = []
        for food in all_foods:
            rank = _search_rank(food, query_folded)
            if rank is not None:
                ranked.append((rank, food))
        ranked.sort(key=lambda pair: pair[0])
        matched = [food for _, food in ranked]
    else:
        matched = sorted(all_foods, key=lambda f: ascii_fold_tr(f.name_tr))

    total = len(matched)
    page = matched[offset : offset + limit]
    return FoodSearchResponse(
        items=[serialize_food_item(f) for f in page],
        total=total,
    )


@router.get("/{food_id}", response_model=FoodItemResponse)
def get_food(food_id: int, db: Session = Depends(get_db)) -> FoodItemResponse:
    """Fetch a single food item by ID."""
    food = db.get(FoodItem, food_id)
    if food is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Besin bulunamadı (id={food_id}).",
        )
    return serialize_food_item(food)


@router.post("", response_model=FoodItemResponse, status_code=status.HTTP_201_CREATED)
def create_custom_food(
    payload: FoodCreateRequest,
    db: Session = Depends(get_db),
) -> FoodItemResponse:
    """Add a custom food item to the catalog (per-100g macros and optional 8 micros)."""
    clean_name = payload.name_tr.strip()
    existing = db.scalar(select(FoodItem).where(FoodItem.name_tr == clean_name))
    if existing is not None:
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail=f"'{clean_name}' adında bir besin zaten katalogda mevcut.",
        )

    food = FoodItem(
        name_tr=clean_name,
        aliases=[a.strip() for a in payload.aliases if a.strip()],
        category=payload.category.strip().lower() or "other",
        icon_key=payload.icon_key,
        is_custom=True,
        default_unit=payload.default_unit.strip().lower(),
        unit_grams_map=payload.unit_grams_map,
    )
    apply_nutrition_to_orm(food, payload.nutrition_per_100g)

    db.add(food)
    db.commit()
    db.refresh(food)
    return serialize_food_item(food)

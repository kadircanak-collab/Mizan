"""FastAPI entrypoint for Mizan Backend API & Nutrition Calculation Engine."""

from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import Depends, FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.config import settings
from app.database import Base, SessionLocal, engine, get_db
from app.models import FoodItem
from app.routers import days, foods, meals, profile, settings as ai_settings, templates
from app.schemas import HealthResponse
from app.seed import seed_database

STATIC_DIR = Path(__file__).resolve().parent / "static"


@asynccontextmanager
async def lifespan(_app: FastAPI):
    """Initialize SQLite schema and seed Turkish food catalog on startup."""
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        seed_database(db)
    finally:
        db.close()
    yield


app = FastAPI(
    title=settings.APP_NAME,
    version=settings.APP_VERSION,
    description=(
        "Mizan — Turkish Diet, Calorie Deficit & Composite Meal Nutrition Engine. "
        "Provides Mifflin-St Jeor BMR/TDEE computation, Calorie Light status, "
        "8-micronutrient tracking, Turkish food catalog, composite dishes with "
        "ingredient breakdown, saved recipe templates, and deterministic Turkish NLP meal parsing."
    ),
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.CORS_ORIGINS,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(profile.router)
app.include_router(foods.router)
app.include_router(days.router)
app.include_router(meals.router)
app.include_router(templates.router)
app.include_router(ai_settings.router)

app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")


@app.get("/", include_in_schema=False)
def serve_web_ui() -> FileResponse:
    """Serve the Warm Minimalist Mizan mobile-first Web UI."""
    return FileResponse(STATIC_DIR / "index.html", media_type="text/html")


@app.get("/health", response_model=HealthResponse, tags=["Health"])
def health_check(db: Session = Depends(get_db)) -> HealthResponse:
    """Service health & seeded catalog check."""
    foods_count = db.scalar(select(func.count(FoodItem.id))) or 0
    return HealthResponse(
        status="ok",
        service="mizan-api",
        version=settings.APP_VERSION,
        foods_seeded=int(foods_count),
    )

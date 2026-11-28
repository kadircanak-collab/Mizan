"""Application configuration settings for Mizan API."""

from pathlib import Path
from typing import Optional

from pydantic_settings import BaseSettings, SettingsConfigDict

BASE_DIR = Path(__file__).resolve().parent.parent
DEFAULT_DB_PATH = BASE_DIR / "mizan.db"


class Settings(BaseSettings):
    """Environment-backed runtime settings."""

    APP_NAME: str = "Mizan API"
    APP_VERSION: str = "1.0.0"
    DEBUG: bool = False

    # SQLite database URL (override with sqlite:///:memory: in tests)
    DATABASE_URL: str = f"sqlite:///{DEFAULT_DB_PATH.as_posix()}"

    # CORS settings (permissive by default for Android emulator / local dev)
    CORS_ORIGINS: list[str] = ["*"]

    # Optional pluggable LLM / Gemini AI configuration (also configurable at runtime via /api/v1/settings/ai)
    LLM_API_KEY: Optional[str] = None
    LLM_BASE_URL: str = "https://api.openai.com/v1"
    LLM_MODEL: str = "gpt-4o-mini"
    LLM_TIMEOUT_SECONDS: float = 10.0

    GEMINI_API_KEY: Optional[str] = None
    GEMINI_MODEL: str = "gemini-3.5-flash-lite"
    GEMINI_SEARCH_GROUNDING: bool = False
    GEMINI_TIMEOUT_SECONDS: float = 35.0

    model_config = SettingsConfigDict(
        env_prefix="MIZAN_",
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )


settings = Settings()

"""Runtime AI (Gemini API) configuration and connectivity test endpoints."""

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.database import get_db
from app.schemas import AiSettingsResponse, AiSettingsUpdateRequest, AiTestResponse
from app.services.gemini_parser import (
    get_ai_settings_response,
    test_gemini_connection,
    update_ai_settings,
)

router = APIRouter(prefix="/api/v1/settings", tags=["AI Settings"])


@router.get("/ai", response_model=AiSettingsResponse)
def get_ai_settings(db: Session = Depends(get_db)) -> AiSettingsResponse:
    """Return current Gemini AI configuration status (API key is always masked)."""
    return get_ai_settings_response(db)


@router.put("/ai", response_model=AiSettingsResponse)
def put_ai_settings(
    payload: AiSettingsUpdateRequest,
    db: Session = Depends(get_db),
) -> AiSettingsResponse:
    """Save or update Gemini API key, model name, and Google Search grounding toggle."""
    return update_ai_settings(db, payload)


@router.post("/ai/test", response_model=AiTestResponse)
def post_ai_test(db: Session = Depends(get_db)) -> AiTestResponse:
    """Verify live connectivity to Gemini API using the saved key."""
    return test_gemini_connection(db)

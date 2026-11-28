# Mizan Backend API & Turkish Nutrition Engine

FastAPI + SQLAlchemy 2.0 + SQLite backend powering the **Mizan** Turkish Android diet & nutrition application.

## Features
- **Mifflin-St Jeor BMR / TDEE / Calorie Deficit Engine** with sex-specific minimum safe calorie clamps (`1200 kcal` female / `1500 kcal` male) and live safety warnings.
- **Calorie Light & Deficit Bar** deterministic status engine (`under_minimum`, `ideal_deficit`, `near_target`, `over_target`) with natural Turkish feedback copy.
- **82 Seeded Authentic Turkish & Everyday Foods** (`app/data/turkish_foods.py`) with per-100g macros + **8 key micronutrients** (`fiber_g`, `sugar_g`, `sodium_mg`, `calcium_mg`, `iron_mg`, `vitamin_c_mg`, `vitamin_d_mcg`, `vitamin_b12_mcg`) and Turkish household unit gram conversions (`adet`, `dilim`, `yemek kaşığı`, `tatlı kaşığı`, `çay kaşığı`, `su bardağı`, `çay bardağı`, `fincan`, `kase`, `avuç`, `porsiyon`, `kibrit kutusu`).
- **Composite Meals & Simple Foods**: Supports both multi-ingredient recipes (e.g., *Sucuklu Yumurta* with exact per-ingredient breakdown & automatic aggregation) and individual simple foods (e.g., *Beyaz Peynir*, *Siyah Zeytin*) with strict icon keys.
- **Deterministic Turkish NLP Meal Parser** (`POST /api/v1/meals/parse`) with optional pluggable `LLMParserHook` interface (`MIZAN_LLM_API_KEY`).
- **Saved Meal Templates** for one-tap logging of reusable custom composite recipes with serving scaling.

## Quick Start (Python 3.11+)

### Windows (PowerShell)
```powershell
cd backend
.\run.ps1
```

### Linux / macOS
```bash
cd backend
chmod +x run.sh
./run.sh
```

### Manual Setup
```bash
cd backend
python -m venv .venv
# Windows: .venv\Scripts\activate
# Unix:    source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

- Interactive Swagger UI: `http://localhost:8000/docs`
- OpenAPI JSON schema: `http://localhost:8000/openapi.json`
- Android Emulator base URL: `http://10.0.2.2:8000`

## Environment Variables (`MIZAN_` prefix)
| Variable | Default | Description |
|---|---|---|
| `MIZAN_DATABASE_URL` | `sqlite:///.../backend/mizan.db` | SQLAlchemy DB URL |
| `MIZAN_CORS_ORIGINS` | `["*"]` | Allowed CORS origins |
| `MIZAN_LLM_API_KEY` | `None` | Optional API key to enable pluggable LLM parser hook |
| `MIZAN_LLM_MODEL` | `gpt-4o-mini` | Optional model name when LLM hook is active |

## Full API Specification
See [docs/api-contract.md](../docs/api-contract.md).

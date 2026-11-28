#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if [ ! -d ".venv" ]; then
  echo "Creating Python virtual environment (.venv)..."
  python3 -m venv .venv
fi

echo "Installing dependencies..."
.venv/bin/pip install -r requirements.txt

echo "Starting Mizan API on http://0.0.0.0:8000 (Android emulator: http://10.0.2.2:8000)..."
exec .venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload

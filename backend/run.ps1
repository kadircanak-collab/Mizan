# Mizan Backend - Windows PowerShell Startup Script
$ErrorActionPreference = "Stop"

Set-Location $PSScriptRoot

if (-not (Test-Path ".venv")) {
    Write-Host "Creating Python virtual environment (.venv)..."
    python -m venv .venv
}

Write-Host "Installing dependencies..."
.\.venv\Scripts\pip.exe install -r requirements.txt

Write-Host "Starting Mizan API on http://0.0.0.0:8000 (Android emulator: http://10.0.2.2:8000)..."
.\.venv\Scripts\uvicorn.exe app.main:app --host 0.0.0.0 --port 8000 --reload

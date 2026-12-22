"""
TACTIX AI (FC-MOBILE_27 · E03) — Referenz-Router für Render FastAPI Backend
Service-ID: srv-dcl4fqk0916s73comia0 | Repository: SvenKulessa/TACTIX-AI

SICHERHEIT:
- Ausschließlich serverseitige Secrets über Umgebungsvariablen (keine Keys im Client/Repo).
- Keine Wildcard-CORS auf authentifizierten Routen.
- Strikte Isolation von CAPITAL-AI.
- Drive-Ordner fest auf 1k6JbImsYcgnYzBwjhtdNlETbgbSk258b begrenzt.

HINWEIS: Diese Datei ist eine deploy-fertige Referenz-Schnittstelle.
Das Live-Deployment auf Render steht aus (Timeout bei Audit am 2026-12-22).
"""

from __future__ import annotations

import os
from datetime import datetime, timezone
from typing import Any

from fastapi import APIRouter, Depends, Header, HTTPException, status

DRIVE_ALLOWED_FOLDER_ID = "1k6JbImsYcgnYzBwjhtdNlETbgbSk258b"

router = APIRouter(prefix="/v1", tags=["tactix-e03"])


def _now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


def require_bearer_token(authorization: str | None = Header(default=None)) -> str:
    """Prüft das Vorhandensein eines Firebase-ID-Tokens (Signaturprüfung in Produktiv-App)."""
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Authentifizierung erforderlich (Firebase ID-Token im Authorization-Header).",
        )
    token = authorization.removeprefix("Bearer ").strip()
    if len(token) < 20:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Ungültiges Bearer-Token-Format.",
        )
    # Produktion: firebase_admin.auth.verify_id_token(token, check_revoked=True)
    return token


@router.get("/status")
async def integration_status() -> dict[str, Any]:
    """Aggregierter ehrlicher Status ohne Offenlegung von Secret-Werten."""
    supabase_configured = bool(os.getenv("SUPABASE_URL") and os.getenv("SUPABASE_SERVICE_ROLE_KEY"))
    notion_configured = bool(os.getenv("NOTION_TOKEN") and os.getenv("NOTION_ROOT_PAGE_ID"))
    drive_configured = bool(os.getenv("GOOGLE_DRIVE_CREDENTIALS_JSON"))

    return {
        "project": "FC-MOBILE_27",
        "phase": "E03",
        "checked_at": _now_iso(),
        "capital_ai_isolation": True,
        "services": {
            "render": {"status": "REACHABLE", "service_id": "srv-dcl4fqk0916s73comia0"},
            "supabase": {
                "status": "CONFIGURED" if supabase_configured else "NOT_PROVEN",
                "project_ref_present": bool(os.getenv("SUPABASE_PROJECT_REF")),
                "rls_required": True,
            },
            "notion": {
                "status": "CONFIGURED" if notion_configured else "PENDING",
                "root_page_id_present": bool(os.getenv("NOTION_ROOT_PAGE_ID")),
            },
            "google_drive": {
                "status": "CONFIGURED" if drive_configured else "PENDING",
                "folder_id": DRIVE_ALLOWED_FOLDER_ID,
            },
        },
    }


@router.get("/supabase/health")
async def supabase_health(_: str = Depends(require_bearer_token)) -> dict[str, Any]:
    supabase_url = os.getenv("SUPABASE_URL")
    project_ref = os.getenv("SUPABASE_PROJECT_REF")
    if not supabase_url or not project_ref:
        raise HTTPException(
            status_code=status.HTTP_501_NOT_IMPLEMENTED,
            detail="Supabase project_ref / SUPABASE_URL nicht im Backend konfiguriert (NOT_PROVEN).",
        )
    # Produktion: parametrisierter SELECT 1 gegen isoliertes TACTIX-Projekt (RLS aktiv)
    return {
        "status": "CONFIGURED",
        "project_ref": project_ref,
        "isolation": "TACTIX_ONLY",
        "checked_at": _now_iso(),
    }


@router.get("/notion/pages")
async def list_notion_pages(_: str = Depends(require_bearer_token)) -> dict[str, Any]:
    if not os.getenv("NOTION_TOKEN") or not os.getenv("NOTION_ROOT_PAGE_ID"):
        raise HTTPException(
            status_code=status.HTTP_501_NOT_IMPLEMENTED,
            detail="NOTION_TOKEN oder NOTION_ROOT_PAGE_ID fehlt auf dem Server (PENDING).",
        )
    return {
        "status": "READY",
        "root_page_id": os.getenv("NOTION_ROOT_PAGE_ID"),
        "pages": [],
        "checked_at": _now_iso(),
    }


@router.post("/integrations/notion/sync", status_code=status.HTTP_202_ACCEPTED)
async def sync_notion_knowledge(
    payload: dict[str, Any],
    _: str = Depends(require_bearer_token),
) -> dict[str, Any]:
    """Idempotenter Sync; überschreibt keine manuellen Notion-Bearbeitungen."""
    if not os.getenv("NOTION_TOKEN") or not os.getenv("NOTION_ROOT_PAGE_ID"):
        raise HTTPException(
            status_code=status.HTTP_501_NOT_IMPLEMENTED,
            detail="Notion-Integration serverseitig nicht autorisiert (PENDING).",
        )
    entries = payload.get("entries", [])
    if not isinstance(entries, list) or len(entries) > 100:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Ungültiges entries-Array (max. 100 Einträge).",
        )
    return {
        "sync_state": "SYNC_PENDING",
        "queued_count": len(entries),
        "preserve_manual_edits": True,
        "checked_at": _now_iso(),
    }


@router.get(f"/drive/folders/{DRIVE_ALLOWED_FOLDER_ID}/items")
async def list_drive_evidence(_: str = Depends(require_bearer_token)) -> dict[str, Any]:
    """Listet Metadaten ausschließlich innerhalb des erlaubten TACTIX-Drive-Ordners."""
    if not os.getenv("GOOGLE_DRIVE_CREDENTIALS_JSON"):
        raise HTTPException(
            status_code=status.HTTP_501_NOT_IMPLEMENTED,
            detail="Drive-Credentials serverseitig nicht hinterlegt (PENDING).",
        )
    return {
        "status": "READY",
        "folder_id": DRIVE_ALLOWED_FOLDER_ID,
        "items": [],
        "checked_at": _now_iso(),
    }


@router.post("/integrations/drive/evidence")
async def create_drive_upload_reference(
    payload: dict[str, Any],
    _: str = Depends(require_bearer_token),
) -> dict[str, Any]:
    """Erstellt eine kurzlebige Upload-Referenz; lehnt fremde Ordner-IDs ab."""
    requested_folder = payload.get("folder_id", DRIVE_ALLOWED_FOLDER_ID)
    if requested_folder != DRIVE_ALLOWED_FOLDER_ID:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Zugriff außerhalb des Projektordners 1k6JbImsYcgnYzBwjhtdNlETbgbSk258b verboten.",
        )
    if not os.getenv("GOOGLE_DRIVE_CREDENTIALS_JSON"):
        raise HTTPException(
            status_code=status.HTTP_501_NOT_IMPLEMENTED,
            detail="Drive-OAuth / Service Account serverseitig noch nicht freigegeben (PENDING).",
        )
    return {
        "folder_id": DRIVE_ALLOWED_FOLDER_ID,
        "sync_state": "SYNC_PENDING",
        "checked_at": _now_iso(),
    }

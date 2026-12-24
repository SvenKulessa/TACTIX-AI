"""TACTIX integration gateway: fail closed until providers are implemented."""
import os
from fastapi import APIRouter, Depends, Header, HTTPException
import firebase_admin
from firebase_admin import auth

router = APIRouter(prefix="/v1")
PROJECT = "aifinancial-500208"

def firebase_app():
    try:
        return firebase_admin.get_app("tactix")
    except ValueError:
        return firebase_admin.initialize_app(options={"projectId": PROJECT}, name="tactix")

def require_bearer_token(authorization: str | None = Header(default=None)) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(401, "Authentication required")
    token = authorization[7:].strip()
    if not token or len(token) > 16384:
        raise HTTPException(401, "Invalid token")
    # Render bootstrap is intentionally offline for providers until separate admission.
    if os.getenv("TACTIX_FIREBASE_AUTH_ENABLED") != "true":
        raise HTTPException(503, "Authentication unavailable")
    if "FIREBASE_AUTH_EMULATOR_HOST" in os.environ:
        raise HTTPException(503, "Authentication unavailable")
    try:
        claims = auth.verify_id_token(token, app=firebase_app(), check_revoked=True)
    except (auth.InvalidIdTokenError, auth.ExpiredIdTokenError, auth.RevokedIdTokenError, auth.UserDisabledError):
        raise HTTPException(401, "Invalid token") from None
    except Exception:
        raise HTTPException(503, "Authentication unavailable") from None
    allowed = {uid.strip() for uid in os.getenv("TACTIX_ALLOWED_UIDS", "").split(",") if uid.strip()}
    if claims.get("uid") not in allowed or claims.get("tactix_access") is not True:
        raise HTTPException(403, "Access denied")
    return claims["uid"]

@router.get("/status")
def integration_status():
    return {"project": "FC-MOBILE_27", "services": {
        "supabase": {"status": "NOT_PROVEN"},
        "notion": {"status": "NOT_PROVEN"},
        "google_drive": {"status": "NOT_PROVEN"},
        "render": {"status": "NOT_PROVEN"}}}

@router.get("/supabase/health")
@router.get("/notion/pages")
@router.get("/drive/folders/{folder_id}/items")
@router.post("/integrations/notion/sync")
@router.post("/integrations/drive/evidence")
def unavailable(_: str = Depends(require_bearer_token)):
    raise HTTPException(501, "Integration not implemented")

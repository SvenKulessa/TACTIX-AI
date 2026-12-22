from unittest.mock import patch
from fastapi.testclient import TestClient
from backend.main import app

client = TestClient(app)

def test_health():
    assert client.get("/healthz").status_code == 200
    assert client.get("/readyz").status_code == 503
    assert client.get("/unknown").status_code == 404

def test_missing_token():
    assert client.get("/v1/notion/pages").status_code == 401

def test_denied(monkeypatch):
    monkeypatch.setenv("TACTIX_ALLOWED_UIDS", "owner")
    with patch("backend.tactix_integrations_router.firebase_app"), patch("backend.tactix_integrations_router.auth.verify_id_token", return_value={"uid":"other","tactix_access":True}):
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 403

def test_no_fake_success(monkeypatch):
    monkeypatch.setenv("TACTIX_ALLOWED_UIDS", "owner")
    with patch("backend.tactix_integrations_router.firebase_app"), patch("backend.tactix_integrations_router.auth.verify_id_token", return_value={"uid":"owner","tactix_access":True}) as verify:
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 501
        assert verify.call_args.kwargs["check_revoked"] is True

def test_invalid_token():
    from firebase_admin import auth
    with patch("backend.tactix_integrations_router.firebase_app"), patch("backend.tactix_integrations_router.auth.verify_id_token", side_effect=auth.InvalidIdTokenError("invalid")):
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer forged"}).status_code == 401

def test_missing_claim(monkeypatch):
    monkeypatch.setenv("TACTIX_ALLOWED_UIDS", "owner")
    with patch("backend.tactix_integrations_router.firebase_app"), patch("backend.tactix_integrations_router.auth.verify_id_token", return_value={"uid":"owner"}):
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 403

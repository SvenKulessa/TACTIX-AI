from unittest.mock import patch
import pytest
from fastapi.testclient import TestClient
from backend.main import app

client = TestClient(app)

@pytest.fixture(autouse=True)
def synthetic_auth_scope(monkeypatch):
    # Explicit synthetic test only; deployment remains disabled by default.
    monkeypatch.setenv("TACTIX_FIREBASE_AUTH_ENABLED", "true")
    monkeypatch.delenv("FIREBASE_AUTH_EMULATOR_HOST", raising=False)

def test_bootstrap_disables_provider_calls(monkeypatch):
    for flag in (None, "false", "TRUE", "1"):
        if flag is None:
            monkeypatch.delenv("TACTIX_FIREBASE_AUTH_ENABLED", raising=False)
        else:
            monkeypatch.setenv("TACTIX_FIREBASE_AUTH_ENABLED", flag)
        with patch("backend.tactix_integrations_router.firebase_app") as firebase, patch("backend.tactix_integrations_router.auth.verify_id_token") as verify:
            assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 503
            firebase.assert_not_called()
            verify.assert_not_called()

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

def test_forged_signature():
    import time
    import jwt
    from cryptography.hazmat.primitives.asymmetric import rsa
    from cryptography.hazmat.primitives import serialization
    from firebase_admin import credentials
    import firebase_admin
    from google.auth.credentials import AnonymousCredentials

    class TestCredential(credentials.Base):
        def get_credential(self):
            return AnonymousCredentials()

    trusted = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    attacker = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    now = int(time.time())
    token = jwt.encode({"iss":"https://securetoken.google.com/aifinancial-500208","aud":"aifinancial-500208","sub":"owner","iat":now,"exp":now+300,"auth_time":now,"tactix_access":True}, attacker, algorithm="RS256", headers={"kid":"test"})
    public = trusted.public_key().public_bytes(serialization.Encoding.PEM, serialization.PublicFormat.SubjectPublicKeyInfo).decode()
    app = firebase_admin.initialize_app(TestCredential(), {"projectId":"aifinancial-500208"}, name="signature-test")
    try:
        with patch("backend.tactix_integrations_router.firebase_app", return_value=app), patch("google.oauth2.id_token._fetch_certs", return_value={"test":public}):
            assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer "+token}).status_code == 401
    finally:
        firebase_admin.delete_app(app)


def test_emulator_configuration_denied(monkeypatch):
    monkeypatch.setenv("FIREBASE_AUTH_EMULATOR_HOST", "localhost:9099")
    monkeypatch.setenv("TACTIX_ALLOWED_UIDS", "owner")
    with patch("backend.tactix_integrations_router.auth.verify_id_token") as verify:
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 503
        verify.assert_not_called()


def test_empty_emulator_configuration_denied(monkeypatch):
    monkeypatch.setenv("FIREBASE_AUTH_EMULATOR_HOST", "")
    with patch("backend.tactix_integrations_router.auth.verify_id_token") as verify:
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 503
        verify.assert_not_called()


def test_empty_allowlist_denies_access(monkeypatch):
    monkeypatch.delenv("TACTIX_ALLOWED_UIDS", raising=False)
    with patch("backend.tactix_integrations_router.firebase_app"), patch("backend.tactix_integrations_router.auth.verify_id_token", return_value={"uid":"owner","tactix_access":True}):
        assert client.get("/v1/notion/pages", headers={"Authorization":"Bearer test"}).status_code == 403

# TACTIX AI — Android Pilot E03 (`FC-MOBILE_27`)

Natives **Kotlin + Jetpack Compose + Material 3** Football-Performance-Intelligence-Cockpit.

- **Repository (Source of Truth):** `SvenKulessa/TACTIX-AI` (öffentlich, `HTTP 200` verifiziert)
- **Render Service ID:** `srv-dcl4fqk0916s73comia0` (`https://fc-mobile-27.onrender.com` — Audit: `Timeout > 20s`)
- **Google Drive Folder ID (privat):** `1k6JbImsYcgnYzBwjhtdNlETbgbSk258b` (`HTTP 302` Login-Redirect = privat verifiziert; Server-OAuth `PENDING`)
- **Firebase Projekt:** `aifinancial-500208` (AI Logic + App Check + Google Sign-In + isolierte Firestore-DB konfiguriert)
- **Supabase (`AIFINANCIAL`):** bevorzugt für strukturierte SQL-/Analytics-Daten (`project_ref`: `DISCOVER_REQUIRED` / `NOT_PROVEN`)
- **Notion:** zentrales Wissensmanagement (`root_page_id`: `DISCOVER_REQUIRED` / `PENDING`)
- **CAPITAL-AI:** strikt getrennt · **Zusatzbudget:** `0 €`

## Neu in Phase E03 (`TACTIX_KNOWLEDGE_INTEGRATION_E03`)
- **Read-only Infrastruktur-Audit** (`docs/audit_e03.md`) inkl. Drive-Privatsphärenprüfung (`302 -> ServiceLogin`), GitHub-API-Abgleich & ehrlichen Blockern.
- **Firebase vs. Supabase Verantwortlichkeitsmatrix** (`docs/architecture_firebase_vs_supabase.md`) — kein teurer Dual-Write.
- **Erweitertes Wissenszentrum** (4 Tabs: `Status`, `Wissen`, `Handoffs`, `Architektur`) mit Kategorien (`Konzepte`, `ADRs`, `Training`, `Markt`, `Aufträge`), lokaler Room-v3-Persistenz & nachvollziehbaren Sync-Zuständen (`LOCAL_ONLY`, `SYNC_PENDING`, `SYNCED`, `AUTH_REQUIRED`, `BLOCKED`, `ERROR`).
- **Serverseitige Integrations-Referenz** (`backend/tactix_integrations_router.py` & `docs/openapi.yaml` `0.3.0-e03`) inkl. Android `IntegrationGatewayClient.kt` ohne Client-Secrets.
- **Strukturierte ATLAS ↔ Fachdomänen Handoffs** (`docs/atlas_handoffs_e03.json` + JSON-Copy direkt in der App).

## Build & Tests
```bash
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
```
Siehe `docs/work_packages_e03.md`, `docs/audit_e03.md` und `docs/work_packages_e02.md`.

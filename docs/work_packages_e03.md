# TACTIX AI — Phase E03 Arbeitsaufträge & Evidence (`TACTIX_KNOWLEDGE_INTEGRATION_E03`)

- **Projekt:** `FC-MOBILE_27` · **Repository:** `SvenKulessa/TACTIX-AI` · **Budget-Delta:** `0 €`
- **Verantwortlich:** `NEXUS`, `FORGE` · **Reviewer:** `SENTINEL` · **Advisors:** `AEGIS`, `PIXEL`

| Task-ID | Inhalt | Artefakte | Evidence / Ergebnis | Status |
| :--- | :--- | :--- | :--- | :--- |
| `E03-01` | Read-only Infrastruktur-Audit (GitHub, Render, Drive, Supabase, Notion, Firebase, Git) | `docs/audit_e03.md` | Live-HTTP-Checks: GitHub 200, Drive 302 (privat), Render 20s Timeout, kein `.git` | `DONE` |
| `E03-02` | Firebase vs. Supabase Überschneidung, Kosten & Verantwortlichkeitsmatrix | `docs/architecture_firebase_vs_supabase.md` | Supabase bevorzugt für SQL/Analytics; Firebase für AI Logic + App Check + Auth | `DONE` |
| `E03-03` | Serverseitige Schnittstellen-Spezifikation & Referenz-Router (Notion, Drive, Supabase) | `docs/openapi.yaml`, `backend/tactix_integrations_router.py` | Auth-Header, Ordner-Pinning `1k6JbIms...`, ehrliche `401`/`403`/`501`-Fehler | `DONE` |
| `E03-04` | Wissenszentrum erweitert (Konzepte, ADRs, Training, Markt, Aufträge) + Sync-Zustände | `DomainModels.kt`, `TactixDatabase.kt` (v3), `KnowledgeSettingsScreens.kt` | Lokale Room-Persistenz + `IntegrationGatewayClient` ohne Fake-Erfolg | `DONE` |
| `E03-05` | Strukturierte ATLAS ↔ Fachdomänen Handoffs (kopierbares JSON) | `docs/atlas_handoffs_e03.json`, `KnowledgeSettingsScreens.kt` | `automatic_chat_transport: NOT_PROVEN` ehrlich markiert | `DONE` |
| `E03-06` | Manifeste & Doku auf E03 aktualisiert | `config/project.yaml`, `config/TACTIX-AI-project.{yaml,json}`, `README.md` | Alle Befunde & Blocker synchronisiert | `DONE` |
| `E03-07` | Live-Supabase-Prüfung (`project_ref`), Notion R/W, Drive Auth R/W | `docs/audit_e03.md` | Credentials/`project_ref`/`root_page_id` fehlen im Container | `BLOCKED` |
| `E03-08` | Separater Git-Branch & Pull Request | `docs/audit_e03.md` | Kein `.git` & kein Write-Token im Container → über GitHub-Sync/Clone erstellen | `BLOCKED` |

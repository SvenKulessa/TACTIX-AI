# TACTIX AI — Phase E02 Arbeitsaufträge & Evidence (`TACTIX_INFRASTRUCTURE_E02`)

- **Projekt:** `FC-MOBILE_27` · **Repository:** `SvenKulessa/TACTIX-AI` · **Budget-Delta:** `0 €`
- **Verantwortlich:** `FORGE` · **Reviewer:** `SENTINEL` · **Advisors:** `AEGIS`, `NEXUS`, `PIXEL`

| Task-ID | Inhalt | Artefakte | Prüfung / Evidence | Status |
| :--- | :--- | :--- | :--- | :--- |
| `E02-01` | Configs & Doku auf `SvenKulessa/TACTIX-AI`, Render `srv-dcl4fqk0916s73comia0`, Drive `1k6JbImsYcgnYzBwjhtdNlETbgbSk258b` aktualisieren | `config/project.yaml`, `config/TACTIX-AI-project.yaml`, `config/TACTIX-AI-project.json`, `docs/blueprint.md`, `README.md` | Konsistenzprüfung + Unit-Test | `DONE` |
| `E02-02` | Echte Systemstatus-Verbindungsprüfungen (GitHub API, Render `/health`, Firebase SDK/AppCheck/Auth, ehrlich `NOT_PROVEN` für Supabase/Notion/Drive) | `SystemStatusChecker.kt`, `KnowledgeSettingsScreens.kt` | Echte HTTP-Probes mit Latenz in ms & Fehlertransparenz | `DONE` |
| `E02-03` | Sicherer Datenmodus-Wechsel (`DEMO` / `OFFLINE` / `LIVE`) | `DomainModels.kt`, `TactixViewModel.kt`, `DashboardScreen.kt`, `SquadScreens.kt`, `AnalyticsTrainingMarketScreens.kt` | Unit-Test Filterung + strikte Trennung Demo vs. Echt | `DONE` |
| `E02-04` | Interaktives taktisches Spielfeld (Slot-Auswahl, Pass-Korridore, Tausch zweier Spieler) | `TactixCharts.kt`, `SquadScreens.kt`, `TactixRepository.kt` | Tap-Swap aktualisiert Room-DB reaktiv | `DONE` |
| `E02-05` | Animierter KICK KI-Coach (Zustands-Radar-Ring + Kontext-Modus `DEMO`/`OFFLINE`/`LIVE`) | `CoachScreen.kt` | Compose-Animation + Multi-Turn-Streaming erhalten | `DONE` |
| `E02-06` | Strukturierte Datenübernahme aus Screenshots (`Schema.obj` JSON) & Gameplay-Videos | `KickAiService.kt`, `VisionMatchScreens.kt`, `TactixViewModel.kt` | Import speichert `IMPORTED`-Karte / Match-Entwurf in Room | `DONE` |
| `E02-07` | Analytics & Markt an aktiven Datenmodus binden (keine Fake-Charts im Offline-Modus) | `AnalyticsTrainingMarketScreens.kt` | Leere Zustände statt synthetischer Balken/Linien | `DONE` |
| `E02-08` | Serverseitige Notion- & Drive-Schnittstellen in OpenAPI vorbereiten | `docs/openapi.yaml` | `/v1/status`, `/v1/integrations/notion/sync`, `/v1/integrations/drive/evidence` | `DONE` |

## Offene externe Blocker (ehrlich markiert)
- `supabase.project_ref`: noch `null` (Owner-seitige Isolationsbestätigung offen).
- `notion.root_page_id`: noch `null` (Server-Token & Root-Page ausstehend).
- `render` Live-Health: wird in der App live per HTTP geprüft; Sandbox prüft nicht gegen Produktions-Secrets.
- `automatic_chat_transport` & `live_gameplay_coaching`: weiterhin `NOT_PROVEN`.

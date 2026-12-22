# TACTIX AI — Enterprise Blueprint, Security & E02 Status

- **Projekt:** `FC-MOBILE_27` · **Produkt:** `TACTIX AI` · **Phase:** `E02` · **Sprache:** `de-DE`
- **Repository (Source of Truth):** `SvenKulessa/TACTIX-AI`
- **Zusatzbudget:** `0 €` · **Trennung:** strikt isoliert von `CAPITAL-AI`

## Infrastruktur-Inventar (Ist-Stand E02)
| Dienst | Referenz / Ziel | Status | Hinweis |
| :--- | :--- | :--- | :--- |
| GitHub | `SvenKulessa/TACTIX-AI` | `PENDING` (Live-Probe in App) | Technical Source of Truth; prüfbar via GitHub REST API im Wissenszentrum |
| Render Backend | `srv-dcl4fqk0916s73comia0` (`https://fc-mobile-27.onrender.com`) | `OWNER_REPORTED / PENDING` | Live-Healthcheck `/health` direkt in der App ausführbar |
| Supabase (`AIFINANCIAL`) | `project_ref: null` (Isolation & RLS Pflicht) | `NOT_PROVEN` | Keine Keys im Client; Schema unter `docs/schema.sql` |
| Firebase AI Logic + App Check | `aifinancial-500208` | **VERIFIED** | Konfiguriert via `google-services.json`, kein API-Key im APK |
| Firebase Firestore (isoliert) | `ai-studio-android-tactixai-edba33e6-...` | **VERIFIED** | Owner-isolierte Rules + Google Sign-In (Credential Manager) |
| Google Drive | Folder ID `1k6JbImsYcgnYzBwjhtdNlETbgbSk258b` | `PENDING` | Private Gameplay-Videos & Evidence; nur serverseitige Upload-Links |
| Notion | `root_page_id: null` | `PENDING` | Wissens- & Konzeptverwaltung; serverseitiges OAuth vorbereitet |
| EA Account API | Offizielle API | `NOT_PROVEN` | Kein Passwort sammeln; manueller/Screenshot-Import aktiv |
| ChatGPT Cross-Chat | Automatischer Transport | `NOT_PROVEN` | Manuelle Handoff-Queue |
| Live-Gameplay-Coaching | Overlay / Echtzeit | `NOT_PROVEN` | Standard: Post-Match |

## Security Report (AEGIS)
- Keine API-Schlüssel im Frontend oder öffentlichen Repo (`.env.example` enthält keinen `GEMINI_API_KEY`).
- App Check (`configureAppCheck(this, intent)`) vor `setContent` in `MainActivity.onCreate()`.
- Firestore Zero-Trust-Regeln (`request.auth.uid == userId`, Schema-/Typ-/Size-/Timestamp-Checks, kein Anonymous Auth).
- Zero-Permission Android Photo Picker (`PickVisualMedia`) für Videos & Screenshots — keine breiten Speicher-Berechtigungen.
- Strikte Trennung der Datenmodi (`DEMO`, `OFFLINE`, `LIVE`) verhindert Vermischung synthetischer und echter Werte.

## Serverseitige Integration (Notion & Google Drive)
Alle autorisierten Schreibzugriffe auf **Notion** und **Google Drive (`1k6JbImsYcgnYzBwjhtdNlETbgbSk258b`)** laufen ausschließlich über das Render-Backend (`docs/openapi.yaml`: `/v1/integrations/notion/sync`, `/v1/integrations/drive/evidence`).

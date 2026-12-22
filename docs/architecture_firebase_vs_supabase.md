# Architektur-Entscheidung: Firebase vs. Supabase (FC-MOBILE_27 · E03)

- **Status:** `ADR-E03-01` (Verbindliche Trennung der Verantwortlichkeiten)
- **Zusatzbudget:** `0 €` (ausschließlich Free-Tier / bereits vorhandene Kontingente)
- **Isolation:** Strikt getrennt von `CAPITAL-AI`

## Funktionsvergleich & Überschneidungen

| Fähigkeit | Firebase (`aifinancial-500208`) | Supabase (`AIFINANCIAL`, `project_ref: null`) | Empfohlene Nutzung |
| :--- | :--- | :--- | :--- |
| **Strukturierte Spieler-, Karten-, Match- & Analytics-Daten** | Dokumentenorientiert (Firestore); komplexe Joins/Aggregationen umständlich und lese-intensiv. | **PostgreSQL + SQL + RLS** (Fremdschlüssel `player_identity → card_version`, Zeitreihen, BI-Aggregationen). | **Supabase (bevorzugt)**, sobald `project_ref` + Server-Endpoint verifiziert sind. |
| **KI / Gemini Multimodal & Image Gen** | **Firebase AI Logic + App Check** (kein Client-API-Key, direkt einsatzbereit). | Nicht enthalten. | **Firebase (verifiziert)**. |
| **Mobile Auth & Missbrauchsschutz** | **Google Sign-In via Credential Manager + App Check**. | Supabase Auth möglich (würde doppeltes Auth-System auf Mobile erzeugen). | **Firebase Auth (einheitlich)**; Backend prüft Firebase ID-Token. |
| **Offline-First auf Android** | Room SQLite lokal + Firestore Snapshot-Sync als Übergang. | PostgREST / FastAPI Sync mit lokalem Room-Cache. | **Room SQLite als primäre Offline-Quelle**; Cloud nur nach explizitem `LIVE`-Modus. |
| **Kostenrisiko (Free Tier)** | Firestore: 50k Reads / 20k Writes pro Tag; AI Logic projektgebunden. | Postgres Free: 500 MB DB, pausiert nach Inaktivität. | **Keine doppelten Schreibpfade**: kein Dual-Write von Spielerkarten in Firestore *und* Supabase. |

## Klare Verantwortlichkeitsmatrix

1. **Lokal (Gerät):** `Room SQLite` (`tactix_pilot_e01.db`, Schema v3) — sofort offline verfügbar, trennt `DEMO`, `MANUAL`, `IMPORTED`.
2. **Firebase (`aifinancial-500208`):**
   - Gemini Coaching & Bildanalyse (`Firebase AI Logic` + `App Check`)
   - Google Sign-In (`Credential Manager`)
   - Übergangs-Sync für schlanke persönliche Notizen (`squads`, `training_logs`, `match_notes`) in isolierter named Firestore-DB.
3. **Supabase (`DISCOVER_REQUIRED`, isoliertes TACTIX-Projekt):**
   - Zentrale relationale Datenbank für **strukturierte Spieler-Identitäten, Kartenversionen, Matches, Match-Events, Marktbeobachtungen und BI-Analytics** (SQL-Schema bereits unter `docs/schema.sql`, inkl. RLS).
   - Zugriff **nur** über Render-Backend oder explizit geprüften RLS-geschützten Kanal — **niemals** mit Service-Role-Key im Android-Client.
4. **Notion (`DISCOVER_REQUIRED`):**
   - Zentrales Wissens-, Konzept-, ADR- und Backlog-Management über serverseitiges `/v1/integrations/notion/sync` und `/v1/notion/pages`.
5. **Google Drive (`1k6JbImsYcgnYzBwjhtdNlETbgbSk258b`, privat verifiziert):**
   - Privater Speicher für Gameplay-Videos, Screenshots, Export-Reports und Test-Evidenz über serverseitiges `/v1/integrations/drive/evidence`.

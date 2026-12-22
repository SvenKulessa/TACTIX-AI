# TACTIX AI – Repository-Namenskonventionen

Stand: 2026-12-22

Diese Konvention betrifft ausschließlich Namen. Sie schafft keine Berechtigungen, zusätzlichen Gates oder Merge-/Deployment-Freigaben.

## Branches und Pull Requests

- Branch: `tactix-ai-<domain>/<zweck>-YYYYMMDD`
- PR-Titel: `[TACTIX-AI-<DOMAIN>] <präziser Titel>`
- Domain: aegis, forge, pixel, sentinel, pulse; im PR-Titel in Großbuchstaben.
- Zweck: kurzer ASCII-kebab-case, optional bestehende Task-/Issue-Kennung.
- Datum: Erstellungsdatum des Branches.
- Vor Neuanlage bestehende passende Branches und PRs prüfen und wiederverwenden.
- Bestehende Branches mit laufenden Checks nicht allein wegen der Namenskonvention umbenennen oder löschen. Historische Evidence bleibt unverändert.
- Main bleibt main. Spezialisten SCOUT, VISION, KICK, NEXUS und ATLAS verwenden die verantwortliche Domain des Auftrags.
- Beispiel: `tactix-ai-forge/backend-hardening-e03-rev2-20261222`, PR `[TACTIX-AI-FORGE] Backend-Authentifizierung und CI härten`.

## Ergänzende Empfehlungen

Commit-Nachrichten: Conventional Commits, z. B. `fix(forge): verify Firebase identity`. Task-IDs bleiben `TACTIX_<DOMAIN>_<AUFTRAG>_E<NN>`; vorhandene IDs werden nicht umgeschrieben.

Keine Übernahme von CAPITAL-AI-internen Governance-Regeln, Credentials, Infrastruktur oder privaten Referenzen.

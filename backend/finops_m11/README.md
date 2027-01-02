# M11_FINOPS_COST_GUARD_E17_6 · FC-MOBILE_27

FORGE · ATLAS · Entwicklungskandidat · 0 EUR Mehrkosten

Alle fünf KI-Funktionen werfen vor einem Providerzugriff eine Ausnahme. Offline-Funktionen bleiben im Quellcode unverändert. Android und installierte Altversionen wurden nicht getestet. Altversionen und externe Clients sind durch diesen Patch nicht gesperrt. Keine Freigabe zur Auslieferung.

## Grenzen

Die Semantik von ZERO_COST_API_THRESHOLD_POLICY@1 bleibt erhalten. Gemini ist gesperrt, automatische kostenpflichtige Eskalation ausgeschlossen. Der unabhängige Testpfad kennt nur synthetic-model und fixture-v1. Eine Einheit kostet fiktiv einen Mikro-Euro. Von nominell 5 EUR bleiben 1 EUR außerhalb der 4-EUR-Testgrenze. Kein Anbieterbudget wird gelesen oder verändert. Kein Produktionspreis ist zugelassen.

Guard benötigt genau eine gemeinsame lokale SQLite-Datei in einem privaten Verzeichnis und SQLite ab 3.37. initialize nur für neue Testdaten ausführen. BEGIN IMMEDIATE serialisiert Schreibzugriffe vor der Summenprüfung. Eine ID bindet Prozess, Modell, Menge und Preisversion. Der Auftrag enthält keine Inhalte. Wiederholung liefert einen Status ohne erneute Reservierung. Verlorene Antworten mit derselben ID nachschlagen. recover listet offene IDs ohne erneuten Versand. Offene Reservierungen bleiben über Monatsgrenzen erhalten. settle_fixture ist ausschließlich für vertrauenswürdige Testdaten und verbucht im UTC-Abschlussmonat. Bei Überschreitung bleibt die Aufnahme neuer Anfragen gesperrt. Keine automatische Entsperrung.

ProcessTools stellt lokale Handler für tools/list und tools/call bereit. Der Host wählt genau einen Prozess nach Autorisierung aus. Kein Netzwerkserver, keine Registrierung, kein Aufruf aus Android. Zuordnung in Reihenfolge der Android-Methoden

- streamChatTurn → chat
- generateQuickLowLatencyTip → quick_tip
- analyzeScreenshotMultimodal → screenshot
- extractPlayerFromScreenshot → player_extract
- generateTacticsVisual → tactics_visual

Tests im Modulverzeichnis mit Python unittest discovery ausführen. Sie benötigen weder API-Schlüssel noch Netzwerk. Für Produktion fehlen unter anderem authentisierte Prozessbindung, unabhängige Preis- und Belegprüfung, vollständige Providerabdeckung, externe Verbrauchsabstimmung und verteilte Transaktionstests. Vor einer späteren Freigabe muss der Server den Maximalverbrauch selbst ermitteln und die Reservierung an den vollständigen Auftrag binden. Keine Datenverbindung zu anderen Projekten.

## Rückfall

Vor Übernahme den isolierten Kandidaten verwerfen. Nach Übernahme nur den Testadapter entfernen und offene Reservierungen sichern. Die Android-Sperre bis zu einer separat geprüften Lösung beibehalten. Ein vollständiger Revert würde direkte Aufrufe wiederherstellen und ist ausschließlich zur isolierten Patchprüfung geeignet.

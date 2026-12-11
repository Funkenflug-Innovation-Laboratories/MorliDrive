# Morli Drive

| Eigenschaft | Wert |
|---|---|
| Projekt | Morli Drive von Funkenflug Innovation Labs |
| Version | 0.6.0, Versionscode 7 |
| Android | Mindestens 8.0 (API 26), Ziel-API 35 |
| Pakete | `at.mlautner.morlidrive` (Release), `at.mlautner.morlidrive.debug` (Debug) |
| Build | JDK 17, Gradle 8.9, AGP 8.7.3, SDK 35 |
| Daten | SQLite auf dem Gerät, JSON-Export über Einstellungen |

Morli Drive zeichnet Fahrten lokal auf. Der GPS-Vordergrunddienst läuft mit genauem Standort und setzt die Aufzeichnung beim Wechsel zu OsmAnd fort. Für den Offlinebetrieb GPS aktiv lassen. Die Live-Karte zeigt bei fehlender Verbindung vorhandene Kartencache-Daten und den GPS-Track. OsmAnd übernimmt die eigentliche Offline-Navigation und benötigt zuvor heruntergeladene Österreich-Karten.

Die Einführung erklärt beim ersten Start **Fahren**, **Tanken** und **Einstellungen**. Name und Kennzeichen lassen sich dabei erfassen und später im Fahrzeugprofil ändern. Das Cockpit zeigt beide Werte an. Tanken hat eigene Vollbildseiten für den Verlauf, manuelle Einträge und Paperless-Belege. Beide Serververbindungen werden zentral unter Einstellungen verwaltet.

Das Fahrzeug-Dashboard zeigt lokale Werte und erkannte Standard-PIDs eines gekoppelten ELM327-kompatiblen Bluetooth-Classic-Adapters. Die App verbindet sich bei externer Stromversorgung und aktivem Dienst. Schnellbuttons, Dashboard und Vollbild-Einstellung werden lokal gespeichert. Das Cockpit unterstützt Quer- und Hochformat. Vollbild blendet die Systemleisten aus. Der Kiosk-Schalter verwendet auf privaten Geräten die Android-App-Anheftung und unterstützt den Lock-Task-Modus auf bereits entsprechend verwalteten Geräten.

Paperless liefert OCR-Vorschläge für Tankbelege über HTTPS. Litermenge und Literpreis sind vor dem Speichern editierbar. Der Import prüft die Paperless-Dokument-ID in derselben SQLite-Transaktion. Doppelte Scans mit eigener ID und Duplikate über mehrere Geräte brauchen manuelle Kontrolle. Paperless-Token und Dawarich-Schlüssel werden getrennt mit Android Keystore verschlüsselt. Dawarich nimmt per manueller OwnTracks-Übertragung bis zu 100 lokale Punkte pro Aktion entgegen.

## Betrieb und offene Funktionen

- Standort-, Fahrzeug- und Tankdaten bleiben lokal, bis ein Export oder ein bewusst gestarteter Dawarich-Upload erfolgt. Für OpenStreetMap werden Kartenausschnitte über HTTPS geladen.
- Gefahr- und Radarpunkte sind lokale, ungeprüfte Markierungen und erscheinen bis sieben Tage nach Erfassung als Warnhinweis in der Nähe.
- Das Datenbankschema bleibt auf Version 1. Neue Einstellungen verwenden die vorhandene Konfigurationstabelle. Android-Backup ist deaktiviert. Ein JSON-Wiederimport und automatische geräteübergreifende Synchronisation fehlen.
- Für unbeaufsichtigten Kioskbetrieb fehlen Device-Owner-Verwaltung und automatischer Start nach einem Neustart. Die GPS-Aufzeichnung nach Geräte-Neustart durch Öffnen der App wieder starten.
- Aktueller Prüfstand und offene Geräte-/Schnittstellentests stehen in `TEST-RESULTS.txt`. Die Installations- und Build-Anleitungen liegen in `docs/`.

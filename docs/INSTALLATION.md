# Android installieren und aktualisieren

[Zur Startseite](../README.md) · [Alle Versionen](VERSIONEN.md)

## Die passende APK wählen

| Vorhandene App | Empfohlener Schritt |
| --- | --- |
| Spurfalke CAR 0.9.29 mit der Paketendung `.obdlab` | [CAR Test 0.9.30](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/releases/tag/v0.9.30) als Update installieren. |
| Spurfalke Motorcycle oder LKW | Bei [0.9.29](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/releases/tag/v0.9.29) die passende Edition wählen. 0.9.30 enthält ausschließlich CAR Test. |
| Eine Lab-App mit der Paketendung `.recovered` | Die Lab-CI-APKs 0.9.14 bis 0.9.28 sind unterschiedlich signiert. Zum Ausprobieren ein getrenntes Testgerät oder einen Emulator verwenden. |
| Morli Drive mit der Paketkennung `at.mlautner.morlidrive` | Die letzte reguläre Version ist [0.7.0](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/releases/tag/v0.7.0). Zum Aktualisieren müssen die Signaturen zusammenpassen. |

Die Vorschau **0.9.28 Test Lab** mit der Paketendung `.preview` hat eigene App-Daten. Für die spätere Übernahme zu Spurfalke CAR 1.x ist die CAR-Testreihe mit `.obdlab` erforderlich.

## Download prüfen

1. Im Release unter **Assets** die APK und die zugehörige Datei `SHA256SUMS.txt` oder `.sha256` herunterladen.
2. Unter Windows im Downloadordner die Prüfsumme zum Beispiel mit `Get-FileHash .\Spurfalke-CAR-0.9.30.apk -Algorithm SHA256` ermitteln. Die Zeichenfolge muss mit dem Eintrag für genau diese Datei übereinstimmen.
3. Die APK auf dem Android-Gerät öffnen. Verlangt Android eine Freigabe zur Installation aus dieser Quelle, die Berechtigung nach der Installation wieder ausschalten.

**Bei einem Signaturkonflikt** die bestehende App behalten. Eine Deinstallation kann Fahrzeuge, Tankdaten und Fahrten löschen. Für ein Update müssen Paketkennung und Signatur übereinstimmen und der Versionscode darf nicht sinken.

## Daten übernehmen

Der [Wechsel von CAR Test zu Spurfalke 1.x](../README.md#daten-von-car-test-zu-spurfalke-1x-übertragen) erfordert Android 9 oder neuer. Beide Apps bleiben installiert, bis du die übernommenen Daten geprüft hast.

[Historische Anleitung für Morli Drive 0.6.0](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/blob/v0.9.30/docs/INSTALLATION.md)

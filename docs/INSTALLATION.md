# Morli Drive installieren

1. Öffne am Tablet **Einstellungen → Geräteinformationen → Softwareinformationen**. Morli Drive benötigt Android 8.0 oder neuer. Samsung bietet für das Galaxy Tab A 10.1 (2016), Modell SM-T580, Android 8.1 an. Das Galaxy Tab A 7.0 (2016), Modell SM-T280, verwendet laut Samsung Android 5.1.1. Prüfe Modellnummer und installierte Version auf deinem Gerät.
2. Lade die signierte `MorliDrive-v0.5.0-release.apk` aus dem privaten GitHub Release. Öffne sie am Tablet und erlaube der verwendeten App bei Bedarf die Installation unbekannter Apps.
3. Öffne Morli Drive und erteile **genauen Standort**. Aktiviere GPS. Ab Android 13 kannst du unter **Setup** die Berechtigung für die GPS-Benachrichtigung erteilen.
4. Kalibriere unter **Setup** den GPS-Kilometerstand am Fahrzeug. Für OBD-II kopple den Bluetooth-Classic-SPP-Adapter in Android und wähle ihn in Morli Drive aus. Ab Android 12 ist dafür **Geräte in der Nähe** erforderlich. Morli Drive fragt den Adapter bei aktivem GPS-Dienst und externer Stromversorgung ab.
5. Installiere eine für dein Gerät passende OsmAnd-Version. Lade die Standardkarten für alle neun österreichischen Bundesländer und die deutsche Sprachführung im WLAN herunter. Prüfe eine Route quer durch Österreich im Flugmodus. Die Navi-Schaltfläche startet OsmAnd.
6. **Setup → Vollbild umschalten** speichert deine Anzeigeeinstellung. Mit **Kiosk / App anheften oder lösen** verwendest du zusätzlich die Android-App-Anheftung. Aktiviere sie bei Bedarf in den Android-Sicherheitseinstellungen und bestätige den Android-Dialog. Löse die Anheftung vor dem Wechsel zu OsmAnd.

## Ein Update installieren

Installiere die neue Release-APK über die vorhandene App. Das Paket `at.mlautner.morlidrive`, das Signaturzertifikat und ein nicht sinkender Versionscode sind Voraussetzung. Exportiere zuvor das Fahrtenbuch über **Setup → Daten als JSON exportieren**. Der Export enthält Fahrten, Standortpunkte, Tankdaten und Markierungen. Eine Importfunktion fehlt. Bewahre ihn entsprechend privat auf.

Bei einer Meldung über inkompatible Signaturen zuerst die vorhandene APK-Signatur prüfen. Eine Deinstallation entfernt die lokalen App-Daten. Die Debug-APK verwendet das separate Paket `at.mlautner.morlidrive.debug` und hat eigene App-Daten. Für ein produktives Gerät verwende die Release-APK.

Mit ADB kann die Installation und Aktualisierung mit `adb install -r MorliDrive-v0.5.0-release.apk` erfolgen.

- [Samsung SM-T580 – Software-Updates](https://doc.samsungmobile.com/SM-T580/012296200428/wel.html)
- [Samsung SM-T280 – Software-Updates](https://doc.samsungmobile.com/SM-T280/000054170406/eng.html)

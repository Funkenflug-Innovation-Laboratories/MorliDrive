# Spurfalke 0.9.30 · Übergang zur eigenständigen App

Der letzte Android-Testbuild heißt Spurfalke CAR Test. Er aktualisiert das Paket mit der Endung .obdlab und übernimmt dessen Schlüssel im Android Keystore. Die eigenständige App beginnt bei [Spurfalke 1.0.0](https://github.com/Funkenflug-Innovation-Laboratories/Spurfalke). Sie hat eine eigene Paketkennung und Signatur.

Zum Umziehen im Stand die Test-App öffnen und unter **Einstellungen → Daten und Hilfe → Wechsel zu Spurfalke 1.0** die Freigabe bestätigen. Innerhalb von zehn Minuten im Einrichtungsbildschirm der neuen CAR-App **Testdaten übernehmen** wählen. Die Übertragung benötigt Android 9 oder neuer und die beiden passenden Signaturen. Das Original bleibt erhalten. Der Import ist nur in eine leere CAR-App möglich. Die alte Aufzeichnung bleibt danach gestoppt.

Neu sind die durchsuchbaren Einstellungsgruppen, die Anzeige verschlüsselter Zugänge über das Auge, die automatische FIN-Abfrage bei OBD-Verbindung, der kleine VW-Modellkatalog und der zentrierte Kartenzoom. Die zweite BRouter-Suche berücksichtigt die Entfernung zum Ziel bei der Sortierung. Die Referenzmessungen stehen im neuen Projekt.

## Vorheriger Stand 0.9.29

## Bedienung und Navigation

- **Einstellungen → Bedienung nur im Stand** ist ab Werk aus. Mit dem Schalter begrenzt eine erkannte Bewegung die Bedienung. Frisches OBD-Tempo hat Vorrang vor GPS. Eine laufende Aufzeichnung allein sperrt die Menüs auch bei aktivierter Option nicht. Beim Fahrzeugwechsel wird die alte Fahrt geschlossen. Eingaben unterwegs einer mitfahrenden Person überlassen.
- Das Tempolimit steht in der Kartenansicht, im Cockpit und in den Live-Sensoren. Ohne aktive Route nutzt die App einen österreichischen Offline-Index der ausdrücklich eingetragenen Geschwindigkeiten. Ein Strich bedeutet, dass die Zuordnung fehlt oder unsicher ist. Das Schild zeigt eine Kartenangabe. Beschilderung, zeitabhängige Limits, Fahrzeugklasse und aktuelle Sperren vor Ort beachten.
- Die Hauptroute lässt sich starten, während die App die kürzere Alternative berechnet. Blau mit dunkelblauem Rand kennzeichnet die Hauptroute, Violett die Alternative. Die gefahrene Strecke verschwindet. Die GPS-Spur ohne Zielführung kann unter **Navigation und Sprachansagen** separat eingeschaltet werden.
- Nach zwei abweichenden GPS-Messungen versucht Spurfalke eine neue Route. Die Schwelle berücksichtigt die GPS-Genauigkeit. Für dasselbe Ziel ohne offene Stopps kann BRouter den Rest der Strecke wiederverwenden. Ziel, Meidepunkte und Profil müssen dazu passen. Der Fahrdienst betreut die aktive Route auch auf anderen Seiten.
- Für die B70 bei **Am Vorum in Voitsberg** prüft die App lokal, ob die kurze Rampe in die östliche Fahrtrichtung führt. In diesem Fall berechnet sie die Route mit gesperrtem Rampenzugang erneut. Der Test für den westlichen Anfahrtsweg verlangt die zweite Ausfahrt am Kreisverkehr und die Brücke. Die Korrektur betrifft diese Anschlussstelle. Weitere fehlerhafte oder fehlende Abbiegeverbote in den Kartendaten bleiben möglich.
- Bei GPS-Ausfall erscheint nach drei Sekunden eine als geschätzt gekennzeichnete Position entlang der Route. Frisches OBD-Tempo einschließlich 0 hat Vorrang. Andernfalls gilt das letzte Tempo, begrenzt durch ein bekanntes Kartenlimit. Außerhalb kartierter Tunnel endet die Schätzung spätestens nach 90 Sekunden mit OBD oder 45 Sekunden ohne OBD. Bei einem erkannten Tunnel reicht das Zeitfenster bis zum Ausgang, maximal 15 Minuten mit OBD oder 10 Minuten ohne OBD. Die Anzeige hält vor dem nächsten Manöver, Zwischenziel oder Ziel. Erst nach GPS-Rückkehr werden Abbiegungen bestätigt. Das Fahrtenbuch und die Synchronisierung erhalten nur echte GPS-Punkte.
- Unter **Einstellungen → Navigation und Sprachansagen → Testansage abspielen** lässt sich die deutsche Offline-Stimme prüfen. Bei fehlender Stimme in den Android-Einstellungen ein deutsches Sprachpaket installieren. Abbiegungen und Ausfahrten bleiben bei ausgeblendeten Bedienelementen sichtbar. Bei schnellen Fahrten oder zugeordneten Ausfahrten gibt es eine Vorankündigung bis zu 1,5 km vorher.
- Mit aktiver Zielführung startet die Aufzeichnung beim nächsten gültigen GPS-Punkt und übersteht längeren Stillstand. Ankunft oder Abbruch geben die automatische Fahrterkennung wieder frei. Das manuelle Stoppen des GPS-Dienstes beendet die Aufzeichnung.

## Drei getrennte Test-Apps

| App | Build-Parameter | Paketkennung | Umfang |
| --- | --- | --- | --- |
| Spurfalke CAR | `-Pedition=CAR` | `at.mlautner.morlidrive.obdlab` | GPS, Fahrzeugprofile und OBD |
| Spurfalke Motorcycle | `-Pedition=Motorcycle` | `at.mlautner.morlidrive.motorcycle` | GPS, Tankbuch, keine OBD-Menüs und keine Bluetooth-Berechtigung |
| Spurfalke LKW | `-Pedition=LKW` | `at.mlautner.morlidrive.lkw` | Testversion mit GPS und Standard-OBD |

Alle Varianten nutzen derzeit das Pkw-Straßenprofil. **LKW prüft keine Lkw-Verbote, Höhen, Breiten, Achslasten, Gewichtsgrenzen oder fahrzeugspezifischen Tempolimits.** Für Motorcycle gibt es ebenfalls noch kein eigenes Routingprofil. Jede Installation hat eigene Daten und Offline-Karten. Nur eine Variante gleichzeitig mit dem OBD-Adapter verbinden.

Die österreichischen Zusatzdaten stammen aus [OpenStreetMap](https://www.openstreetmap.org/copyright) über [Geofabrik](https://download.geofabrik.de/europe/austria.html) unter ODbL. Mit Installationen von Python und osmium erzeugt `python tools/limits.py austria.osm.pbf app/src/main/assets/austria.limits` den separaten Tempoindex. Stand des enthaltenen Index ist der 22. Dezember 2026. Nur benachbarte Kacheln werden im Hintergrund entpackt.

## Tanken und Live-Sensoren

- **Tanken** öffnet das Tankbuch direkt. Eine laufende Aufzeichnung, GPS-Drift oder fehlender Empfang verhindern den Eintrag nicht. Während der Fahrt die Eingabe einer mitfahrenden Person überlassen. Die Fahrterkennung läuft weiter.
- **Tank % einstellen** im Cockpit oder die Tankkachel unter **Fahrzeug → Live-Sensoren** öffnet den Füllstand. Ein aktueller OBD-Prozentwert hat Vorrang. Ein eigener Prozentwert ohne Verbrauch oder Tankgröße erscheint als „manuell“. Er ändert sich während der Fahrt nicht. Mit Tankgröße und Durchschnittsverbrauch oder einem passenden Tankbuchschnitt berechnet die App einen Schätzwert (≈). Bei fehlenden Daten bleibt der Wert offen.
- Eine Volltankung ohne Kilometerstand kann zwischen zwei Fahrten als Startwert dienen. Wenn der Eintrag erst später erfolgt, unter **Tanken → Tankstand → Tageszähler seit Volltanken** die bereits gefahrenen Kilometer eintragen. Dazu sind Tankgröße und Durchschnittsverbrauch für die Restberechnung nötig. Die App rechnet nur ab dem letzten Startwert. Nachträglich eingetragene Teilbetankungen vor diesem Startwert sind im Tageszähler nicht berücksichtigt. Das Fahrtenbuch und der kalibrierte Gesamtzähler bleiben unverändert.
- **Fahrzeug → Live-Sensoren** zeigt zuerst Tank, Motoröltemperatur, Verbrauch in l/h und l/min. Die drei Standardabfragen 01 2F, 01 5C und 01 5E laufen auch bei unvollständiger Sensorliste. Nach einer fehlenden Antwort versucht es die App nach 30 Sekunden erneut. Ein hängender optionaler Befehl wird beim Wiederverbinden übersprungen.
- Wenn der Motor keine l/h liefert, kann die App für erkanntes Benzin oder Diesel den Kraftstoffmassenstrom oder zeitlich passende Messwerte für Luftmasse und Breitband-Lambda nutzen. Solche Werte tragen ein ≈. Die App rechnet l/h durch 60 in l/min um. Ohne geeignete Quelle bleibt die Anzeige leer. Weder Kühlmitteltemperatur noch Motorlast ersetzen fehlende Sensoren.
- Der Katalog enthält 88 auswertbare Standardwerte. Die Liste richtet sich nach dem Fahrzeug. Die Rohdaten der gemeldeten Modus-01-Abfragen stehen darunter in Hexadezimalform. Die Funktion sendet keine Schreibbefehle und fragt keine herstellerspezifischen Steuergeräte ab.
- Die Kurven für die letzten 60 Sekunden laufen im Fahrdienst auch bei geschlossener Sensoransicht und im Stand. Unter **Sensoren und Fahrzeug** lassen sich die zusätzlichen Abfragen und die Speicherung zu GPS-Punkten getrennt steuern. Die dauerhafte Fahrtenbuchaufzeichnung bleibt an aufgezeichnete Fahrten mit gültigen GPS-Punkten gebunden. Die Messwertspalten enthalten empfangene Werte, keine geschätzten Verbräuche oder manuellen Prozentwerte.
- Beide Kartendarstellungen folgen der Spur aus dem Fahrdienst. Sie berücksichtigen beim Wiederöffnen die zuletzt aufgezeichneten Punkte der aktuellen Fahrt (bis zu 3.000). Bei GPS-Lücken über fünf Sekunden oder unplausiblen Sprüngen beginnt ein neuer Linienabschnitt.

## Testinstallation

Mit `gradle --offline -Pedition=CAR :app:hostTests :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` entsteht die CAR-Testversion. Für die beiden anderen Apps den Parameter aus der Tabelle verwenden und jeweils `:app:assembleDebug` aufrufen. Vor dem nächsten Build die Datei `app/build/outputs/apk/debug/app-debug.apk` unter dem jeweiligen App-Namen sichern. Der ältere Parameter `-PobdLab` wählt ebenfalls CAR. Ein direktes Update der bisherigen Test-Lab-App benötigt `-PparallelLab` und den ursprünglichen Signaturschlüssel.

Die Apps werden getrennt installiert. Fahrten, Fahrzeugdaten, Verbindungen und persönliche Zugangsdaten sind in den APKs nicht enthalten. Die Tests für die Offline-Route verwenden `MORLI_TEST_ROUTER` mit dem Verzeichnis der RD5-Daten und den beiden Profil-Dateien aus den Assets. `MORLI_TEST_AUSTRIA` und `MORLI_TEST_POI` verweisen auf die Mapsforge-Karte und die POI-Datei.

Die Testklasse `LiveSensorsTest` prüft auch den Ansichtswechsel. Ohne Umgebungsvariable nutzt der Test eine synthetische Kurve. Über `SPURFALKE_OBD_REPLAY` lässt sich eine lokale Textdatei mit 61 Messungen im Sekundentakt auswählen. Pro Zeile stehen Millisekunden ab Start, relative Breite und Länge in Grad, GPS-Tempo, Drehzahl, Kühlmitteltemperatur, OBD-Tempo und Luftmasse, durch Leerzeichen getrennt.

Die Berechnungen verwenden die [Standard-PIDs für Modus 01](https://floatingecu.com/reference/obd-pids) und die [Verbrauchsformel von enviroCar](https://blog.52north.org/2020/07/02/fuel-consumption-models-in-envirocar/) mit 745 g/l und 14,7 für Benzin sowie 832 g/l und 14,5 für Diesel. Kraftstoffgemisch und tatsächliche Dichte können abweichen.

## Archiv · Spurfalke 0.9.28 Lab

## Pausen in die Ankunftszeit einplanen

Im Stand unter **Navi → Ziel → Zwischenstopp hinzufügen** nach der Ortswahl die Pause in ganzen Minuten eintragen und **Speichern** wählen. Die Tasten 0, 15, 30 und 60 füllen das Feld aus. Eigene Werte von 0 bis 1440 sind möglich. Null bedeutet Durchfahrt ohne Pause.

- **Navi → Ziel → Stopps und Sperren** öffnet die Liste. Auf einen Stopp tippen, Pause ändern oder den Stopp entfernen. Beim Sortieren und Verschieben bleibt die Dauer dem Ort zugeordnet.
- Im Routenvergleich **Ziehen** aktivieren und einen vorhandenen Stopp antippen, um die Pause zu bearbeiten. Ein durch Ziehen der Linie neu angelegter Stopp beginnt mit 0 Minuten. Erneut **Ziehen** wählen und seine Nummer antippen, um die Pausenzeit einzutragen.
- Beide Routenvorschläge zeigen die Gesamtdauer einschließlich aller geplanten Pausen. Bei 2 Stunden reiner Fahrzeit und Stopps mit 15 und 30 Minuten ergibt das 2 Stunden 45 Minuten. Die gefahrene Strecke und die Fahrtenbuchzeiten werden dadurch nicht verändert.
- Bei der Navigation zählt die Ankunftszeit die Pausen der noch offenen Stopps und den Rest der laufenden Pause. Die bestehende GPS-Erkennung am Zwischenziel startet die Pause. Bei mehr als 65 m Entfernung vom erkannten Ankunftsort entfällt die ungenutzte Zeit mit dem nächsten ausreichend genauen GPS-Punkt. Eine längere Pause verschiebt die Ankunft entsprechend. Die Routenwiedergabe überspringt Wartezeiten an erreichten Stopps.

Dauer und laufende Pause werden mit der aktiven Route auf dem Gerät gespeichert. Routen aus älteren Versionen bleiben lesbar und haben zunächst 0 Minuten Pause.

## Archiv · Spurfalke 0.9.27 Lab

## Route auf der Karte ändern

1. Im Stand **Navi → Ziel** öffnen, Endziel wählen und **Routen vergleichen** aufrufen. Bei langen Strecken vor dem Bearbeiten zum gewünschten Abschnitt zoomen.
2. **Ziehen** antippen. Eine farbige Linie greifen und auf der gewünschten Straße loslassen. Die App fügt den Zwischenstopp im gegriffenen Streckenabschnitt ein. Maximal zwölf Stopps sind möglich.
3. Zum Verschieben erneut **Ziehen** wählen und die Stoppmarkierung versetzen. Antippen der Markierung im Bearbeitungsmodus öffnet die Rückfrage zum Entfernen. **Fertig** verlässt den Bearbeitungsmodus. Nach einer erfolgreichen Neuberechnung erscheint wieder der Vergleich. Eine fehlgeschlagene Änderung lässt den vorherigen Vorschlag bestehen.
4. Zum Start die gewünschte Routenkarte mit Zeit und Strecke antippen. **Zurück** beendet den Vergleich. Alternativ vor dem Endziel Orte über **Zwischenstopp hinzufügen** einplanen und unter **Ziel → Stopps und Sperren → Sortieren** durch langes Drücken und Ziehen anordnen.

Zwischenstopps sind Wegpunkte ohne hinterlegte Pausenzeit. Das Autorouting sucht befahrbare Straßen in der Nähe. Bei großem Kartenausschnitt vor dem Losfahren prüfen, ob der Vorschlag die richtige Straßenseite und Zufahrt trifft.

## Grenzüberschreitendes Offline-Routing

Mapsforge kombiniert überlappende Länderdateien mit DEDUPLICATE. Für Österreich, Slowenien und Kroatien sind auf den beiden Testgeräten je drei Karten und Suchdateien sowie E5_N45, E10_N45, E15_N45, E10_N40 und E15_N40 als BRouter-Segmente installiert. Die Daten stammen aus dem Kartenmanager-Katalog von Mapsforge und BRouter und sind separate Downloads.

Am 26.12.2026 berechneten beide Testinstallationen mit lokalen Dateien Graz–Maribor–Zagreb über einen Stopp in Maribor (183,2 km), Ljubljana–Split (451,0 km) und Graz–Salzburg (277,9 km). Verschieben des Stopps nach Celje ergab jeweils 232,4 km für den ersten Vorschlag. Die Werte hängen von den Testkoordinaten, dem Profil und den Kartendaten ab. Die Prüfung deckt keine echte Grenzfahrt, Verkehrslage oder aktuelle Sperren ab.

Die Tests BorderRouteTest und RouteDragTest prüfen die Beispielstrecken, Segmentauswahl und Reihenfolge. Für die Routingtests MORLI_TEST_ROUTER auf das lokale Verzeichnis mit car-vario.brf, lookups.dat und den genannten Routingdateien setzen.

## Archiv · Spurfalke 0.9.26 Lab

Die Kartenverschiebung folgt dem Displaytakt ohne das bisherige Mindestintervall von 16 ms. Die Drehung nutzt die Zeitstempel von Androids Choreographer und klingt in kleineren Winkelschritten aus. GPS-Filter, Zoom und die konfigurierten Animationszeiten bleiben erhalten. Die tatsächlich erreichte Bildrate hängt von Gerät, Displaymodus und Systemlast ab.

Unter **Einstellungen → Karte und Offline-Daten → Kartenansicht und Ausrichtung → Kompass & Gyroskop** kann die Fahrzeughalterung kalibriert werden. Handy im Stand fest montieren und **Jetzt geradeaus · 0°** antippen. Die App prüft die Ruhelage und speichert die Einbaulage auf diesem Gerät. Bei offener Karte wird die relative Richtung ab 8 km/h mit einem frischen, ausreichend genauen GPS-Kurs abgeglichen. Bis dahin bleibt die Kartenrichtung GPS-geführt. Nach dem Umsetzen erneut nullsetzen. Alternativ „Über Geradeausfahrt kalibrieren“ im Stand starten und bei offener Karte mindestens vier Sekunden geradeaus mit mindestens 15 km/h und gutem GPS-Empfang fahren.

## Archiv · Spurfalke 0.9.24 Lab

Das Cockpit aktualisiert Texte, Straßennamen und die Einstellung für das Wachhalten des Displays nur bei Änderungen. Hinweise zu Markierungen und Wartung werden vor der Anzeige zusammen ausgewertet. Das vermeidet wiederholte Layoutberechnungen während der Kartendrehung. Kartenfilter, Animationszeiten und Fahrterkennung bleiben unverändert.

## Archiv · Spurfalke 0.9.23 Lab

Die Karte folgt Kurven schneller, wenn die Verschiebung zwischen zwei GPS-Positionen die gemeldete Kursänderung bestätigt. Bei 8 bis 65 Grad Richtungsänderung übernimmt der Filter dann 95 Prozent des Winkelunterschieds. Voraussetzungen sind mindestens 10 km/h, höchstens zwei Sekunden Abstand und eine Bewegung, die mindestens vier Meter und mindestens die angegebene GPS-Genauigkeit erreicht. Bei unsicherem Empfang, kleinen Schwankungen und großen Richtungswechseln bleibt die bisherige Filterung erhalten. Die eingestellten Animationszeiten bleiben gleich.

## Archiv · Spurfalke 0.9.22 Lab

Die verschlüsselte Sicherung liest SQLite-REAL-Werte direkt als Double und übernimmt sie mit voller Genauigkeit. Bestehende Sicherungen bleiben lesbar. Bereits gerundete Werte lassen sich aus einem alten Archiv allein nicht rekonstruieren.

Nach Fahrtende erhält der NAS-Auftrag drei Sekunden Vorlauf. Android bestimmt den tatsächlichen Start. Bei E/A-Fehlern versucht die App die Übertragung nach zwei und vier Sekunden erneut. Sie verwendet dieselben verschlüsselten Daten und denselben Dateinamen. Eine bereits umbenannte Zieldatei wird nach einem Verbindungsabbruch erneut geprüft. Bei Anmeldefehlern gibt es keine automatischen Sofortversuche. Die Statusanzeige nennt die Versuchsnummer und bei Fehlern den betroffenen Schritt. Für spätere Wiederholungen bleibt der Android-Auftrag bestehen.

## Archiv · Spurfalke 0.9.21 Lab

Unter **Einstellungen → Fahrkomfort und virtueller Tank** lassen sich die Assistenzfunktionen anpassen.

* Auf einer aktiven Vektorkartenroute überbrückt die Karte GPS-Lücken in kartierten Tunneln bei frischem OBD-Tempo ab drei Sekunden für bis zu 90 Sekunden. Die kalibrierte Halterung unterstützt die Pfeilrichtung bei plausiblen Sensorwerten. Nur die Anzeige wird geschätzt. Bei fehlendem Tempo, am Tunnelende oder vor der nächsten Abzweigung endet die Schätzung.
* Tankgröße und Verbrauch in l/100 km pro Fahrzeug eintragen oder den Volltankdurchschnitt nutzen. Als Ausgangspunkt dienen der manuell eingegebene aktuelle Prozentwert oder ein Volltankeintrag mit kalibriertem Kilometerstand. Teilbetankungen im Tankbuch erfassen. Die Schätzung (≈) nutzt die aufgezeichnete Strecke. Fehlende Strecken, Standverbrauch und abweichender Verbrauch verursachen Differenzen. Ein echter OBD-Messwert hat Vorrang.
* Kühlmittel und optional Öl erscheinen oben, im Hochformat steht W für Wasser. Die Warmfahranzeige orientiert sich am Öl, ersatzweise am Kühlmittel. Die Temperaturangaben gelten nur für den jeweils angezeigten Sensor.
* Einbrennschutz verschiebt das Cockpit jede Minute um einen Pixel pro Achse, maximal zwei Pixel vom Ausgangspunkt. Kiosk-Standby blendet nach erkanntem Drehzahlabfall auf null oder Trennen der Stromversorgung nach 90 Sekunden bestätigtem Stand außerhalb einer Fahrt Schwarz ein. Antippen, Bewegung, Motordrehzahl oder Ladestart beenden die Blende. Android kann den Bildschirm unabhängig sperren.
* **Automatische NAS-Sicherung** im Heim-WLAN einmalig mit privater IP/Freigabe/Ordner, eigenem NAS-Benutzer und separatem Sicherungspasswort einrichten. Standortberechtigung und Standortdienst für die WLAN-Erkennung erforderlich. Zugangsdaten sind über den Android-Schlüsselspeicher geschützt. Die App plant beim Einrichten und nach Fahrtende einen Hintergrundauftrag ein. Android bestimmt den Ausführungszeitpunkt. Bei gleichem WLAN-Namen ohne VPN wird eine verschlüsselte .mdbak-Datei über signiertes SMB2 geschrieben, zurückgelesen und bei Übereinstimmung umbenannt. Nur in vertrauenswürdigen WLANs verwenden. Ein gleichnamiges Netz ist keine eindeutige Netzidentifikation. Der Ordner muss existieren. Ältere Dateien und abgebrochene .part-Dateien bleiben erhalten. Status im NAS-Menü prüfen. Wiederherstellung über die bisherige Sicherungsfunktion. Karten und Einstellungen sind separat zu sichern.

## Archiv · Spurfalke 0.9.20 Lab

Im Querformat ist die rechte Spalte auf ein Sechstel der Fensterbreite begrenzt (130 bis 178 dp). Der Doppeltacho behält die Zifferngröße von 0.9.19 bei. Die Karte nutzt den frei gewordenen Platz. Im Hochformat bleibt die bisherige Darstellung erhalten.

## Archiv · Spurfalke 0.9.19 Lab

Im Querformat zeigt der Doppeltacho GPS und OBD untereinander. Darunter stehen die beiden gewählten Fahrwerte, standardmäßig Fahrtstrecke und Fahrzeit. Die rechte Spalte nimmt ein Fünftel der Fensterbreite ein, mindestens 152 und höchstens 212 dp. Die Reihenfolge im Hochformat und die gewählten Fahrzeugdaten bleiben erhalten.

## Archiv · Spurfalke 0.9.18 Lab

Im Querformat erhält die Karte ab 780 dp Fensterbreite zwei Drittel der verfügbaren Breite. In schmaleren Fenstern sind es rund 64 %. GPS, OBD und die beiden Fahrwerte bleiben nebeneinander sichtbar. Das Hochformat bleibt unverändert.

## Archiv · Spurfalke 0.9.17 Lab

Im Querformat teilen sich Schnellaktionen und Hauptnavigation eine Zeile. Die Symbole sind 17 dp groß, die Tasten bleiben mindestens 48 dp hoch. Die Schnellaktionen lassen sich bei geringer Bildschirmbreite seitlich verschieben. Fahren, Tanken und Einstellungen bleiben rechts erreichbar. Das Hochformat verwendet die bisherigen zwei Reihen.

Die Cockpit-Tests prüfen 360 × 760, 640 × 320, 800 × 360 und 914 × 411 dp sowie den Wechsel zwischen Einstellungen und Fahransicht. Die zwölf Kurvenfahrten und ihre Prüfungen sind weiterhin Teil der Tests.

## Archiv · Spurfalke 0.9.16 Lab

Die Kursberechnung und die Kameraführung prüfen Positionssprünge mit denselben Distanzgrenzen. Bei durchgehenden, plausiblen Drehbewegungen darf die kalibrierte Halterung eine kurze Abweichung vom GPS-Kurs überbrücken. Beim automatischen Zoomen bleibt der aktuelle Kartenmittelpunkt erhalten, bevor die Kamera der Fahrt weiter folgt. Details enthält der [Vergleich der zwölf Fahrten](docs/Kreisverkehr-0.9.16.md).

Unter der Uhr und im Vollbild unter dem Tempo stehen der Akkustand des Handys und beim Laden ein Blitz. Ein volles Akkusymbol bedeutet vollständig geladen. Bei aktiver OBD-Geschwindigkeit glättet die App die Anzeige in kurzen Schritten. Der Doppeltacho behält getrennte GPS- und OBD-Werte. Einzelanzeige und Karten-Vollbild verwenden bei aktuellem OBD-Tempo den Fahrzeugwert, nach drei Sekunden ohne Messung wieder GPS. Aufzeichnung, Fahrtstart und Kilometerstand verwenden unveränderte Messwerte.

Den Tankfüllstand kann man unter „Cockpit gestalten“ wählen. Fehlt der Standardwert 01 2F in der Liste des Fahrzeugs, prüft die App ihn einmal direkt. Ein echter Wert von 0 % ist von „Kein Messwert“ zu unterscheiden. Ob das Fahrzeug diesen Wert liefert, muss im Betrieb geprüft werden.

## Archiv · Spurfalke 0.9.15 Lab

## Kompass und Gyroskop für eine feste Halterung

1. Handy fest montieren. Im Stand in der Mapsforge-Karte „Ansicht → Halterung kalibrieren“ auswählen.
2. Die Karte offen lassen. Die Kalibrierung läuft automatisch bei gerader Fahrt ab 15 km/h über mindestens vier Sekunden mit guten Standort- und Sensormessungen. Bei Kurven oder Messlücken beginnt die Prüfung erneut. Den Status nach Fahrtende unter „Ansicht“ prüfen.
3. Bei „Norden oben“ dreht sich der Pfeil. Bei „Fahrtrichtung oben“ dreht sich die Karte. Nach dem Umsetzen des Handys neu kalibrieren. „Nur GPS verwenden“ schaltet die Sensorunterstützung ab.

Der Android-Rotationsvektor kombiniert die Sensoren. Aus einer geraden GPS-Strecke und der magnetischen Deklination wird die Vorwärtsrichtung in den Geräteachsen ermittelt. Die Anzeige glättet Richtungswechsel zwischen GPS-Punkten und verwendet bei starker Abweichung wieder den GPS-Kurs. Die Kalibrierung gilt für diese Montage auf dem Gerät. Sie beeinflusst weder gespeicherte GPS-Punkte noch OBD-Werte. Die Wirkung in einem fahrenden Fahrzeug muss noch erprobt werden.

## Archiv · Spurfalke 0.9.14 Lab

- Im Cockpit öffnet ein Tipp auf den Tacho die GPS-Details, langes Drücken öffnet OBD. Die doppelten Anzeigen entfallen.
- Unter „Gesamt“ oder „Einstellungen → Fahrzeugprofil und Kilometerstand“ stehen GPS-Zähler, OBD-Gesamtstand (PID 01 A6) und Differenz. „Sync · OBD → GPS“ passt nach Bestätigung nur die Kalibrierung des aktiven Profils an. Voraussetzung sind ein aktueller Kilometerstand und 0 km/h vom Adapter.
- Mit laufendem Aufzeichnungsdienst startet die Fahrt beim ersten positiven OBD-Tempo, auch ohne GPS-Fix. Ohne OBD-Tempo gilt die GPS-Erkennung ab 8 km/h über 10 Sekunden. Streckenpunkte stammen weiterhin aus GPS.
- Drive14Test simuliert 120 Sekunden einschließlich Stillstand, Positionsausreißern und falscher Kursangabe. Der Kamerafilter unterscheidet laufende Standmessungen von Empfangspausen und prüft ungewöhnlich große Vorwärtsschritte. Fahrversuche stehen aus.
- Für einen getrennten Test erzeugt `gradle :app:assembleDebug -PparallelLab` die Variante mit Endung .preview und eigenem Datenbestand.

## Archiv · Spurfalke 0.9.13 Lab

Spurfalke ist der neue Anzeigename von Morli Drive. Android-Paketkennung, Signatur, lokale Datenbank, Kartenordner und Schlüssel bleiben unverändert. Die Lab-APK wird als Update der bisherigen Lab-Version installiert.

### Kartennachführung und Fahrtrichtung

- Aufeinanderfolgende Messungen prüfen, ob der GPS-Kurs mit der tatsächlichen Bewegung übereinstimmt. Eine abrupte Umkehr um mehr als 115 Grad muss eine zweite Messung bestätigen.
- Die Kartenansicht filtert kurze Rückwärtssprünge, unplausible Positionssprünge und leichte Bewegungen im Stand. Nach einer längeren GPS-Pause übernimmt sie die aktuelle Position.
- Beim Verschieben und Zoomen per Hand bleibt die Karte ruhig. Der erste bekannte Kurs und bestätigte Kehrtwenden werden ohne lange Drehung übernommen.
- Die Filter betreffen die Darstellung. Die GPS-Aufzeichnung und der Versand an Dawarich bleiben unverändert.

### Archiv · Morli Drive 0.9.12 Lab

### Kartenbewegung und Leisten

Unter **Einstellungen → Kartenbewegung und Leisten** die Regler anpassen und auf **Übernehmen** tippen. Die Auswahl gilt für Cockpit, Vollbild und Navigation. Die Einstellungen bleiben auf dem Gerät.

| Regler | Bereich | Standard |
| --- | --- | --- |
| Drehung | 0–1200 ms | 650 ms |
| GPS-Nachführung | 0–1200 ms | 950 ms |
| Leisten ausblenden nach | 0–60 s | 10 s |
| Ein- und Ausblenden | 0–1000 ms | 350 ms |

Bei 0 Sekunden bleiben die Leisten sichtbar. Bei 0 Millisekunden entfällt der jeweilige Übergang. Die Schiebebewegung beim Ausblenden lässt sich separat abschalten. Warnungen und Fahrhinweise bleiben sichtbar.

- Die Drehung folgt dem kürzeren Bogen über Norden und übernimmt bei neuen Positionsmeldungen die bisherige Drehgeschwindigkeit.
- Nach dem Verschieben bleibt das Fadenkreuz erreichbar. Antippen zentriert die Karte. Gedrückt halten wechselt zwischen Norden und Fahrtrichtung.
- Die gespeicherten GPS-Punkte und die OBD-Abfrage sind von diesen Anzeigeoptionen unabhängig.

### Dawarich

Bei der Ersteinrichtung ist die automatische Übertragung vorausgewählt und kann vor dem Speichern abgeschaltet werden. Für bestehende Verbindungen bleibt die bisherige Auswahl erhalten. Ein Wechsel des Servers oder Schlüssels deaktiviert die Automatik bis zur erneuten Freigabe.

Während einer erkannten Fahrt prüft die App ungefähr alle zehn Sekunden, ob ein Versand eingeplant werden muss. Die tatsächliche Übertragung hängt von Android, Netzverbindung und Server ab. Bei Fahrtende wird erneut geprüft. Ausstehende GPS-Punkte aller Fahrzeuge einschließlich Privatfahrten bleiben lokal gespeichert. OBD-Messreihen werden nicht übertragen.

Für mehrere Punkte nutzt die App Pakete mit bis zu 100 Einträgen über die Dawarich-Schnittstelle für GeoJSON. Die App prüft die Zahl eindeutiger Datensatz-IDs in der Antwort. Bei fehlender Unterstützung nutzt sie die bisherige OwnTracks-Verbindung. Zeitpunkte und Fahrzeugkennung bleiben erhalten. Die manuelle Übertragung sendet bis zu 100 einzelne Punkte pro Aufruf.

### Vorherige Versionen

- **0.9.11.1** korrigiert die leere Karte beim Start. Ein blockierter Zoom wird nach Ende der Geste automatisch zurückgesetzt.
- **0.9.11** ergänzt den Doppel-Tacho, die GPS-Genauigkeit, den Gesamtkilometerstand unter dem Fahrzeugnamen und die Farbauswahl. Bei einer kürzlich unterbrochenen Fahrt desselben Fahrzeugs kann die Aufzeichnung nach dem Neustart fortgesetzt werden. Fehlende Messpunkte werden nicht ergänzt.

## Archiv · 0.9.10 Lab

### Fahrzeug wechseln

Unter **Fahrzeug** oben auf den Fahrzeugnamen mit Pfeil tippen. Vorhandenes Fahrzeug auswählen oder ein neues Profil anlegen. Beim Wechsel zwischen vorhandenen Profilen bleibt der zuletzt geöffnete Reiter aktiv. Während einer laufenden Fahrt ist der Wechsel gesperrt.

Die App speichert OBD-Werte in der lokalen Datenbank `drive.db` in der Tabelle `samples`. Die Verknüpfung führt vom GPS-Punkt zur Fahrt und von dort zum Fahrzeug. Die optionale Dawarich-Synchronisierung überträgt für alle Fahrzeuge auch private GPS-Punkte mit Zeit, Genauigkeit, Geschwindigkeit und fahrzeugspezifischer Tracker-ID. Sie überträgt keine OBD-Messreihen.

### GPX-Touren

Im Stand **Navigation → Ziel → GPX-Tour importieren** auswählen. Eine GPX-Datei mit Routen (rte) oder Tracks (trk) öffnen. Bei mehreren Routen oder Tracksegmenten eine Etappe auswählen, anschließend die Fahrtrichtung. Für die Berechnung sind ein aktueller GPS-Standort und die lokalen Routingdaten der Region erforderlich.

Die violette Linie zeigt die Vorlage während der laufenden Sitzung. Die Navigation führt vom aktuellen Standort über höchstens zwölf Zwischenziele zum letzten Punkt. Längere Vorlagen werden vereinfacht, bei Rundtouren bleibt die Streckenmitte erhalten. Beide Routenvorschläge vor dem Start mit der Vorlage vergleichen. Das Straßenprofil ist für Autos ausgelegt. Motorradspezifische Sperren oder kurvenreiche Strecken sind kein Auswahlkriterium. Die Originalspur wird nach einem Prozessneustart nicht aus der Datei nachgeladen.

Dateigrenzen sind 12 MB, 100.000 Punkte und 100 Etappen. Einzelne Wegmarken ohne Route oder Track genügen nicht.

### OBD-Auswertung

Unter **Sensoren und Fahrzeug** die Aufzeichnung prüfen. Die zusätzliche rotierende Abfrage ist standardmäßig ausgeschaltet. Sie ergänzt bis zu drei weitere vom Steuergerät unterstützte Messkanäle pro Abfragerunde. Die Messfrequenz variiert je nach Adapter und Fahrzeug.

Unter **Fahrtenbuch → Fahrt ansehen → OBD-Auswertung und CSV** erscheinen Minimum, Mittelwert, Maximum und Zahl der GPS-Punkte mit gültigem Messwert. Jeder GPS-Punkt kann den letzten bis zu fünf Sekunden alten Wert enthalten. Der Mittelwert ist damit ein Mittel über GPS-Punkte. Fehlende Werte bleiben leer. Ältere Fahrten behalten ihre bisherigen Werte.

CSV enthält UTC-Zeit und Sensordaten ohne Koordinaten und FIN. Die Datei ist unverschlüsselt. Ziel im Android-Dateidialog wählen. Die verschlüsselte Sicherung umfasst auch die neuen Spalten. Vor dem Update eine Sicherung erstellen.

## Archiv · 0.9.9 Lab

Android-Testversion · Versionscode 22 · Updatepfad über dieselbe Lab-Signatur wie 0.9.8.1. Für den Fahrvergleich kann 0.9.8.1 auf dem Gerät bleiben. Vor dem späteren Wechsel eine verschlüsselte Sicherung erstellen und die Passphrase separat aufbewahren.

### Navigation und Cockpit

- Die Offline-Suche berücksichtigt Tippfehler und die Nähe zum Standort. Auf der Karte lassen sich die Fahrtzeiten und Streckenlängen der Routen vergleichen. Zwischenziele durch Ziehen sortieren.
- Die Reststrecke lässt sich als Übersicht anzeigen. Straßennamen und Zielseite hängen von den verfügbaren Kartendaten und der Zufahrtsrichtung ab.
- Die Karte lädt Kacheln in Fahrtrichtung vor. Bei passender Richtung und geringem Abstand zur aktiven Route folgt der Pfeil der Linie. Die GPS-Aufzeichnung bleibt davon unabhängig.
- Neigung, Akzentfarbe, vereinfachte Nachtansicht und automatisches Vollbild lassen sich anpassen.

### Fahrzeug und Fahrtenbuch

- Die optionale FIN-Erkennung braucht einen kompatiblen Adapter und ein Fahrzeug mit Unterstützung für OBD-Modus 09, PID 02. Im Stand verbinden und dem Fahrzeug zuordnen. Die App verwendet einen lokalen Fingerabdruck. Bei ausbleibender Antwort läuft der nächste Verbindungsversuch ohne FIN-Abfrage.
- Verbrauch, Reichweite, Warmlauf und Spannungsverlauf hängen von Sensoren und Tankdaten ab. Grenzwerte lassen sich einstellen. Kosten pro Fahrt sind Schätzungen.
- Aufgezeichnete Fahrten mit Geschwindigkeit und verfügbaren Sensordaten abspielen. Fahrten lassen sich teilen, zusammenführen und kategorisieren. Monats- und Jahresvergleich, häufige Ziele und PDF-Ausgabe ergänzen das Fahrtenbuch.
- Paperless benötigt für Tankbelege standardmäßig **Tankbeleg**, für Servicebelege **Wartung** und jeweils zusätzlich den zugeordneten **Fahrzeug-Tag**. Der optionale Hintergrundabruf ist alle sechs Stunden für das aktive Fahrzeug eingeplant und berücksichtigt bis zu 200 Treffer je Filter. Beträge vor der Übernahme prüfen. Bereits gebuchte Dokumente werden anhand der Dokument-ID erkannt.
- Im Datenschutzbereich lassen sich Berechtigungen und lokale Fehlerberichte prüfen. Das vollständige Löschen der App-Daten entfernt auch lokale Karten und Einstellungen. Zugangsdaten gehören weder in das Repository noch in Fehlerberichte.

### Noch am Fahrzeug prüfen

1. Dieselbe Strecke wie mit 0.9.8.1 fahren. Kartenaufbau, Abbiegehinweise und Pfeil an parallelen Straßen vergleichen.
2. Im Stand FIN-Zuordnung und Wiederverbindung nach einer Bluetooth-Unterbrechung testen. Nach der Fahrt die Aufzeichnung auf Lücken prüfen.
3. Belege mit zwei Fahrzeug-Tags getrennt kontrollieren und den Dawarich-Status nach einer Offline-Fahrt prüfen.

Das GitHub-Release enthält die Lab-APK und die SHA-256-Prüfsumme. Die Produktionssignatur wird separat verwaltet.

## Archiv · 0.9.8.1 Lab

### Adressen, Routenauswahl und Live-Sensoren

- Unter **Navi → Ziel → Ort oder Koordinaten suchen** nach Ortsname oder Straße und Hausnummer suchen. Die österreichischen Adressen sind in der App enthalten. Für die Navigation braucht man weiterhin die Karte und das Straßennetz der Region. Suchergebnisse für Gebäude zeigen einen Punkt am Gebäude, die Zufahrt kann auf einer anderen Seite liegen.
- Beim Start einer neuen Route zeigt die Karte unterschiedliche Wege in Orange und Mint mit Zeit und Distanz. Die Linie oder die farbige Zeitangabe antippen. Gemeinsame Abschnitte lösen keine Auswahl aus. Identische Wege erscheinen einmal. Eine automatische Neuberechnung behält das gewählte Profil.
- **Fahrzeug → Live-Sensoren** bleibt während der Fahrt erreichbar. Bei Fahrt öffnet auch der OBD-Punkt direkt die Live-Ansicht. Anpassen erfordert Stillstand und frische GPS-Daten.
- Kartenpuffer und GPS-Animation wurden angepasst. Automatische Zoomwechsel nutzen getrennte Schwellen für das Hinein- und Herauszoomen.

Die Adressdaten in app/src/main/assets/austria.addr stammen aus dem Österreich-Extrakt vom 22.12.2026 © [OpenStreetMap-Mitwirkende](https://www.openstreetmap.org/copyright) über [Geofabrik](https://download.geofabrik.de/europe/austria.html) und stehen als abgeleitete Datenbank unter [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Der Index enthält 1025 Big-Endian-Offsets und 1024 gzip-Blöcke nach Hausnummer modulo 1024. Neu erstellen mit Python und osmium.

    python tools/addresses.py austria-latest.osm.pbf app/src/main/assets/austria.addr


## Navigation in 0.9.8

- **Ziel → Ort wählen → Route simulieren → Start wählen** spielt eine Zeitroute mit den geplanten Stopps und Sperren ab. Pause, Neustart und 1×/3×/8× stehen im Stand zur Verfügung. Die Simulation läuft ohne GPS und schickt keine simulierten Punkte an die Fahrtaufzeichnung. Eine vorhandene Zielführung bleibt erhalten.
- In Navi und Cockpit zeigen grüne Pfeile die zur Route passenden Fahrspuren. Die Anzeige erscheint bei ausreichender Positionsgenauigkeit bis 250 m vorher, auf Autobahnen und Schnellstraßen bis 800 m. Blaue Schilder zeigen für erfasste Rampen Ziel und ggf. Ausfahrtsnummer. Die App erkennt die tatsächlich befahrene Spur nicht. Beschilderung und Markierungen vor Ort beachten.
- Fortschrittsbalken, Vorschau des Folge-Manövers bei bis zu 150 m Abstand und kombinierte Ansage. Engerer Zoom an langsamen Abbiegungen, ruhigere Karte im Stand, abgestufte Gebäudehöhen und Schatten. Unter **Fahransicht und OBD** lässt sich die Zentrierung ausschalten oder auf 5, 10, 15, 30 oder 60 Sekunden stellen.
- **Tunnel** zeigt bei GPS-Ausfall eine gekennzeichnete Schätzung anhand frischer OBD-Geschwindigkeit auf einem kartierten Tunnelabschnitt. Die Schätzung endet spätestens nach 90 Sekunden, am Tunnelende, vor einem Manöver oder bei fehlenden Messwerten. Nur zur Orientierung. Für Fahrtenbuch, Neuberechnung, Ansagen und Zielerkennung zählen echte GPS-Daten.
- **Karten → Kartenupdates prüfen** vergleicht den Zeitstempel installierter Vektorkarten mit dem Anbieter. Ein Update lädt die gewählte Karte oder den regionalen Ausschnitt zunächst in eine separate Datei. Bestehende Such- und Routingdaten bleiben erhalten. Bei laufender Navigation wird die neue Karte beim nächsten Öffnen geladen.

### Österreichische Spurdaten

Die Datei app/src/main/assets/austria.lanes.bin ist eine abgeleitete Datenbank © [OpenStreetMap-Mitwirkende](https://www.openstreetmap.org/copyright), bereitgestellt unter [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Sie wird mit der App aktualisiert. Basis ist der [Österreich-Extrakt von Geofabrik](https://download.geofabrik.de/europe/austria.html). Für einen neuen Stand Python mit dem Paket osmium verwenden.

    python tools/lanes.py austria-latest.osm.pbf app/src/main/assets/austria.lanes.bin

Das gzip-komprimierte UTF-8-Format enthält zuerst UTC-Datum und Zeilenzahl. Pro Zeile folgen Typ (L Anfahrt oder E Rampe), Start- und Endkoordinaten des gerichteten Segments in Mikrograd (Breite, Länge), Schnellstraßenflag und Markierung bzw. Schildtext. Bei auseinanderliegenden Datenständen, fehlenden Markierungen oder mehrdeutigen Treffern können Hinweise fehlen. Für die Graz-Tests MORLI_TEST_ROUTER auf einen Ordner mit E15_N45.rd5 und aktuellen Kopien von car-vario.brf und lookups.dat aus den Assets setzen. MORLI_TEST_AUSTRIA verweist auf die lokale Österreich-Karte.

## Versionsverlauf

## Neu in 0.9.7

### Route und Cockpit

Im Navi einen Punkt wählen und als Zwischenstopp oder Sperre setzen. Weitere Stopps werden in der gewählten Reihenfolge angefahren. Anschließend das Endziel festlegen. Bei aktiver Route werden Änderungen ab dem aktuellen Standort neu berechnet. „Ziel“ → „Stopps und Sperren“ entfernt einzelne Punkte. Mintfarbene Nummern zeigen offene Stopps. Eine rote Sperre meidet 80 m um den markierten Punkt. Es gibt keine Live-Verkehrsdaten.

„Ziel“ → „Tankstellen an Route“ und „Parkplätze an Route“ durchsucht den lokalen POI-Index bis 20 km voraus und etwa 500 m seitlich der Route. Die angegebene Entfernung abseits der Strecke ist eine Näherung. Die tatsächliche Zufahrt kann länger sein. Ein Treffer lässt sich als Stopp übernehmen.

Die Nachtkarte verwendet kontrastreichere Gebäudekanten und Straßen. Die Kartenansicht blendet bei einem Wechsel der Lichtverhältnisse über. Hinweise zu Abbiegespuren erscheinen nur bei geeigneten Richtungsdaten und ausreichender Positionsgenauigkeit. Die zum Test verwendete Österreich-Karte enthält keine turn:lanes-Tags.

Für die Direktziele im Cockpit zwei Orte als „Zuhause“ und „Arbeit“ speichern. Unter „Einstellungen“ → „Cockpit gestalten“ sind Akzentfarbe, Seite des Tachos, zwei Messwerte und Tankgröße pro Fahrzeug einstellbar. Die geschätzte Reichweite benötigt OBD-Tankfüllstand, Tankvolumen und einen Verbrauch aus Volltankungen. Die Vollbildkarte zeigt das GPS-Tempo. „Start bei Bluetooth-Verbindung“ gilt für das im aktiven Profil gewählte Autoradio. Bei sichtbarem Cockpit kann die Aufzeichnung direkt starten. Im Hintergrund öffnet ein Tipp auf die Benachrichtigung die App. Dafür müssen die entsprechenden Berechtigungen erteilt sein.

### Garage und Fahrtenbuch

In der Garage stehen datums- oder kilometerabhängige Wartungserinnerungen, Ausgaben und die Jahresansicht mit Monatsbalken bereit. Fällige Einträge erscheinen im Cockpit. Für Kilometergrenzen den Kilometerstand kalibrieren. Die OBD-Abfrage liest gespeicherte Fehlercodes im Modus 03. Häufige Codes erhalten Kurztexte. Die Hinweise sind keine abschließende Diagnose.

Die optionale Erkennung „Arbeitsweg“ verwendet die beiden Favoriten im 200-m-Umkreis. Unter „Fahrten“ die Zuordnung und die Notiz bearbeiten oder die Fahrt mit der nächsten abgeschlossenen Fahrt des Fahrzeugs verbinden. Die Strecke während der Pause wird nicht addiert. Das Zusammenführen ist endgültig.

### Dateien und Datenübernahme

„Einstellungen“ → „Sicherung, PDF und Excel“ exportiert die Fahrten des aktiven Profils. PDF und XLSX sind unverschlüsselt. Lange Notizen werden im PDF für die Tabellenansicht gekürzt.

Die verschlüsselte Sicherung umfasst alle Fahrzeugprofile, Fahrten, GPS-Punkte, Markierungen, Tankvorgänge, Ausgaben und Wartungstermine. Bitte ein eigenes langes Passwort verwenden und sicher aufbewahren. Maximal 32 MiB komprimierte Daten. Die Sicherung enthält keine API-Schlüssel, Karten, Favoriten oder App-Einstellungen. Vor der Wiederherstellung GPS stoppen und laufende Synchronisierungen abwarten. Die Wiederherstellung ersetzt die genannten Datensätze in einer Transaktion. OBD, Fahrzeug-Tags und automatische Übertragung anschließend prüfen und bei Bedarf neu einrichten.

Das Update verwendet Datenbankschema 4. Vor einem Wechsel vom bisherigen Lab-Build Daten exportieren. Ein einfaches Downgrade auf ältere Datenbankschemata ist nicht vorgesehen.

## Bedienung

Unter „Navi“ → „Ziel“ → „Auf Karte wählen“ die Karte unter dem Fadenkreuz verschieben und das Ziel bestätigen. Orte lassen sich lokal benennen und wiederverwenden. Bei Zoom 17 erscheinen verfügbare Hausnummern. Die orange Route bleibt beim Wechsel ins Cockpit im Arbeitsspeicher, die gefahrene Spur ist violett. Die Neuberechnung funktioniert auch im Cockpit. Die lokale deutsche Stimme kündigt Manöver im Cockpit und im Navi in zwei Stufen an. Nach einem Neustart kann die App die letzte Route ab der aktuellen Position neu berechnen. „Stopp“ beendet die Route.

## Fahransicht und Fahrtenbuch

„Ansicht“ → „Fahransicht und OBD“ steuert die Ansagen, den automatischen Zoom, die Rückkehr zur GPS-Position und Straßennamen aus der Offline-Karte. Nach einem manuellen Zoom pausiert der Autozoom für 30 Sekunden. Nach dem Verschieben kehrt die Karte nach 15 Sekunden zurück. Bei der Zielauswahl bleibt die Karte frei beweglich. Die Straßennamen beruhen auf nahe gelegenen Kartensegmenten und können an Kreuzungen oder parallelen Straßen abweichen.

Der Vergleich von GPS- und OBD-Tempo, die Kühlmitteltemperatur und die Bordspannung sind einzeln zuschaltbar. Fehlende Messwerte erscheinen als Strich. Nach Verbindungsfehlern versucht der Adapter die Verbindung nach 2, 4, 8 und dann jeweils 16 Sekunden erneut.

„Fahrten“ zeigt die Monatsübersicht des aktiven Fahrzeugs. Fahrt antippen, um den aufgezeichneten Weg zu sehen oder die Fahrt als privat oder dienstlich zu markieren. Die Monatsübersicht ordnet Fahrten ihrem Startdatum und bezahlte Tankkosten dem Tankdatum zu. Die Schätzung pro Fahrt verwendet den über alle vollständigen Tankintervalle dieses Fahrzeugs gemittelten Verbrauch und die entsprechenden Kosten. Teilbetankungen zählen mit. Es werden mindestens zwei Volltankungen mit Kilometerstand benötigt.

Unter „Einstellungen“ → „Dawarich“ ist automatisches Senden zunächst ausgeschaltet. Wer es aktiviert, gibt alle offenen und zukünftigen GPS-Punkte sämtlicher Fahrzeuge frei, einschließlich Privatfahrten. Android plant die Übertragung bei Netzverbindung nach Fahrtende oder Wiederaufnahme des GPS-Dienstes. Die Punkte bleiben bis zur Bestätigung in der Warteschlange. Beim Ändern der Adresse oder des Schlüssels muss die Automatik erneut aktiviert werden. Die App verwendet den Bearer-Header für OwnTracks. Die Serverversion muss dies unterstützen.

## Karten

Der Kartenmanager bietet Länder und regionale Karten. Für Österreich lädt er rechteckige Ausschnitte mit Umland aus der Mapsforge-v5-Landesdatei. BRouter-Straßendaten und der österreichweite Suchindex werden gemeinsam genutzt. Eine vorhandene Gesamtkarte deckt alle neun Bundesländer ab. Für den Vergleichstest MORLI_TEST_AUSTRIA auf den Pfad zur Österreich-Datei setzen.

Unter „Ansicht“ im Cockpit lässt sich die Darstellung für Cockpit, Vollbild und Navi einstellen. Standard ist die Schrägansicht. Die Gebäude ab Zoom 16 nutzen lokale Grundrisse und Höhenangaben oder geschätzte Geschosshöhen. Bei fehlenden Angaben gilt eine Ersatzhöhe. Hohe Gebäude werden für die Lesbarkeit begrenzt. Unter „Ansicht“ gilt die gewählte Ausrichtung für Cockpit, Vollbild und Navi. Bei „Karte dreht“ bleibt der Pfeil oben ausgerichtet. Bei „Pfeil dreht“ bleibt Norden oben. Der GPS-Kurs wird ab 5 km/h aktualisiert. Zwei Finger zoomen mit aktiver Nachführung. Verschieben mit einem Finger unterbricht die Nachführung. Der Pfeil bleibt an der GPS-Position, solange diese im sichtbaren Kartenausschnitt liegt. Das Fadenkreuz aktiviert die Nachführung wieder. Im Stand bleibt die letzte Richtung erhalten. Ohne GPS-Kurs zeigt der Positionspfeil zunächst nach Norden. Linksabbiegen erscheint pink, Rechtsabbiegen türkis und der Kreisverkehr violett. Nach manuellem Verschieben schaltet das Fadenkreuz wieder auf Nachführung.

Im Automatikmodus wechselt der Lichtsensor nach 3,5 Sekunden bei höchstens 35 Lux zur Nachtkarte und ab 95 Lux zur Tageskarte. Ohne Sensor gilt die Android-Nachteinstellung. Die Wahl von Tag, Nacht oder Automatik sowie die Perspektive werden lokal gespeichert. Die Bildschirmhelligkeit selbst bleibt unverändert.

Ein Tipp auf GPS zeigt die gemeldete Genauigkeit, das Alter der letzten Messung und die Anzahl verwendeter und sichtbarer Satelliten. Die App fragt den Satellitenstatus nur bei geöffnetem Dialog ab.

Unter „Tanken“ → „Fahrzeug-Tag wählen“ den genauen Namen eines vorhandenen Paperless-Tags für das aktive Fahrzeug eintragen. Im Standardfilter benötigt jeder Tankbeleg den Tag „Tankbeleg“ und den jeweiligen Fahrzeug-Tag. Die Zuordnung gilt pro Server und Fahrzeug. Belege mit Tags mehrerer zugeordneter Fahrzeuge werden ausgeblendet. Bei einem eigenen Suchfilter ersetzt dieser die Standardsuche. Bereits übernommene Belege erscheinen nicht erneut.

Ein unplausibler GPS-Sprung während der ersten zehn Sekunden startet das Zeitfenster zur Fahrtenerkennung neu. Die App speichert die Punkte der gültigen Startphase und die Strecke zusammen in einer Transaktion.

Das Cockpit zeigt GPS-Tempo, Fahrtstrecke, Kilometerstand und OBD-Status zusammen an. Die Karte liegt im Hochformat darunter und im Querformat links. Weitere Schnellaktionen sind durch seitliches Wischen erreichbar. Tanken bleibt unten fest angeheftet. Cockpit, Vollbild und Navi laden dieselben lokalen Mapsforge-Karten. Die Rasterkarte dient im Cockpit und Vollbild als Ersatz, wenn keine lesbare Vektorkarte vorhanden ist.

Nach zehn Sekunden ohne Berührung verschwinden die Bedienleisten und Kartentasten. Eine Berührung blendet sie wieder ein. Bei aktiver TalkBack-Touch-Erkundung bleiben sie sichtbar. Die Statuspunkte zeigen Live-Daten in Grün, Warten in Gelb und fehlende Berechtigungen in Rot. Grau bedeutet, dass kein OBD-Adapter ausgewählt ist. Ein Tipp auf OBD öffnet im Stand die Messwerte oder Einrichtung.

Mit `:app:testDebugUnitTest` entstehen unter `app/build/preview-*.png` Vorschauen mit simulierten Werten.

Die Lab-Version basiert auf der rekonstruierten 0.7.0. Der Paketname at.mlautner.morlidrive.recovered bleibt für Lab-Updates gleich. Original und Lab verwenden getrennte Daten und Schlüssel. Für Updates über die Original-App braucht es den ursprünglichen Release-Schlüssel. Die aktuelle Lab-APK ist für Einzeltests vorgesehen.

## Fahrzeugdaten in 0.8.5

Unter „Fahrzeug“ stehen „Meine Anzeigen“ und „Live-Sensoren“ zur Wahl. Die zweite Ansicht zeigt die im unterstützten Katalog gemeldeten Sensoren. Fehlt die Liste des Steuergeräts, erscheint der Katalog mit Platzhaltern. Nur im geöffneten Sensorbereich fragt die App pro Runde bis zu drei weitere gemeldete Werte ab. Zahlenkacheln zeigen einen Verlauf. Minima und Maxima beziehen sich auf die letzten 60 Sekunden der Anzeige. Die App speichert diese Messreihe nicht dauerhaft.

Die bestehende Kachelauswahl bleibt erhalten. Ohne eigene Auswahl werden jetzt zehn Anzeigen geladen. Im Stand mit gültigem GPS öffnet „Anpassen“ die Anordnung der eigenen Anzeigen. Der Test mit dem Golf betraf die OBD-Verbindung in der 0.8.0-Basis. Die neue Anzeige muss im Fahrzeug noch erprobt werden.

## Auf dem Galaxy A71 testen

1. Im Stand den genauen Standort und bei der OBD-Einrichtung den Zugriff auf Geräte in der Nähe erlauben. Im Fahrbereich „Navi“ öffnen.
2. Unter „Karten“ Österreich oder über „Weltweit“ einzelne Regionen laden. Die App während des Downloads offen lassen. Die bereits auf das A71 übertragenen fünf Österreich-Dateien belegen zusammen rund 1,34 GB. Das Navi nutzt eigene Vektorkarten. Die kleinere Cockpitkarte verwendet weiterhin das bisherige Rasterformat.
3. Über „Ziel“ nach einem Ort oder POI suchen, Koordinaten eingeben oder die Kartenmitte wählen. Das Fadenkreuz unten rechts aktiviert die GPS-Verfolgung wieder. Die Sprachansagen setzen eine lokale deutsche Android-Stimme voraus. Nur das Autoprofil ist integriert. Es gibt keine vollständige Hausnummernsuche. Die Navigation ist für die Nutzung im Vordergrund ausgelegt.
4. Unter Einstellungen im Bereich OBD „Android-Vlink“ wählen. Für die Kopplung des Vgate iCar Pro 2S nennt der Hersteller die PIN 1234. Der manuelle Test funktioniert fünf Minuten ohne externe Stromversorgung. Der automatische Betrieb bleibt an den Ladestrom gekoppelt.
5. Die Einstellungen zeigen gespeicherte Paperless- und Dawarich-Schlüssel als Hinweis. Bei unveränderter Serveradresse bleibt ein leeres Eingabefeld beim Speichern folgenlos. App-Daten nicht löschen oder deinstallieren, wenn die Schlüssel erhalten bleiben sollen.

## Build und Tests

JDK 17, Gradle 8.9, Android SDK 35 mit Build Tools 35.0.0. Im Projektordner ausführen.

    gradle :app:hostTests :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
    node tests/profiles.cjs

In 0.8.0 auf dem Galaxy A71 mit Android 13 geprüft wurden das Update der Lab-App mit zwei separaten Testschlüsseln, der Start des Navis, die Zentrierung mit einem simulierten GPS-Punkt, die Suche nach Graz sowie eine lokale Autoroute durch Graz. Für die Phase navi müssen die Österreich-Dateien installiert sein. Android Lint meldete 0 Fehler und 37 Warnungen. Offen bleiben reale Fahrtests, Bluetooth-Verbindung zum Fahrzeug, Sprachansagen im Betrieb, direkte Paketdownloads in der App und die Anbindung an die privaten Server. Die älteren Emulatorprüfungen, TEST-RESULTS.txt und ältere Dokumente beziehen sich auf frühere Versionen.

## Karten und Bibliotheken

- Mapsforge 0.25.0 für Vektorkarten. Daten von https://download.mapsforge.org/ und https://brouter.de/brouter/segments4/ auf Grundlage von OpenStreetMap. © OpenStreetMap-Mitwirkende, ODbL, https://www.openstreetmap.org/copyright
- BRouter https://github.com/abrensch/brouter/tree/ddceb13809a78ed8e0305f6ccf7b9dfa9bef2b68 unter MIT-Lizenz. Die Datei app/libs/brouter.jar enthält die Java-Module core, util, codec, expressions und mapaccess, kompiliert mit javac --release 11. Profil, Lookup-Tabelle und Lizenz liegen unter app/src/main/assets.
- Die Karten werden separat abgelegt. Quellarchiv und APK enthalten keine Karten oder persönlichen Zugangsdaten.

---

## Historische Basis
# Morli Drive 0.7 Lab

Diese Arbeitskopie rekonstruiert die APK 0.7.0 (Version 8) mit JADX 1.5.7. Sie enthält zusätzlich die neue OBD-Diagnose mit fahrzeugspezifischer Adapterwahl. Die Debug-App verwendet at.mlautner.morlidrive.recovered und hat einen eigenen, zunächst leeren Datenspeicher.

## Herkunft

- SHA-256 der Eingabe: E537B6D9489BE5B44BB6E43ABA3BB22B39BEF128DDD1A2A52FF997D23073F1A4
- Die APK nennt Git-Revision 34b0a6c31f5686888114cad36e4a711bf95246d0. GitHub konnte diesen Stand nicht liefern.
- Build, Manifest, Ressourcen, Tests, ApiCredentials, DriveUi, ObdCodec, ReceiptParser und TripEngine stammen aus der Basis 18cfdfe. ObdClient enthält lokale Diagnoseänderungen. Die übrigen App-Klassen wurden aus der APK rekonstruiert. Repariert wurden unter anderem Callbacks, Fehlerbehandlung, Kartenimport, Netzwerkzugriffe und Android-Konstanten.
- Die Quelltexte enthalten noch automatisch erzeugte Namen. Funktionsgleichheit mit der Original-App ist nicht belegt.

## Bauen und prüfen

Mit JDK 17, Gradle 8.9, Android SDK 35 und Build Tools 35.0.0 im Projektordner ausführen:

    gradle :app:hostTests :app:assembleDebug :app:lintDebug
    node tests/profiles.cjs

Der zweite Befehl nutzt Node 24 und SQLite im Speicher. Er prüft SQL aus Store.java mit synthetischen Daten. Die 59 Host-Prüfungen betreffen Fahrterkennung, OBD-Codec und Belege. Android Lint meldete 0 Fehler und 13 Warnungen. Die neue APK wurde noch nicht auf einem Gerät getestet.

Vor einem Release Fahrzeugwechsel, Neustart, Kartenvollbild, MBTiles-Import, OBD im Stand, WebDAV mit einer separaten Testdatei und Dawarich mit Testdaten prüfen. Die Migration auf dem Gerät mit einer Kopie von Testdaten prüfen. Keine Release-Installation über vorhandene Nutzerdaten. Die ältere Dokumentation, die Emulatorprüfungen und TEST-RESULTS.txt beziehen sich auf die 0.6-Basis.

---

# Morli Drive v0.6.0 – Funkenflug Innovation Labs

Native Android Java application (minSdk 26 / Android 8.0, target and compile SDK 35) with portrait and landscape layouts. The Galaxy Tab A6 family includes devices with different Android versions. See the installation guide for the SM-T580 and SM-T280. Runs on ARM32 and ARM64 without Google Play Services. An in-place upgrade retains SQLite data when the application ID and signing key match. The database schema remains at version 1 and dashboard preferences use the existing config table.

## Build and install

- [Install and update on the tablet](docs/INSTALLATION.md)
- [Build, tests, signing and versioned releases](docs/BUILD.md)
- [BookStack documentation](docs/BOOKSTACK.md)
- [Test results and device checks](TEST-RESULTS.txt)
- On the first launch, enter a name and plate for the cockpit or finish the introduction and configure the profile later. Grant precise location. On Android 13+ grant notifications in **Einstellungen → GPS, Anzeige und Bluetooth**. The foreground GPS service continues while navigating in OsmAnd and can be stopped explicitly. Open the app manually after a device reboot. Fullscreen and screen pinning are available under the display settings. Unpin the app before switching to OsmAnd on an unmanaged device.

## Navigation

- **Fahren** (blue) contains the live map, GPS speed, OsmAnd and configurable shortcuts. Warning shortcuts have amber and red accents.
- **Tanken** (green) opens the local fuel history, manual entry and Paperless inbox. Receipt preview, OCR review and entry are full screens.
- **Einstellungen** (violet) contains the profile, odometer calibration, GPS, shortcut layout, Paperless, Dawarich, data export and a way to reopen the introduction.

## Cockpit and data

- GPS live speed, GPS track, automatic trips (>=8 km/h for 10s; end after 5 minutes stationary), location quality checks, GPS-derived odometer (calibrate to real instrument cluster first; may drift), local tank book, full-tank consumption estimate (only full-to-full intervals with odometer entries), statistics, park/radar/hazard markers, JSON export. Existing marks expire from warnings after 7 days; warnings are local, unverified. Enter data only when stationary.
- Online OpenStreetMap map; previously cached raster tiles may display offline. No bulk downloading of public OSM tile servers. Full Austria offline routing/maps/address search is provided by separate OsmAnd app, not by the Morli Drive map. Install compatible OsmAnd version and download Austrian standard maps in Wi-Fi, set car profile and German offline voice. Check actual disk space before download. Offline routing requires no mobile data. Test background GPS tracking during OsmAnd.
- Screen stays on while Morli Drive is visible and tablet is charging, and returns to normal system timeout on battery. Charging is not proof of ignition. GPS trip detection remains based on movement.

## OBD-II Bluetooth Classic SPP

1. Choose a reliable ELM327-compatible Bluetooth Classic (SPP/RFCOMM) adapter with sleep protection, e.g. OBDLink LX. BLE-only and Wi-Fi adapters are not supported in this release. Vehicle must support OBD-II/EOBD. Verify exact VW model/year/engine and adapter before purchasing.
2. With car parked, connect and pair the adapter in Android Bluetooth settings. In Morli Drive choose **Einstellungen → GPS, Anzeige und Bluetooth → OBD-II-Adapter auswählen**. Allow Nearby devices on Android 12+.
3. Choose paired device. Reconnect automatically while tablet receives external charging power and GPS service is active. Disconnect when charging stops (bounded by outstanding command timeout). Prefer ignition-switched USB power, not permanent battery power. Disconnect adapter when parked for extended periods until sleep and quiescent current are verified; polling can prevent vehicle sleep even with a sleep-capable adapter. Do not install where it interferes with pedals or knees.
4. Display RPM, coolant temp, ECU speed, ECU voltage, engine load, intake temp, throttle position, fuel level, fuel rate and additional catalog signals if the ECU reports corresponding standard Mode 01 PIDs. Unsupported/missing values shown as dash. The codec expects headerless ELM responses, not proprietary VW frames; no guarantee every PID works. GPS remains independent. No coding, actuator commands, DTC clearing, arbitrary command input, ABS/airbag access or guaranteed instrument-cluster odometer reading. Adapter AT commands configure the communication only. No BLE, OBD logging, persistent diagnostic records or fault code reads yet.

## HomeLAB APIs (experimental)

- Paperless settings contain the HTTPS base URL, a dedicated read-only API token and the search query (default `tag:Tankbeleg`). Open **Tanken → Paperless-Belege öffnen** to fetch up to 200 search results. The list excludes locally imported document IDs. Select a receipt to retrieve and review its OCR content. Import is manual. The token is encrypted by Android Keystore (AES-GCM), tied to the exact server URL and excluded from export.
- Under **Einstellungen → Dawarich**, save the HTTPS base URL and API key. The key is encrypted by Android Keystore and tied to the saved server. The send action transfers up to 100 locally unsynced points using the OwnTracks API. Use a single tracker per trip. Points are marked sent after a successful response. A timeout after server acceptance can still cause duplicates. The app sends the key in the Authorization header.
- Firefly III: not implemented, to avoid duplicate imported bank transactions. No server backend, Home Assistant integration, vehicle fleet support, background receipt matching or cloud storage yet.

## Tests / limitations

See TEST-RESULTS.txt for build verification and device test status. Future work includes embedded offline maps and routing, device-owner provisioning, boot automation, scheduled sync, backup and import, and support for multiple vehicles.

## v0.4: configurable vehicle dashboard

- Cockpit > Fahrzeug > Bearbeiten (valid GPS and stationary). Add GPS and OBD values, move a tile earlier/later in order, choose numeric or gauge style, compact/full row, 2/3/4 columns, or remove. Long press opens individual tile options. Layout persists locally. At least one tile remains. No freeform pixel placement or drag-and-drop yet.
- 48 standard Mode 01 scalar signals in the catalog plus four local/derived values. Queries standard supported-PID bitmaps on connection (multiple ECU responses combined); the selector labels reported support or unverified status. Polls nine existing baseline PIDs plus selected metrics, skips those not reported when discovery succeeds. Missing/stale values shown as dash; each value expires after 15 seconds. ECU mileage PID A6 is rare; not guaranteed to match cluster. GPS odometer unchanged. No proprietary VW UDS data, no arbitrary PID commands, no clearing or coding. Poll frequency depends on adapter/ECU and number of tiles. Instant consumption calculated only when ECU speed >=5 km/h and fuel rate present.
- Vehicle display is a local tablet view; no Raspberry Pi service, wireless mirroring, or rear screen output implemented.

## Modular shortcuts and Paperless tank-book review

- **Einstellungen → Cockpit-Schnellaktionen sortieren** adds, removes, moves and resets shortcuts. The Tanken destination stays in the navigation bar.
- The Paperless inbox supports manual refresh and sorts by most recently added documents where supported. Select a receipt to review editable OCR suggestions for volume, price, total and date. The date comes from Paperless. The station, odometer and full-tank flag are manual. The review form expands to show the original OCR text. Missing or ambiguous values stay blank. The calculated total updates while editing and a difference over EUR 0.03 requires confirmation. Entries are stored locally.
- Current calibrated GPS odometer offered as explicit button; older receipts should use the historical odometer, not the current value. No automatic historical trip matching yet. Imported dates stored at noon for previous days (date only); today's date uses confirmation time. Receipt IDs are checked inside the SQLite transaction to prevent duplicate imports on the same local database and same Paperless server; separately scanned duplicates with different IDs and cross-device duplicates are not detected. Server changes with linked receipts are blocked. Existing entries preserved, no schema migration needed. Old manual entries without a Paperless ID cannot be deduplicated against receipts automatically.
- Network failures show a message and allow manual entry. Configure a token with document read permission only; never send token in chat. HTTPS/TLS required. Use LAN/VPN if server is private. No Firefly booking, no synchronization of tank entries across devices, no background fetch; no actual server setup performed.

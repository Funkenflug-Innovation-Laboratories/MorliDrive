# Spurfalke – Morli Drive · Handbuch und Betrieb

[BookStack · Original](https://wiki.mlautner.at/books/fahr-fahrzeuge/chapter/spurfalke-morli-drive-handbuch-und-betrieb)

## Spurfalke 01 · Schnellstart, Cockpit und Fahrterkennung

[BookStack-Seite](https://wiki.mlautner.at/link/500)

**0.9.26 LAB · 26.12.2026**   |   [Alle fünf Handbuchseiten](https://wiki.mlautner.at/books/fahr-fahrzeuge/chapter/spurfalke-morli-drive-handbuch-und-betrieb)

Spurfalke ist der Anzeigename von Morli Drive. Das Android-Fahrtenbuch speichert Fahrten lokal. Eine Offline-Karte, Fahrzeugdaten über Bluetooth und die Sicherung im Heim-WLAN ergänzen die Aufzeichnung. Auf dem Galaxy A71 und A53 ist die Testvariante mit der Paketendung `.preview` installiert.

### Vor der ersten Fahrt

1. Im Stand die Test-Lab-App öffnen. Sind mehrere Varianten installiert, die Version und den eigenen Fahrzeugbestand prüfen. Jede Variante hat eigene Daten.
2. Name und Kennzeichen eintragen und **Profil speichern und starten** wählen. Nach „Später einrichten“ lässt sich das unter **Einstellungen → Fahrzeugprofil und Kilometerstand** nachholen. Bei mehreren Fahrzeugen zuerst das richtige Profil auswählen.
3. Android-Standort einschalten, der App den genauen Standort bei App-Nutzung erlauben und im Freien die GPS-Aufzeichnung starten. Ein Tipp auf den Tacho öffnet die GPS-Details. Prüfen, ob ein aktueller Messwert mit Genauigkeit vorliegt. Eine Karte kann auch die letzte bekannte Position zeigen.
4. Über **Einstellungen → Karte und Offline-Daten → Kartenmanager öffnen** die Region laden. Zielsuche und eine kurze Route prüfen. Die Schritte für die Montage und das Nullsetzen stehen auf Seite 02.
5. Optional den gekoppelten OBD-Adapter auswählen und den Tacho lange drücken. Nur aktuelle Messwerte bestätigen die Verbindung. Seite 03 erklärt den Kilometerabgleich und den virtuellen Tank.

### Was startet und beendet eine Fahrt?

| Situation | Verhalten bei laufendem Aufzeichnungsdienst |
| --- | --- |
| OBD meldet Bewegung | Der erste gültige positive Geschwindigkeitswert startet sofort die Fahrt. Bis zum GPS-Fix kann die Fahrt bereits laufen, obwohl noch keine Spur zu sehen ist. |
| Kein OBD-Tempo verfügbar | GPS muss mindestens 10 Sekunden lang mindestens 8 km/h melden. Ein frischer OBD-Stillstand unterdrückt einen Start durch GPS-Drift. |
| Kurzer Halt | Die Fahrt bleibt offen. Bei GPS zählen ab 3 km/h wieder Bewegungsmessungen, sofern OBD keinen Stillstand meldet. |
| Abgestellt | Nach fünf Minuten ohne erkannte Bewegung kann eine weitere Stillstandsmessung die Fahrt beenden. Ohne neue Messwerte genügt das bloße Ablaufen der Uhr nicht. |

Die Strecke entsteht aus GPS-Punkten. Die App akzeptiert gültige Koordinaten, 0 bis 250 km/h und eine Genauigkeit bis 35 m. Bei Lücken über 15 Sekunden addiert sie keine direkte Verbindung über die Lücke. Sehr kurze Schritte unter 2 m und unplausible Sprünge zählen nicht zur Distanz.

### Cockpit anpassen

- **Cockpit gestalten** legt die Fahrwerte fest. Im Querformat stehen GPS und OBD übereinander, darunter standardmäßig Strecke und Fahrzeit. Die rechte Spalte beansprucht ein Sechstel der Breite mit Grenzen von 130 und 178 dp.
- **Farben und Tempoanzeige** regelt die Darstellung. Beim Doppeltacho bleiben beide Quellen sichtbar. Einzelanzeige und Karten-Vollbild bevorzugen aktuelles OBD-Tempo und wechseln nach drei Sekunden ohne Messung zurück zu GPS. Die Glättung verändert nur die Anzeige.
- **Cockpit-Schnellaktionen sortieren** ordnet die untere Leiste. Im Querformat lassen sich die Aktionen bei Platzmangel horizontal verschieben. Fahren, Tanken und Einstellungen bleiben erreichbar.
- Unter der Uhr oder im Vollbild unter dem Tempo steht der Handy-Akkustand. Ein Blitz signalisiert den Ladevorgang. Die Bordspannung ist ein eigener Fahrzeugwert.

### Fest eingebautes Handy

Unter **GPS, Anzeige und Bluetooth** die Anzeigeoptionen prüfen. Vollbild blendet Systemleisten aus. Der Kioskbetrieb nutzt je nach Gerätekonfiguration die App-Anheftung oder Lock Task. Vor dem Einbau einmal prüfen, wie sich die Anheftung auf diesem Gerät lösen lässt.

Unter **Fahrkomfort und virtueller Tank** verschiebt der optionale AMOLED-Schutz die Anzeige jede Minute geringfügig. Der Standby kann nach einem Drehzahlabfall auf null oder dem Trennen der Stromversorgung nach 90 Sekunden bestätigtem Stand außerhalb einer Fahrt abdunkeln. Antippen, Bewegung, Motordrehzahl oder Ladestart heben die Blende auf. Die Android-Sperre bleibt unabhängig.

### Nach der Fahrt

Fahrzeug, Uhrzeit und Strecke im Fahrtenbuch kontrollieren. Bei aktivierter NAS-Sicherung zu Hause den Status und die neue Datei prüfen. Vor einem Handywechsel unbedingt die Hinweise zu „Ersetzen“ auf Seite 04 lesen.

---

## Spurfalke 02 · Offline-Karten, Navigation und Kompass

[BookStack-Seite](https://wiki.mlautner.at/link/501)

**0.9.26 LAB · 26.12.2026**   |   [Alle fünf Handbuchseiten](https://wiki.mlautner.at/books/fahr-fahrzeuge/chapter/spurfalke-morli-drive-handbuch-und-betrieb)

**Für die Montage** das Handy im stehenden Fahrzeug in die endgültige Halterung setzen. Die Referenz gilt nur für diese Einbaulage. Auch ein schräg montiertes Handy lässt sich im Hoch- oder Querformat verwenden.

### Jetzt geradeaus · 0°

1. Fahrt beenden und das Handy loslassen. Unter **Einstellungen → Karte und Offline-Daten → Kartenansicht und Ausrichtung → Kompass & Gyroskop** die Schaltfläche **Jetzt geradeaus · 0°** antippen.
2. Bis zur Bestätigung ruhig lassen. Die App verlangt mindestens acht Messungen über mindestens 600 ms mit höchstens 2° Abweichung zur Ausgangslage. Bewegung, eine Lücke über 250 ms oder unzuverlässige Sensordaten starten die Prüfung neu. Nach acht Sekunden ohne stabilen Wert bleibt die alte Einstellung erhalten.
3. „0° gespeichert · GPS-Abgleich beim Losfahren“ bedeutet, dass die Montage gespeichert ist. 0° ist die relative Ausrichtung. Die geografische Fahrtrichtung ist im Stand noch unbekannt.
4. Mit offener Karte losfahren. Ab 8 km/h verwendet die App einen maximal 1,2 Sekunden alten gemessenen GPS-Kurs mit bis zu 20 m Positionsungenauigkeit. Meldet Android eine Kursgenauigkeit, muss sie bei 20° oder besser liegen. Bis dahin führt GPS die Karte.
5. Beim nächsten Halt den Status **0° gespeichert · GPS abgeglichen** kontrollieren. Nach dem Umsetzen erneut nullsetzen. Mit **Nur GPS verwenden** kann man die Sensorunterstützung abschalten.

Die App sperrt das Nullsetzen bei aktiver Fahrt, frischem GPS ab 3 km/h oder positivem aktuellem OBD-Tempo. Fehlt der Android-Rotationssensor, bleibt GPS aktiv. Bei einer Fehlermeldung Halterung, Vibration und mögliche Magnetquellen prüfen.

**Alternative über Geradeausfahrt** im Stand „Über Geradeausfahrt kalibrieren“ wählen. Das entfernt die bisherige Referenz. Mit offener Karte mindestens vier Sekunden ab 15 km/h geradeaus fahren. Erforderlich sind mindestens 16 m Strecke und höchstens 12 m GPS-Ungenauigkeit. Kurven und Messlücken können die Lernphase neu starten.

### Warum sieht die Karte auf dem zweiten Handy anders aus?

Unter **Karte und Offline-Daten → Kartenmanager öffnen** oder **Navi → Karten** die gleiche Region wie auf dem ersten Gerät laden. Die Österreich-Installation im Test umfasste eine Vektorkarte, eine POI-Datei und drei Routingdateien. Nach einer Wiederherstellung jedes Gerät separat prüfen.

| Prüfung | Was dafür vorhanden sein muss |
| --- | --- |
| Vektorkarte mit Neigung und Ansicht | Lesbare Mapsforge-Karte (.map). Ohne sie kann das Cockpit eine Rasterkarte verwenden. Dann fehlen Funktionen der Vektoransicht. |
| Suche nach Sonderzielen | Regionale POI-Daten (.poi). Eine sichtbare Karte allein reicht für die Suche nicht aus. |
| Routenberechnung | Lokales Straßennetz für die gesamte Strecke und eine aktuelle Startposition. Bei Grenzübertritten auch die Nachbarregion prüfen. |

### Kartenausrichtung und Bewegung

Bei **Norden oben** dreht sich der Pfeil. Bei **Fahrtrichtung oben** dreht sich die Karte. Nach manuellem Verschieben zentriert ein Tipp auf das Fadenkreuz die Ansicht. Langes Drücken wechselt die Ausrichtung. Für den Gerätevergleich auch Zoom, flache oder schräge Ansicht und Neigung (20°, 30°, 38° oder 45°) abgleichen.

Unter **Einstellungen → Kartenbewegung und Leisten** die Regler einstellen und **Übernehmen** wählen. Für einen reproduzierbaren Vergleich mit „Standardwerte“ beginnen.

| Regler | Standard | Bereich |
| --- | --- | --- |
| Drehung | 650 ms | 0–1200 ms |
| GPS-Nachführung | 950 ms | 0–1200 ms |
| Leisten ausblenden nach | 10 s | 0–60 s |
| Ein- und Ausblenden | 350 ms | 0–1000 ms |

0 s hält die Leisten sichtbar. 0 ms schaltet den jeweiligen Übergang ab. Bei zu langsamer Drehung zuerst nur den Drehregler verkürzen. Bei nachlaufender Position die GPS-Nachführung separat testen. Die gespeicherten GPS-Punkte bleiben unverändert.

### Ziel, Route und GPX

1. Im Stand unter **Navigation → Ziel** ein Ziel suchen. Bei ähnlichen Treffern Ort und Kartenposition vergleichen. Zwischenziele durch Ziehen sortieren.
2. Fahrzeit, Länge und Verlauf der Routenvorschläge vergleichen. Auf der Fahrt lassen sich Reststrecke und Abbiegehinweise verfolgen. Straßennamen und verfügbare Spurhinweise hängen von den Kartendaten ab.
3. Für eine bestehende Tour **GPX-Tour importieren** wählen. Route oder Tracksegment und Richtung auswählen. Die violette Vorlage mit dem errechneten Verlauf abgleichen. Die App berechnet mit einem Autoprofil und bis zu zwölf Zwischenzielen. Eine Motorrad-Tour kann dadurch deutlich abweichen.

GPX-Grenzen sind 12 MB, 100.000 Punkte und 100 Etappen. Einzelne Wegpunkte ohne Route oder Track reichen nicht aus. Nach einem Prozessneustart die Vorlage erneut laden.

### Tunnel, Markierungen und Hinweise

Unter **Fahrkomfort und virtueller Tank** kann die App auf einer aktiven Vektorroute in erfassten Tunneln ab drei Sekunden GPS-Ausfall mit frischem OBD-Tempo bis zu 90 Sekunden schätzen. Am Tunnelende, vor einer Abzweigung oder bei fehlendem Tempo endet die Schätzung. Die Anzeige erzeugt keine erfundenen GPS-Punkte.

Unter **Karte und Offline-Daten → Tempolimit und Warnton** die Hinweise konfigurieren. **Radar, Gefahr und Parken verwalten** öffnet die gespeicherten Markierungen. Vor dem Löschen Typ und Position prüfen. Veraltete Kartendaten oder Markierungen können falsche Hinweise erzeugen.

---

## Spurfalke 03 · Fahrzeugprofil, OBD, Tankbuch und Garage

[BookStack-Seite](https://wiki.mlautner.at/link/502)

**0.9.26 LAB · 26.12.2026**   |   [Alle fünf Handbuchseiten](https://wiki.mlautner.at/books/fahr-fahrzeuge/chapter/spurfalke-morli-drive-handbuch-und-betrieb)

Vor jedem Kilometerabgleich oder Belegimport das aktive Fahrzeug prüfen. Unter **Einstellungen → Fahrzeuge wechseln oder hinzufügen** lassen sich mehrere Profile führen. Für simulierte Fahrten ein separates Testfahrzeug verwenden, damit die Kilometer des echten Fahrzeugs unverändert bleiben.

### OBD-Adapter verbinden

1. Einen ELM327-kompatiblen Adapter mit **Bluetooth Classic SPP** in Android koppeln. Ein reines BLE-Gerät ist für diesen Verbindungsweg ungeeignet.
2. Bluetooth einschalten und den Zugriff auf Geräte in der Nähe erlauben. Im Stand den Tacho lange drücken, den gekoppelten Adapter wählen und den Aufzeichnungsdienst starten. Für den regulären Betrieb die Stromversorgung anschließen. Nach Auswahl des Adapters ist ein fünfminütiger Test auch ohne Ladekabel möglich.
3. Im OBD-Dialog prüfen, ob aktuelle Messwerte eintreffen. Bei fehlenden Werten zuerst Stromversorgung, Kopplung, aktives Profil und den gewählten Adapter kontrollieren. Andere Apps können dieselbe Verbindung belegen.
4. Unter **Sensoraufzeichnung, FIN und Warnungen** bei Bedarf Messwerte zusammen mit GPS-Punkten speichern, weitere Sensoren rotierend abfragen und die Temperatur- oder Spannungswarnungen anpassen.

Für die automatische Fahrzeugzuordnung muss das Fahrzeug die FIN-Abfrage über Modus 09, PID 02 unterstützen. „FIN beim Verbindungsaufbau lesen“ einschalten, die erkannte FIN im Stand dem richtigen Profil zuordnen und erst dann „Bekannte FIN automatisch zuordnen“ aktivieren. Die App verwendet einen lokalen Fingerabdruck. Bei fehlender Antwort das Profil manuell wählen.

### OBD und GPS-Kilometer abgleichen

Unter **Gesamt** oder **Einstellungen → Fahrzeugprofil und Kilometerstand** stehen der kalibrierte App-Zähler, der Fahrzeuggesamtstand und die Differenz OBD minus GPS. Geschwindigkeit und Gesamtstand sind getrennte Abfragen. Ein funktionierender OBD-Tacho garantiert keinen Kilometerstand.

1. Beim stehenden Fahrzeug den aktuellen Gesamtwert des passenden Adapters prüfen. Dafür ist PID 01 A6 erforderlich. OBD muss 0 km/h melden. Ein frischer GPS-Wert ab 3 km/h blockiert den Abgleich ebenfalls.
2. **Sync · OBD → GPS** antippen. Den vorgeschlagenen Wert lesen und mit **Übernehmen** bestätigen. Bei „Werte geändert“ den aktuellen Stand erneut prüfen.

> **Beispiel** Bei 85.120,0 km laut OBD und 85.115,5 km im Profil ergibt sich +4,5 km. Nach dem Abgleich steht der App-Zähler auf 85.120,0 km. Die App ändert nur den Bezugspunkt im aktuellen Profil. Historische Fahrten und der Fahrzeugtacho bleiben unverändert.

### Wenn Tank-Prozent fehlen

Unter **Cockpit gestalten** den Tankfüllstand auswählen. Liefert das Fahrzeug den Standardwert 01 2F nicht, fehlt die echte Prozentmessung. Ein leerer Messwert bedeutet keinen leeren Tank.

1. Unter **Fahrkomfort und virtueller Tank** die Tankgröße des aktiven Fahrzeugs und den typischen Verbrauch in l/100 km eintragen oder den Volltankdurchschnitt nutzen.
2. Aktuellen Füllstand in Prozent als Startwert angeben oder einen Volltankeintrag mit kalibriertem Kilometerstand verwenden. Teilbetankungen im Tankbuch erfassen.
3. Die mit ≈ markierte Schätzung beim nächsten Tanken prüfen. Fehlende Fahrten, Leerlauf und wechselnder Verbrauch verursachen Abweichungen. Bei verfügbarem OBD-Füllstand hat der Messwert Vorrang.

Die Warmfahranzeige verwendet bevorzugt die Öltemperatur, ersatzweise das Kühlmittel. Im Hochformat bezeichnet W das Kühlmittel. Unter **Fahrzeugstatus und Fehlercodes** lassen sich die vom Adapter gelieferten Diagnoseinformationen prüfen.

### Fahrtenbuch und laufende Kosten

- Im Fahrtenbuch eine Fahrt öffnen, Start, Ende und Verlauf prüfen. Die Wiedergabe zeigt Geschwindigkeit und vorhandene Sensordaten. Fahrtzweck und Notiz ergänzen. Vor dem Teilen oder Verbinden von Fahrten eine Sicherung anlegen.
- Unter **Tanken** Menge, Preis, Kilometerstand und Voll- oder Teilbetankung prüfen. Bei OCR-Vorschlägen sowohl Liter als auch Preis mit dem Originalbeleg vergleichen.
- Unter **Garage · Wartung und Kosten** Wartung nach Termin oder Kilometerstand und weitere Ausgaben erfassen. Jahresübersicht und häufige Ziele helfen bei der Auswertung. Fahrtkosten sind Schätzungen.
- Unter **Sicherung, PDF und Excel** die Fahrten des gewählten Profils als PDF oder XLSX ausgeben. Für einen späteren Import das verschlüsselte Archiv von Seite 04 erstellen.

### Paperless-Belege übernehmen

Unter **Paperless** die HTTPS-Verbindung und den Fahrzeug-Tag einrichten. Für den Standardfilter benötigt das Dokument den passenden Fahrzeug-Tag und zusätzlich „Tankbeleg“ oder „Wartung“. Unter **Belegabgleich und Synchronisierung** die Treffer prüfen und richtige Einträge übernehmen.

Der optionale automatische Abruf ist für das aktive Fahrzeug alle sechs Stunden eingeplant und berücksichtigt bis zu 200 Treffer je Filter. Bereits gebuchte Dokument-IDs werden erkannt. Derselbe Beleg mit neuer Scan-ID kann erneut erscheinen. Bei fehlenden Belegen zuerst Tags und Profil überprüfen.

---

## Spurfalke 04 · NAS-Sicherung, Wiederherstellung und Datenschutz

[BookStack-Seite](https://wiki.mlautner.at/link/503)

**0.9.26 LAB · 26.12.2026**   |   [Alle fünf Handbuchseiten](https://wiki.mlautner.at/books/fahr-fahrzeuge/chapter/spurfalke-morli-drive-handbuch-und-betrieb)

> **Vor „Ersetzen“ stoppen und prüfen.** Das Archiv ersetzt die Daten aller Fahrzeuge auf dem Zielgerät. Eine nur dort vorhandene Fahrt geht beim Import verloren. Zuerst eine eigene Sicherung des Zielgeräts unter einem unterscheidbaren Dateinamen ablegen. Es gibt keinen automatischen Abgleich zweier Fahrtenbücher.

### Welche Datei wird benötigt?

| Datei | Verwendung |
| --- | --- |
| Spurfalke-… .mdbak | Verschlüsselter Datenbestand aller Fahrzeuge. Benötigt das Sicherungspasswort. Im Test über das PC-Laufwerk `B:SpurfalkeFahrten` erreichbar. |
| PDF oder XLSX | Lesbare Auswertung für ein Fahrzeug. Diese Dateien können private Fahrtdaten enthalten und eignen sich nicht für „Sicherung wiederherstellen“. |
| APK, Source.zip, Git-Bundle | Installation und Wiederaufbau des Programms. Die Projektablage enthält keine persönliche Fahrtenhistorie. Siehe Seite 05. |

### Manuelle Kopie erstellen

Unter **Einstellungen → Sicherung, PDF und Excel → Verschlüsselt sichern** den Speicherort auswählen, ein eigenes Passwort mit mindestens zwölf Zeichen zweimal eingeben und **Sichern** wählen. Die Erfolgsmeldung abwarten. Die fertige Datei getrennt vom Handy aufbewahren. Das Passwort für die Wiederherstellung separat sichern.

### Automatische Sicherung im Heim-WLAN

1. Auf dem NAS einen vorhandenen Zielordner und ein eigenes Konto mit Lese-, Schreib- und Umbenennungsrechten verwenden. Am Handy das vertraute Heim-WLAN ohne VPN wählen. Standortdienst und Standortzugriff sind für die WLAN-Erkennung erforderlich.
2. Unter **Einstellungen → Automatische NAS-Sicherung** die private IPv4-Adresse, Freigabe und den vorhandenen Ordner im Format `IP/Freigabe/Ordner` eingeben. Ein Windows-Laufwerksbuchstabe funktioniert am Handy nicht.
3. NAS-Benutzer und NAS-Passwort eingeben. Als Sicherungspasswort einen anderen Wert mit mindestens zwölf Zeichen wählen. Nur das Sicherungspasswort öffnet später das Archiv.
4. **Aktuelles WLAN merken und sichern** wählen. Den Status im selben Menü prüfen und am NAS nach einer neuen `.mdbak` mit passender Uhrzeit suchen. Für eine erneute Probe **Jetzt erneut sichern** verwenden.

Nach der Einrichtung und nach Fahrtende plant Android einen Hintergrundauftrag ein. Drei Sekunden Vorlauf bedeuten keinen garantierten Startzeitpunkt. Die App prüft den WLAN-Namen. Auch ein fremdes WLAN kann gleich heißen. Die Funktion nur für ein vertrautes Netz einrichten.

Die Übertragung verwendet signiertes SMB2. Die App schreibt zunächst eine verschlüsselte `.part`-Datei, liest sie zum Vergleich zurück und benennt sie nach erfolgreicher Prüfung um. Alte Archive und abgebrochene Teilübertragungen können liegen bleiben. Eine Teilübertragung gilt nicht als abgeschlossene Sicherung.

### Vom A71 auf das A53 wechseln

1. Auf dem A71 die letzte Fahrt abschließen. Zeitpunkt und Größe des fertigen Archivs auf dem NAS prüfen. Die Datei über die Android-Dateiauswahl erreichbar machen oder unverändert auf das A53 kopieren.
2. Auf dem A53 die richtige App-Variante öffnen. Eigene Daten separat sichern. GPS-Aufzeichnung stoppen und eine laufende Dawarich-Übertragung abwarten.
3. **Sicherung, PDF und Excel → Sicherung wiederherstellen** öffnen. Die gewünschte .mdbak auswählen und das damalige Sicherungspasswort direkt am Gerät eingeben. Dateistand und Zielgerät vor **Ersetzen** nochmals prüfen.
4. Nach der Erfolgsmeldung das aktive Fahrzeug neu auswählen. Fahrzeuganzahl, Gesamtstand, letzte Fahrt, Zeit, Strecke, Spur und Sensorverlauf mit der Quelle vergleichen. Vorhandene Tank- und Wartungseinträge stichprobenartig prüfen.
5. OBD und Fahrzeug-Tags neu zuordnen. FIN-Zuordnung, Cockpit, Warnwerte und Serververbindungen kontrollieren. Karten, POI und Routingdaten separat laden. Genauen Standort freigeben und die Halterung nach der Montage am Zielgerät neu nullsetzen.

### Umfang und Grenzen

**Enthalten** sind Fahrzeuge, Fahrten, GPS-Punkte, Sensorsätze, Tankdaten, Ausgaben, Wartungstermine, Markierungen und gespeicherte Zuordnungen für Tankfahrten und Wartungsbelege. Der Import leert die Adapteradresse und setzt mehrere fahrzeugbezogene Einstellungen zurück.

**Separat einrichten** muss man Karten, Favoriten, API-Zugänge und App-Einstellungen, soweit sie auf dem Ziel fehlen. Die Wiederherstellung ist kein vollständiges Geräteabbild. Externe Originalbelege verbleiben in Paperless.

### Fehlersuche

- **Wartet auf Heim-WLAN und Fahrtende** – Fahrtstatus, WLAN-Namen, VPN, Standortdienst und Rechte prüfen. Danach den Auftrag erneut anstoßen.
- **Anmeldung fehlgeschlagen** – NAS-Konto, Freigabe und Ordner kontrollieren. Die App wiederholt Anmeldefehler nicht sofort. Bei E/A-Fehlern versucht sie es nach zwei und vier Sekunden erneut. Den angezeigten Arbeitsschritt und die Versuchsnummer notieren.
- **Import gesperrt** – Aufzeichnungsdienst vollständig stoppen und die Synchronisierung abwarten. Bei einem Lesefehler ursprüngliche Datei und Sicherungspasswort prüfen. Die letzte funktionierende Kopie behalten.
- **Andere Kartenansicht nach Import** – zuerst die regionalen Dateien, dann die genaue Standortberechtigung und anschließend die Kartenoptionen auf beiden Handys vergleichen.

### Dawarich und private Fahrten

Bei der Ersteinrichtung die vorausgewählte Automatik vor dem Speichern prüfen. Die Übertragung kann GPS-Punkte **aller Fahrzeuge einschließlich Privatfahrten** mit Zeit, Geschwindigkeit, Genauigkeit und Tracker-Kennung umfassen. OBD-Messreihen bleiben lokal und sind im verschlüsselten Backup enthalten. Ein Server- oder Schlüsselwechsel erfordert eine erneute Freigabe der Automatik.

Die App prüft während einer Fahrt ungefähr alle zehn Sekunden und bei Fahrtende, ob ein Versand ansteht. Mehrere Punkte werden in GeoJSON-Paketen von bis zu 100 Einträgen übertragen. Bei fehlender Unterstützung gibt es einen OwnTracks-Ausweichweg. Android, Netz und Server bestimmen den tatsächlichen Zeitpunkt. Unter **Datenschutz, Berechtigungen und Lizenzen** Berechtigungen und Fehlerberichte prüfen. Keine Passwörter, Schlüssel oder privaten Fahrtspuren in Fehlerberichte übernehmen.

---

## Spurfalke 05 · Entwicklung, Build, Testprotokoll und Projektwiederaufbau

[BookStack-Seite](https://wiki.mlautner.at/link/504)

**0.9.26 LAB · 26.12.2026**   |   [Alle fünf Handbuchseiten](https://wiki.mlautner.at/books/fahr-fahrzeuge/chapter/spurfalke-morli-drive-handbuch-und-betrieb)

**Referenzstand** · [MorliDrive auf GitHub · Commit e53501f](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/tree/e53501fae4678076a95ee35aa93116b9a1fa90a7) · Branch `develop/0.9.26` · Version `0.9.26-lab` · Code 40. Galaxy A71 (SM-A715F) und A53 (SM-A536B) erhielten dieselbe geprüfte Test-APK als Update.

### Architektur und Datenfluss

| Aufgabe | Quellcode unter app/src/main/java/at/mlautner/morlidrive |
| --- | --- |
| Oberfläche | MainActivity, Cockpit97, SpeedDial und Comfort verbinden Profile, Tacho, Kartenansicht und Fahrzeugfunktionen. |
| Messung | DriveService empfängt GPS. ObdClient und ObdCodec liefern unabhängig Fahrzeugwerte. TripEngine entscheidet über Start, Distanz und Ende. Ein OBD-Ereignis erzeugt keinen GPS-Punkt. |
| Darstellung | MapMode filtert den Kurs. MapScene führt die Kamera nach. MountCompass und StandstillZero liefern die montageabhängige Richtung. MotionOptions steuert Übergänge. |
| Navigation | MapPacks verwaltet regionale Dateien. LocalRoute, RouteChoice, Guidance und GpxTour verarbeiten Strecken und Hinweise. RouteMotion unterstützt die Anzeige bei Empfangslücken. |
| Daten und Austausch | Store verwaltet SQLite in drive.db. vehicles → trips → points → samples verbindet Fahrzeuge, Fahrten, Punkte und Messreihen. SyncJob, PaperJob und NasJob übernehmen getrennte Hintergrundaufgaben. |

Archive97 steuert Dateiauswahl und Bestätigung. Backup97 schreibt zehn Tabellen in ein komprimiertes Archiv mit einer Grenze von 32 MiB für die komprimierten Nutzdaten. Es verwendet AES-256-GCM mit zufälligem Salt und IV sowie PBKDF2-HMAC-SHA256 mit 600.000 Durchläufen. Ab 0.9.22 bleiben SQLite-REAL-Werte mit Double-Genauigkeit erhalten. Frühere Rundungen in alten Archiven lassen sich beim Import nicht rückgängig machen.

### Projekt vom NAS wieder aufbauen

Am PC `B:\Spurfalke\2026-12-26_0.9.26` öffnen. APK, Git-Bundle und Quellarchiv anhand von `SHA256SUMS.txt` prüfen. Unter PowerShell beispielsweise `Get-FileHash .\Spurfalke-0.9.26-Test.apk -Algorithm SHA256` verwenden. Das Bundle in einen leeren Arbeitsordner kopieren und dort den Klon anlegen.

```
git clone -b develop/0.9.26 Spurfalke-0.9.26.bundle MorliDrive
git -C MorliDrive bundle verify ../Spurfalke-0.9.26.bundle
cd MorliDrive
git rev-parse HEAD
```

Erwartet wird `e53501fae4678076a95ee35aa93116b9a1fa90a7`. Für ein Update aus einem neuen Build wird der bisherige lokale Signaturschlüssel benötigt. Private Schlüssel, Kartendownloads und die persönliche Fahrtdatenbank sind getrennt zu verwalten.

### Bauen, testen und installieren

JDK 17, Gradle 8.9, Android SDK 35 und Platform Tools bereitstellen. Die App hat minSdk 26 und targetSdk 35. Für regionale Tests die Umgebungsvariablen `MORLI_TEST_ROUTER` auf das Verzeichnis mit Routingdateien sowie `MORLI_TEST_POI` und `MORLI_TEST_AUSTRIA` auf die österreichische POI- und Kartendatei setzen.

```
gradle :app:hostTests :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug -PparallelLab
adb devices -l
```

**Variante vor der Installation prüfen.** Mit `-PparallelLab` entsteht `at.mlautner.morlidrive.preview`. Ein gewöhnlicher Debug-Build endet auf `.recovered`. Die Basispaketkennung lautet `at.mlautner.morlidrive`. Diese Varianten haben getrennte Datenbestände.

Fahrt abschließen, App-Daten sichern und Gerät anhand der ADB-Liste bestimmen. Signatur, Paketkennung und Version der APK prüfen. GERÄT durch die jeweilige Seriennummer ersetzen. Bei zwei angeschlossenen Handys die Schritte einzeln ausführen.

```
adb -s GERÄT install -r app/build/outputs/apk/debug/app-debug.apk
adb -s GERÄT shell dumpsys package at.mlautner.morlidrive.preview
adb -s GERÄT shell pm path at.mlautner.morlidrive.preview
```

Bei abweichender Signatur abbrechen und die passende signierte APK suchen. Eine Deinstallation kann die lokalen Daten entfernen. Nach erfolgreichem Update die installierte base.apk per SHA-256 mit der Quelldatei vergleichen. App öffnen und Fahrzeugbestand, letzte Fahrt sowie Kartenansicht prüfen.

### Messprotokoll vom 26.12.2026

Die Messungen stammen aus unterschiedlichen Entwicklungsständen. Für den Gerätevergleich lief dieselbe 51-Sekunden-Simulation im Querformat mit Kurven und Kreisverkehr. Die gemeldeten Android-Bilder pro Sekunde und tatsächliche Positionsänderungen sind getrennte Größen.

| Stand | Prüfung und Befund |
| --- | --- |
| 0.9.13–0.9.16 | Umbenennung in Spurfalke, getrennte Testvariante, sofortiger OBD-Start, Kilometerabgleich, Halterung, Kurvenfilter, Akkuanzeige und geglättetes OBD-Tempo. [Vergleich der zwölf Fahrten](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/blob/e53501fae4678076a95ee35aa93116b9a1fa90a7/docs/Kreisverkehr-0.9.16.md). |
| 0.9.17–0.9.21 | Kompaktere Querformatleiste, schmalere rechte Spalte, gestapelter Doppeltacho, Tunnelhilfe, virtueller Tank, Wärme- und Displayschutz sowie NAS-Automatik. Beim ersten automatischen Test schlug ein Upload fehl. Die Wiederholung gelang. Die Ursache blieb offen. |
| 0.9.22 | A71 → NAS → A53 mit zwei simulierten Fahrten. Nach dem Import stimmten 302 GPS-Punkte und 302 Sensorzeilen überein. Maximale Positionsabweichung 0 m. OBD-Adresse absichtlich entfernt. Die fünf Österreich-Dateien wurden separat kopiert. |
| 0.9.23 | Maximaler Restwinkel vor dem nächsten GPS-Wert auf beiden Geräten von 12,30° auf 1,18° reduziert. Mittlerer Rückstand im Kreisverkehr auf dem A71 von 14,20° auf 5,41° und auf dem A53 von 14,07° auf 5,17°. Kein Sprung zum 60-m-Ausreißer. |
| 0.9.24 | A71 mit weniger wiederholten Layoutberechnungen. In den ersten 11,5 Sekunden sank die summierte Layoutzeit im Mittel von 272 auf 64 ms. Die frühere 66,6-ms-Pause war bereits vor der Änderung nicht reproduzierbar. Im Nachtest maximal 33,3 ms zwischen Animationsschritten. |
| 0.9.25 | Nach Entfernen der 16-ms-Sperre auf dem A53 im Mittel 109,4 statt 54,7 Positionsänderungen pro Sekunde. Im Kreisverkehr 119,6 Android-Bildberichte pro Sekunde und maximal 0,63° je Drehschritt. Beim Anfahren zwei Frames über 50 ms, maximal 52,85 ms. A71 im gesamten Lauf 57,4 statt 56,6 Bildberichte pro Sekunde. |
| 0.9.26 | 107 Unit-Tests ohne Fehler oder Auslassung. Lint meldete 0 Fehler und 80 Warnungen. Der Standabgleich wurde mit echten Sensoren in separaten Testkopien auf beiden Geräten geprüft. GPS-Abgleich im Unit-Test. Die endgültige Montage blieb unkalibriert. |

### Offene Abnahme im Fahrzeug

1. Beide Geräte fest montieren, gleiche Kartenregion, Ausrichtung, Neigung, Zoom und Übergangszeiten wählen. Im Stand nullsetzen. Für getrennte OBD-Tests jeweils nur ein Gerät mit dem Adapter verbinden.
2. Die gleiche Strecke mit Gerade, Kurve, Kreisverkehr und Halt fahren. Erst nach dem Anhalten GPS-Abgleich, Rückdrehen, Positionssprünge und gespeicherte Spur vergleichen. Bei Bedarf Gerät, Version, Zeitpunkt und Empfangslage protokollieren.
3. Am realen Fahrzeug Verfügbarkeit von Gesamtstand, Tankwert und FIN prüfen. Bei geeignetem Tunnel die Anzeige mit aktiver Route getrennt von der aufgezeichneten Spur beurteilen.
4. Nach Fahrtende die neue NAS-Datei prüfen. Einen weiteren Restore mit Tank-, Wartungs- und Markierungsdaten in einer separaten Testinstallation durchführen. Die bisherigen Fahrtsimulationen belegen diese Datengruppen nicht vollständig.

**Nachweise** liegen je Versionsstand unter `B:\Spurfalke`. Für den Bildzeitvergleich dient `2026-12-26_0.9.25\Bildzeiten-A53-A71.zip`. Für 0.9.26 sind Testbericht, Lint-Bericht, Nullpunkt-Sensortest, Quellstand, Git-Bundle, APK und Prüfsummen im Versionsordner abgelegt.

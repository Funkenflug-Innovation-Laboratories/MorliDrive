# Kurven und Kreisverkehr · Spurfalke 0.9.15

26.12.2026 · Ausgangsstand 25346a4. Reproduzierbar mit Gradle 8.9, Android SDK 35 und JDK 17.

    gradle :app:testDebugUnitTest --tests "*RoundReplayTest" -PparallelLab

Die zwölf Läufe kombinieren drei Kreisradien, feste Zoomstufe oder simulierte Navi-Zoomwechsel sowie saubere oder gestörte Messungen. Nach einer Rechts- und einer Linkskurve folgen Einfahrt, 270° Kreisfahrt, Ausfahrt und Stillstand. GPS liefert 1 Hz, die simulierte Halterung 20 Hz. Die Kamera wird mit 60 Bildern pro Sekunde, 950 ms Schwenkzeit und 650 ms Drehzeit modelliert. Die Testfahrt mit Störungen enthält eine umgekehrte Kursmeldung, drei Positionsfehler (500 m, 18 m und 24 m) und Rauschen im Stand.

Verwendet werden die App-Klassen MapMode.Course und Camera, die Kalibrierung, Projektion und Mischung aus MountCompass sowie MapScene.Axis und stableZoom. Zeitablauf, Sensordaten, automatische Zoomzeitpunkte und Kamerabewegung sind nachgebildet. Keine Android-Grafikmessung, keine echte Routeneinrastung und keine Aussage über reale Magnetstörungen oder Bildrate.

| Radius und Tempo | Maximaler Richtungsfehler ohne Störung | Mit Störung |
|---|---:|---:|
| 15,3 m bei 21,6 km/h | 13,7° | 13,8° |
| 11,5 m bei 21,6 km/h | 12,1° | 54,5° |
| 5,1 m bei 14,4 km/h | 29,5° | 179,7° |

Bei fester Zoomstufe bewegte sich die Kartenmitte um maximal 0,211 m pro simuliertem Bild. Die Kamera verwarf alle drei Ausreißer. Beim Zoomwechsel setzt MapScene.move den Mittelpunkt direkt auf die aktuelle Position. Dadurch entstanden bis zu 6 m Versatz ohne Störung und 11,694 m mit Störung. Im engen Kreis bei Sekunde 35 wurde der 24-m-Fehler für die Kamera abgewiesen, aber die getrennte Kursberechnung kippte. Bei mehr als 115° entfällt die Drehanimation. Im Modell sprang der Pfeil um 126,53°. Der Test prüft robuste Teilfunktionen und protokolliert die offenen Fehler separat.

Die Dateien app/build/replay-<Kreiszeit>-<Autozoom>-<Störung>.csv enthalten in Reihenfolge Sekunden, Soll-Ost und Soll-Nord in Metern, Kamera-Ost und Kamera-Nord in Metern, Sollkurs, Pfeilwinkel mit Sensoren, Pfeilwinkel nur GPS in Grad und Zoomstufe. Winkel sind zyklisch zu vergleichen.

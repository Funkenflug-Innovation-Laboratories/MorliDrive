# Vergleich der Kurvenfahrten mit 0.9.16

Stand 26.12.2026. Gleiche zwölf Szenarien und Zeitauflösung wie im [Ausgangstest](Kreisverkehr-0.9.15.md). Die neue Simulation verwendet dieselbe Entscheidung über den Zoom-Mittelpunkt und dieselbe zeitlich begrenzte Sensorüberbrückung wie die App. Alle Positionsausreißer wurden von der Kamera verworfen. Bei den fünf Zoomwechseln pro Navigationslauf gab es keinen zusätzlichen Positionsversatz gegenüber der Fahrt bei festem Zoom.

| Messung mit kalibrierter Halterung | 0.9.15 | 0.9.16 |
|---|---:|---:|
| Größter Schritt des Kartenmittelpunkts pro Bild, Navigation mit Ausreißern | 11,694 m | 0,211 m |
| Größte Pfeildrehung pro Bild, enger Kreis mit Ausreißern | 126,53° | 0,76° |
| Größter Richtungsfehler, enger Kreis mit Ausreißern | 179,7° | 17,7° |
| Größter Richtungsfehler, mittlerer Kreis mit Ausreißern | 54,5° | 12,4° |
| Größter Richtungsfehler, weiter Kreis mit Ausreißern | 13,8° | 13,6° |

In der Kreisfahrt ab 0,7 Sekunden nach Einfahrt gab es mit Sensorunterstützung keine gemessene Gegendrehung oder Pause. Beim reinen GPS-Vergleich kann der angezeigte Kurs im engsten Kreis nach einem verworfenen Standort bis zu 98° nachlaufen. Die Kalibrierung muss am fest montierten Handy aktiviert werden. Die Zoomstufe selbst wechselt weiter diskret.

Testaufruf im Projektordner mit Gradle 8.9, JDK 17 und Android SDK 35

    gradle :app:testDebugUnitTest --tests "*RoundReplayTest" -PparallelLab

Die Simulation prüft die App-Logik mit synthetischen Messungen. Reale Sensorstörungen, Grafikleistung, Kartenprojektion auf ein konkretes Straßennetz sowie die Reaktion des Steuergeräts erfordern einen separaten Praxistest.

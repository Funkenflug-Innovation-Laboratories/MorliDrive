# Spurfalke für iPhone · 0.1

Das Xcode-Projekt Spurfalke.xcodeproj unterstützt iOS 17 und neuer. Als Ziel ein simuliertes iPhone wählen und die App starten. Für ein physisches Gerät in Xcode unter Signing & Capabilities das eigene Team wählen. Das Modellverzeichnis liegt unter vehicles/catalog.json im Repository.

Das Cockpit zeigt bei Freigabe das GPS-Tempo im Vordergrund. Im Profil werden Kilometerstand, Tageszähler seit der Volltankung, Volumen und Durchschnittsverbrauch manuell gepflegt. Ohne Verbrauch gibt es keine Restmengenanzeige. Ein lokaler Modellvorschlag ist für passende europäische Golf-VII-FINs verfügbar. Die manuell eingegebene FIN bleibt nur temporär im Eingabefeld. Bei GTD, GTE, TGI, Elektroantrieb und Sondervarianten die Angaben am Fahrzeug prüfen.

Die Adaptersuche verwendet Core Bluetooth für eine kurze Suche nach passenden BLE-Namen. Eine erkannte Anzeige beweist noch keine Unterstützung des Adapters. Vor der ersten echten Fahrzeugabfrage die GATT-Dienste und Eigenschaften des Geräts verifizieren. Bluetooth Classic über Android-SPP lässt sich nicht unmittelbar übernehmen. Die App hat noch keine Live-OBD-Verbindung, Hintergrundfahrten oder Routenführung.

Die GitHub-Prüfung umfasst Swift-Tests, Simulator-Build, Startprüfung und ein Bildschirmfoto. Swift-Tests sind mit swift test --package-path ios auch separat möglich.

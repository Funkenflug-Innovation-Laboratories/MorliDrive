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
- Under **Einstellungen → Dawarich**, save the HTTPS base URL and API key. The key is encrypted by Android Keystore and tied to the saved server. The send action transfers up to 100 locally unsynced points using the OwnTracks API. Use a single tracker per trip. Points are marked sent after a successful response. A timeout after server acceptance can still cause duplicates. The reverse proxy should redact the API key from URL logs.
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

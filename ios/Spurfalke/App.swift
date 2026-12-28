import SwiftUI
import CoreLocation
import CoreBluetooth

@main struct SpurfalkeApp: App {
    var body: some Scene {
        WindowGroup { Cockpit().preferredColorScheme(.dark).tint(.cyan) }
    }
}

final class Speed: NSObject, ObservableObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    @Published var value: Double?
    @Published var status = "GPS aus"
    @Published var active = false

    override init() {
        super.init()
        manager.delegate = self
        manager.activityType = .automotiveNavigation
        manager.desiredAccuracy = kCLLocationAccuracyBestForNavigation
    }
    func start() {
        active = true
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways:
            status = "Suche GPS …"
            manager.startUpdatingLocation()
        default: stop(); status = "Standortzugriff fehlt"
        }
    }
    func stop() {
        manager.stopUpdatingLocation()
        active = false; value = nil; status = "GPS aus"
    }
    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        if active && manager.authorizationStatus != .notDetermined { start() }
    }
    func locationManager(_ manager: CLLocationManager, didUpdateLocations fixes: [CLLocation]) {
        guard active else { return }
        guard let f = fixes.last, f.speed >= 0, (0...35).contains(f.horizontalAccuracy),
              abs(f.timestamp.timeIntervalSinceNow) < 5 else {
            value = nil; status = "Warte auf GPS"; return
        }
        value = f.speed * 3.6
        status = "GPS ±\(Int(f.horizontalAccuracy)) m"
        let stamp = f.timestamp
        DispatchQueue.main.asyncAfter(deadline: .now()+5) { [weak self] in
            guard let self, self.active, (self.manager.location?.timestamp ?? stamp) <= stamp else { return }
            self.value = nil; self.status = "Warte auf GPS"
        }
    }
    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        value = nil; status = "GPS nicht verfügbar"
    }
}

final class AdapterSearch: NSObject, ObservableObject, CBCentralManagerDelegate {
    private var central: CBCentralManager?
    private var scanning = false
    @Published var status = "Suche nur auf Anfrage"
    @Published var names = Set<String>()
    func search() {
        names.removeAll(); scanning = true
        if let c = central { centralManagerDidUpdateState(c) }
        else { central = CBCentralManager(delegate: self, queue: .main) }
    }
    func stop() {
        scanning = false
        if central?.isScanning == true { central?.stopScan() }
        status = names.isEmpty ? "Kein passender BLE-Name gefunden" : "Suche beendet"
    }
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        guard scanning else { return }
        if central.state == .unknown || central.state == .resetting { return }
        guard central.state == .poweredOn else { status = "Bluetooth und Freigabe prüfen"; return }
        central.scanForPeripherals(withServices: nil)
        status = "Suche 10 Sekunden …"
        DispatchQueue.main.asyncAfter(deadline: .now()+10) { [weak self] in self?.stop() }
    }
    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral,
                        advertisementData: [String : Any], rssi RSSI: NSNumber) {
        let name = advertisementData[CBAdvertisementDataLocalNameKey] as? String ?? peripheral.name ?? ""
        if ["obd","vlink","vgate","elm327","icar"].contains(where: { name.lowercased().contains($0) }) {
            names.insert(name)
        }
    }
}

struct Cockpit: View {
    @StateObject private var speed = Speed()
    @StateObject private var ble = AdapterSearch()
    @Environment(\.scenePhase) private var phase
    @AppStorage("name") private var name = ""
    @AppStorage("odometer") private var odometer = ""
    @AppStorage("capacity") private var capacity = ""
    @AppStorage("rate") private var rate = ""
    @AppStorage("distance") private var distance = ""
    @AppStorage("model") private var model = ""
    @State private var vin = ""
    @State private var pending: VehicleModel?
    private let catalog: [VehicleModel] = {
        guard let url = Bundle.main.url(forResource: "catalog", withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return [] }
        return (try? JSONDecoder().decode([VehicleModel].self, from: data)) ?? []
    }()
    private var tank: Tank? {
        Tank(capacity: Tank.number(capacity), rate: Tank.number(rate), distance: Tank.number(distance))
    }
    private func numeric(_ title: String, _ text: Binding<String>) -> some View {
        LabeledContent(title) {
            TextField("Offen", text: text).multilineTextAlignment(.trailing).keyboardType(.decimalPad)
        }
    }
    private func apply(_ vehicle: VehicleModel) {
        capacity = String(Int(vehicle.litres)); model = vehicle.model; vin = ""
    }
    var body: some View {
        TabView {
            NavigationStack {
                ScrollView {
                    VStack(spacing: 20) {
                        Label(name.isEmpty ? "Mein Fahrzeug" : name, systemImage: "car.fill")
                            .font(.headline).foregroundStyle(.cyan)
                        VStack(spacing: 4) {
                            Text(speed.value.map { String(Int($0.rounded())) } ?? "–")
                                .font(.system(size: 88, weight: .semibold, design: .rounded)).monospacedDigit()
                            Text("km/h").foregroundStyle(.secondary)
                            Text(speed.status).font(.footnote)
                        }.frame(maxWidth: .infinity).padding().background(.thinMaterial, in: RoundedRectangle(cornerRadius: 28))
                        Button(speed.active ? "GPS stoppen" : "GPS starten") {
                            if speed.active { speed.stop() } else { speed.start() }
                        }.buttonStyle(.borderedProminent)
                        if !odometer.isEmpty { LabeledContent("Gesamt", value: odometer + " km") }
                        if let t = tank {
                            ProgressView(value: t.percent, total: 100).tint(.mint)
                            LabeledContent("Tank geschätzt", value: String(format: "%.0f %% · %.1f l", t.percent, t.litres))
                        } else { Text("Tankvolumen, Tageszähler und Verbrauch im Profil ergänzen.").foregroundStyle(.secondary) }
                    }.padding()
                }.navigationTitle("Spurfalke")
            }.tabItem { Label("Fahren", systemImage: "speedometer") }
            NavigationStack {
                Form {
                    Section("Fahrzeug") {
                        TextField("Name", text: $name)
                        numeric("Gesamt in km", $odometer)
                        if !model.isEmpty { Text(model) }
                    }
                    Section("Seit der Volltankung") {
                        numeric("Tankvolumen in l", $capacity)
                        numeric("Tageszähler in km", $distance)
                        numeric("Verbrauch in l/100 km", $rate)
                        Text("Kilometerstände werden manuell gepflegt.").font(.footnote)
                    }
                    Section("Modell finden") {
                        SecureField("FIN optional eingeben", text: $vin).textInputAutocapitalization(.characters)
                            .autocorrectionDisabled().onDisappear { vin = "" }
                        if let id = VehicleModel.suggestion(for: vin), let match = catalog.first(where: { $0.id == id }) {
                            Text("Vorschlag · \(match.model)").foregroundStyle(.mint)
                        }
                        ForEach(catalog) { v in
                            Button { pending = v } label: {
                                VStack(alignment: .leading) {
                                    Text("\(v.model) · \(Int(v.litres)) l")
                                    Text(v.variant).font(.caption).foregroundStyle(.secondary)
                                }
                            }
                        }
                        Text("Die FIN wird nur lokal verglichen und nicht gespeichert. Die genaue Ausstattung prüfen.").font(.footnote)
                    }
                }.scrollDismissesKeyboard(.interactively).navigationTitle("Profil")
                .alert(item: $pending) { v in
                    Alert(title: Text(v.model), message: Text("Tankvolumen auf \(Int(v.litres)) l setzen?"),
                          primaryButton: .default(Text("Übernehmen")) { apply(v) }, secondaryButton: .cancel(Text("Zurück")))
                }
            }.tabItem { Label("Profil", systemImage: "car") }
            NavigationStack {
                Form {
                    Section("Bluetooth Low Energy") {
                        Button("Adapter in der Nähe suchen") { ble.search() }
                        Text(ble.status)
                        ForEach(ble.names.sorted(), id: \.self) { Text($0) }
                        Text("Die Suche filtert nach Gerätenamen. Ein Treffer bestätigt keine OBD-Verbindung. Dieser Prototyp sendet keine Fahrzeugbefehle.").font(.footnote)
                    }
                }.navigationTitle("Adapter").onDisappear { ble.stop() }
            }.tabItem { Label("Adapter", systemImage: "antenna.radiowaves.left.and.right") }
        }.onChange(of: phase) { _, next in
            if next != .active { vin = "" }
            if next == .background { speed.stop(); ble.stop() }
        }
    }
}

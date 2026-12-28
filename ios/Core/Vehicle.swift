import Foundation

struct VehicleModel: Codable, Identifiable {
    let id, model, variant: String
    let litres: Double
    let source: URL

    static func suggestion(for vin: String) -> String? {
        let v = vin.uppercased()
        guard v.range(of: "^WVWZZZAUZ[A-HJ-NPR-Z0-9]{2}[0-9]{6}$", options: .regularExpression) != nil,
              let serial = Int(v.suffix(6)) else { return nil }
        return serial >= 500000 ? "golf7-variant" : "golf7"
    }
}

struct Tank {
    let litres: Double
    let percent: Double
    init?(capacity: Double?, rate: Double?, distance: Double?) {
        guard let c = capacity, let r = rate, let d = distance,
              (0...2000).contains(c), c > 0, (0...200).contains(r), r > 0,
              (0...20000).contains(d) else { return nil }
        litres = max(0, c - d*r/100)
        percent = litres/c*100
    }
    static func number(_ value: String) -> Double? {
        Double(value.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: ",", with: "."))
    }
}

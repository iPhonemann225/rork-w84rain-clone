import Foundation
import CoreLocation
import Observation

@Observable
final class AppModel: NSObject, CLLocationManagerDelegate {
    var places: [Place] = []
    var selectedID: String = ""
    var forecasts: [String: Forecast] = [:]
    var failed: Set<String> = []
    var imperial: Bool = UserDefaults.standard.object(forKey: "imperial") as? Bool ?? true {
        didSet {
            UserDefaults.standard.set(imperial, forKey: "imperial")
            forecasts = [:]
            Task { await refreshAll() }
        }
    }

    var fahrenheit: Bool = UserDefaults.standard.object(forKey: "fahrenheit") as? Bool ?? true {
        didSet {
            UserDefaults.standard.set(fahrenheit, forKey: "fahrenheit")
            forecasts = [:]
            Task { await refreshAll() }
        }
    }

    private let manager = CLLocationManager()
    private var here: Place?

    var selected: Place? { places.first { $0.id == selectedID } ?? places.first }
    var forecast: Forecast? { selected.flatMap { forecasts[$0.id] } }

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
        if let data = UserDefaults.standard.data(forKey: "saved"),
           let saved = try? JSONDecoder().decode([Place].self, from: data) {
            places = saved
        }
        if places.isEmpty { places = [.newYork] }
        selectedID = UserDefaults.standard.string(forKey: "selected") ?? places[0].id
        if selected == nil { selectedID = places[0].id }
        requestLocation()
        Task { await refreshAll() }
    }

    func requestLocation() {
        switch manager.authorizationStatus {
        case .notDetermined: manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways: manager.requestLocation()
        default: break
        }
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        if manager.authorizationStatus == .authorizedWhenInUse || manager.authorizationStatus == .authorizedAlways {
            manager.requestLocation()
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let loc = locations.last else { return }
        Task { await setHere(loc) }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}

    private func setHere(_ loc: CLLocation) async {
        var name = "My Location"
        if let pm = try? await CLGeocoder().reverseGeocodeLocation(loc).first {
            name = pm.locality ?? pm.name ?? name
        }
        let p = Place(id: "here", name: name, latitude: loc.coordinate.latitude,
                      longitude: loc.coordinate.longitude, isCurrentLocation: true)
        let wasFirstLaunch = here == nil && !places.contains { $0.isCurrentLocation }
        here = p
        places.removeAll { $0.isCurrentLocation || $0.id == Place.newYork.id }
        places.insert(p, at: 0)
        if wasFirstLaunch || selectedID == Place.newYork.id { selectedID = p.id }
        persist()
        forecasts["here"] = nil
        await refresh(p)
    }

    func refreshAll() async {
        await withTaskGroup(of: Void.self) { g in
            for p in places { g.addTask { await self.refresh(p) } }
        }
    }

    func refresh(_ p: Place) async {
        do {
            let f = try await W84RainService.fetch(place: p, imperial: imperial, fahrenheit: fahrenheit)
            forecasts[p.id] = f
            failed.remove(p.id)
        } catch {
            failed.insert(p.id)
        }
    }

    func select(_ p: Place) {
        selectedID = p.id
        UserDefaults.standard.set(p.id, forKey: "selected")
    }

    func add(_ p: Place) {
        if !places.contains(where: { $0.id == p.id }) { places.append(p) }
        persist()
        select(p)
        Task { await refresh(p) }
    }

    func remove(_ p: Place) {
        guard places.count > 1 else { return }
        places.removeAll { $0.id == p.id }
        if selectedID == p.id { select(places[0]) }
        persist()
    }

    private func persist() {
        UserDefaults.standard.set(try? JSONEncoder().encode(places), forKey: "saved")
        UserDefaults.standard.set(selectedID, forKey: "selected")
    }
}

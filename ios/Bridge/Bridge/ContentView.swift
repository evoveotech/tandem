import SwiftUI

@main
struct BridgeApp: App {
    @StateObject private var ble = BleServer()
    @StateObject private var ring = RingController()
    @StateObject private var camera = CameraController()
    private let health = HealthStore()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(ble)
                .environmentObject(ring)
                .environmentObject(camera)
                .onAppear { wire() }
        }
    }

    private func wire() {
        camera.prepare()
        ble.onHealthPacket = { type, date, value in
            Task {
                try? await health.authorize()
                switch type {
                case .heartRate: try? await health.saveHeartRate(value, at: date)
                case .steps: try? await health.saveSteps(value, at: date)
                }
            }
        }
        ble.onCommand = { cmd in
            switch cmd {
            case .ringPhone: ring.start()
            case .stopRing: ring.stop()
            case .takePhoto: camera.shoot()
            case .requestBattery: ble.sendStatus(StatusPayload.battery())
            }
        }
    }
}

struct ContentView: View {
    @EnvironmentObject var ble: BleServer
    @EnvironmentObject var ring: RingController
    @EnvironmentObject var camera: CameraController

    var body: some View {
        NavigationStack {
            List {
                Section("Link") {
                    LabeledContent("Bluetooth", value: ble.state == .poweredOn ? "On" : "Off")
                    LabeledContent("Advertising", value: ble.advertising ? "Yes" : "No")
                    LabeledContent("Watch", value: ble.watchConnected ? "Connected" : "Waiting")
                }
                if ring.ringing {
                    Section {
                        Button("Stop ringing", role: .destructive) { ring.stop() }
                    }
                }
                if let img = camera.lastShot {
                    Section("Last photo") {
                        Image(uiImage: img).resizable().scaledToFit().frame(height: 120)
                    }
                }
                Section("Log") {
                    ForEach(ble.log, id: \.self) { Text($0).font(.caption) }
                }
            }
            .navigationTitle("Bridge")
        }
    }
}

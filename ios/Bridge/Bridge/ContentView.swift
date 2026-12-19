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
        Task { await ArtworkFetcher.requestAuthorization() }
        ble.onHealthPacket = { type, start, end, value in
            Task {
                try? await health.authorize()
                try? await health.save(type: type, start: start, end: end, value: value)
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

    private var linked: Bool { ble.state == .poweredOn && ble.watchConnected }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack(spacing: 14) {
                        ZStack {
                            Circle()
                                .fill(linked ? Color.green.opacity(0.15) : Color.gray.opacity(0.15))
                                .frame(width: 54, height: 54)
                            Image(systemName: "applewatch")
                                .font(.system(size: 26))
                                .foregroundStyle(linked ? .green : .secondary)
                        }
                        VStack(alignment: .leading, spacing: 3) {
                            Text(linked ? "Watch connected" : "Waiting for watch")
                                .font(.headline)
                            Text(ble.state == .poweredOn
                                 ? (ble.advertising ? "Advertising — keep this app open" : "Bluetooth on, not advertising")
                                 : "Turn Bluetooth on")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Circle()
                            .fill(linked ? .green : ble.state == .poweredOn ? .orange : .red)
                            .frame(width: 10, height: 10)
                    }
                    .padding(.vertical, 6)
                }

                Section("Health sync") {
                    Label("Steps, distance & floors", systemImage: "figure.walk")
                    Label("Heart rate & calories", systemImage: "heart.fill")
                        .foregroundStyle(.red)
                    Label("Sleep detection", systemImage: "bed.double.fill")
                    Text("Data flows automatically while the watch and this app are connected.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                if ring.ringing {
                    Section {
                        Button(role: .destructive) { ring.stop() } label: {
                            Label("Stop ringing", systemImage: "bell.slash.fill")
                                .frame(maxWidth: .infinity)
                        }
                    }
                }

                if let img = camera.lastShot {
                    Section("Last photo") {
                        Image(uiImage: img)
                            .resizable().scaledToFit()
                            .frame(maxHeight: 160)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                }

                Section("Activity") {
                    ForEach(ble.log, id: \.self) { line in
                        Text(line)
                            .font(.system(.caption2, design: .monospaced))
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .navigationTitle("Bridge")
        }
        .tint(.cyan)
    }
}

import SwiftUI

@main
struct TandemApp: App {
    @StateObject private var ble: BleServer
    @StateObject private var ring: RingController
    @StateObject private var camera: CameraController
    private let health: HealthStore
    private let focus = FocusMonitor()

    init() {
        // Eager so the peripheral manager exists before CoreBluetooth hands
        // us a pending restored-state event on background relaunch.
        let server = BleServer()
        let ringer = RingController()
        let cam = CameraController()
        let healthStore = HealthStore()
        health = healthStore
        _ble = StateObject(wrappedValue: server)
        _ring = StateObject(wrappedValue: ringer)
        _camera = StateObject(wrappedValue: cam)
        // Data lanes must be wired at launch — on a background relaunch the
        // view never appears, so onAppear wiring would drop health packets.
        server.onHealthPacket = { type, start, end, value in
            Task {
                try? await healthStore.authorize()
                try? await healthStore.save(type: type, start: start, end: end, value: value)
            }
        }
        server.onCommand = { cmd in
            switch cmd {
            case .ringPhone: ringer.start()
            case .stopRing: ringer.stop()
            case .takePhoto: cam.shoot()
            case .requestBattery: server.sendStatus(StatusPayload.battery())
            }
        }
        server.onReply = { service, recipient, text in
            Replier.send(service: service, recipient: recipient, text: text)
        }
        // Focus sync: [0x02, 0/1] on the status channel — pushed on change
        // and immediately whenever the watch (re)subscribes.
        focus.onState = { focused in
            server.sendStatus(Data([0x02, focused ? 1 : 0]))
        }
        server.onStatusSubscribed = { [focus] in
            focus.pushNow()
        }
        focus.start()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(ble)
                .environmentObject(ring)
                .environmentObject(camera)
                .onAppear { wire() }
        }
    }

    /// UI-time only: camera prep + Apple Music permission for artwork.
    /// Data wiring lives in init() so background relaunches keep working.
    private func wire() {
        camera.prepare()
        Replier.requestAuthorization()
        Task { await ArtworkFetcher.requestAuthorization() }
        if !ProcessInfo.processInfo.arguments.contains("-uiTestsSkipAuth") {
            Task { try? await health.authorize() }
        }
    }
}

// MARK: - Design tokens (mirror the watch's glass theme)

private enum Theme {
    static let bg = Color.black
    static let accent = Color(red: 0.10, green: 0.76, blue: 0.90)   // watch cyan
    static let ok = Color(red: 0.29, green: 0.87, blue: 0.50)
    static let warn = Color(red: 0.97, green: 0.44, blue: 0.44)
    static let muted = Color(red: 0.60, green: 0.65, blue: 0.71)
    static let cardCorner: CGFloat = 22
}

/// Frosted iOS-material card — the same liquid-glass language as the watch.
private struct GlassCard<Content: View>: View {
    let content: Content
    init(@ViewBuilder _ content: () -> Content) { self.content = content() }
    var body: some View {
        content
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: Theme.cardCorner))
            .overlay(
                RoundedRectangle(cornerRadius: Theme.cardCorner)
                    .stroke(
                        LinearGradient(
                            colors: [.white.opacity(0.35), .white.opacity(0.08), .clear],
                            startPoint: .topLeading, endPoint: .bottomTrailing),
                        lineWidth: 0.8)
            )
    }
}

struct ContentView: View {
    @EnvironmentObject var ble: BleServer
    @EnvironmentObject var ring: RingController
    @EnvironmentObject var camera: CameraController

    private var linked: Bool { ble.state == .poweredOn && ble.watchConnected }

    var body: some View {
        NavigationStack {
            ZStack {
                Theme.bg.ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 14) {
                        statusCard
                        healthCard
                        if ring.ringing { ringCard }
                        if let img = camera.lastShot { photoCard(img) }
                        activityCard
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
                }
            }
            .navigationTitle("Tandem")
            .toolbarColorScheme(.dark, for: .navigationBar)
        }
        .tint(Theme.accent)
        .preferredColorScheme(.dark)
    }

    // MARK: - Cards

    private var statusCard: some View {
        GlassCard {
            HStack(spacing: 14) {
                ZStack {
                    // Status ring — same glyph language as the watch face card.
                    Circle()
                        .stroke((linked ? Theme.ok : Theme.muted).opacity(0.25), lineWidth: 4)
                    Circle()
                        .trim(from: 0, to: linked ? 1 : 0.7)
                        .stroke(linked ? Theme.ok : Theme.accent,
                                style: StrokeStyle(lineWidth: 4, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    Image(systemName: "applewatch")
                        .font(.system(size: 20, weight: .medium))
                        .foregroundStyle(linked ? Theme.ok : Theme.accent)
                }
                .frame(width: 52, height: 52)
                VStack(alignment: .leading, spacing: 3) {
                    Text(linked ? "Watch connected" : "Waiting for watch")
                        .font(.headline)
                    Text(ble.state == .poweredOn
                         ? (ble.advertising ? "Advertising — keep this app open" : "Bluetooth on, not advertising")
                         : "Turn Bluetooth on")
                        .font(.caption)
                        .foregroundStyle(Theme.muted)
                }
                Spacer()
                Circle()
                    .fill(linked ? Theme.ok : ble.state == .poweredOn ? .orange : Theme.warn)
                    .frame(width: 9, height: 9)
                    .shadow(color: (linked ? Theme.ok : .orange).opacity(0.6), radius: 4)
            }
        }
    }

    private var healthCard: some View {
        GlassCard {
            VStack(alignment: .leading, spacing: 12) {
                Label("Health sync", systemImage: "heart.fill")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Theme.warn)
                HStack(spacing: 10) {
                    healthTile("figure.walk", "Steps")
                    healthTile("ruler", "Distance")
                    healthTile("flame.fill", "Calories")
                    healthTile("bed.double.fill", "Sleep")
                }
                Text("Flows automatically from your watch into Apple Health while connected.")
                    .font(.caption2)
                    .foregroundStyle(Theme.muted)
            }
        }
    }

    private func healthTile(_ icon: String, _ label: String) -> some View {
        VStack(spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(Theme.accent)
                .frame(width: 40, height: 40)
                .background(Theme.accent.opacity(0.12), in: Circle())
                .overlay(Circle().stroke(.white.opacity(0.18), lineWidth: 0.6))
            Text(label).font(.caption2).foregroundStyle(Theme.muted)
        }
        .frame(maxWidth: .infinity)
    }

    private var ringCard: some View {
        Button(role: .destructive) { ring.stop() } label: {
            Label("Stop ringing", systemImage: "bell.slash.fill")
                .font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
        }
        .buttonStyle(.borderedProminent)
        .tint(Theme.warn)
        .clipShape(RoundedRectangle(cornerRadius: Theme.cardCorner))
    }

    private func photoCard(_ img: UIImage) -> some View {
        GlassCard {
            VStack(alignment: .leading, spacing: 10) {
                Label("Last photo", systemImage: "camera.fill")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Theme.accent)
                Image(uiImage: img)
                    .resizable().scaledToFit()
                    .frame(maxHeight: 200)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
            }
        }
    }

    private var activityCard: some View {
        GlassCard {
            VStack(alignment: .leading, spacing: 8) {
                Label("Activity", systemImage: "waveform.path.ecg")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Theme.muted)
                ForEach(ble.log.prefix(8), id: \.self) { line in
                    Text(line)
                        .font(.system(.caption2, design: .monospaced))
                        .foregroundStyle(.white.opacity(0.65))
                        .lineLimit(2)
                }
            }
        }
    }
}

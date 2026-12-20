import Combine
import CoreBluetooth
import Foundation
import UIKit

/// Hosts the Tandem GATT service on the iPhone and routes writes to handlers.
final class BleServer: NSObject, ObservableObject {
    @Published var state: CBManagerState = .unknown
    @Published var advertising = false
    @Published var watchConnected = false
    @Published var log: [String] = []

    var onHealthPacket: ((HealthPacketType, Date, Date, Double) -> Void)?
    var onCommand: ((TandemCommand) -> Void)?
    /// (service, recipient, text) — watch asked us to send a reply.
    var onReply: ((String, String, String) -> Void)?
    /// Fired when the watch subscribes to the status channel — lets
    /// producers (Focus, battery) push their current state immediately.
    var onStatusSubscribed: (() -> Void)?

    private var peripheral: CBPeripheralManager!
    private var statusChar: CBMutableCharacteristic?
    private var artworkChar: CBMutableCharacteristic?
    private var subscribedCentrals: [CBCentral] = []
    private var artworkCentrals: [CBCentral] = []
    private var pendingArtwork = Data()

    override init() {
        super.init()
        // Restore identifier: lets iOS relaunch the app into the background
        // when the watch connects/subscribes after the system killed it.
        peripheral = CBPeripheralManager(
            delegate: self, queue: nil,
            options: [CBPeripheralManagerOptionRestoreIdentifierKey: "tandem-peripheral"]
        )
    }

    private func note(_ s: String) {
        NSLog("[Tandem] %@", s)
        DispatchQueue.main.async { self.log.insert(s, at: 0); self.log = Array(self.log.prefix(60)) }
    }

    private var published = false

    private func publish() {
        guard !published else { return }
        published = true
        let health = CBMutableCharacteristic(
            type: TandemGatt.healthData,
            properties: [.write, .writeWithoutResponse],
            value: nil, permissions: [.writeEncryptionRequired])
        let command = CBMutableCharacteristic(
            type: TandemGatt.command,
            properties: [.write, .writeWithoutResponse],
            value: nil, permissions: [.writeEncryptionRequired])
        let status = CBMutableCharacteristic(
            type: TandemGatt.status,
            properties: [.read, .notify],
            value: nil, permissions: [.readEncryptionRequired])
        let artwork = CBMutableCharacteristic(
            type: TandemGatt.artwork,
            properties: [.notify],
            value: nil, permissions: [])
        artworkChar = artwork
        statusChar = status
        let service = CBMutableService(type: TandemGatt.service, primary: true)
        service.characteristics = [health, command, status, artwork]
        peripheral.add(service)
        peripheral.startAdvertising([
            CBAdvertisementDataServiceUUIDsKey: [TandemGatt.service],
            CBAdvertisementDataLocalNameKey: "Tandem-iPhone",
        ])
    }

    /// Streams a JPEG to the watch as framed notifies:
    /// each frame is [index:1][chunk...]; a single 0xFF byte terminates the image.
    private var artworkReqId = 0

    private func serveArtwork(_ query: String) {
        let parts = query.split(separator: "|", maxSplits: 1).map(String.init)
        let title = parts.first ?? ""
        let artist = parts.count > 1 ? parts[1] : ""
        pendingArtwork = Data()   // abort any in-flight stream
        artworkOffset = 0
        frameIndex = 0
        artworkReqId += 1
        let reqId = artworkReqId
        Task {
            let jpeg = await ArtworkFetcher.fetch(title: title, artist: artist)
            // A newer request arrived while fetching — drop this result.
            guard reqId == artworkReqId else { return }
            guard let jpeg else {
                note("artwork: none found")
                sendArtworkFrame(Data([0xFF]))
                return
            }
            // 0xFE header carries the query so the watch keys the image to
            // the track it belongs to, not whatever is current at end time.
            sendArtworkFrame(Data([0xFE]) + Data(query.utf8))
            pendingArtwork = jpeg
            note("artwork: \(jpeg.count) B")
            pumpArtwork()
        }
    }

    private var artworkOffset = 0
    private var frameIndex = 0
    private func pumpArtwork() {
        guard let c = artworkChar, !artworkCentrals.isEmpty else { return }
        while artworkOffset < pendingArtwork.count {
            let end = min(artworkOffset + 179, pendingArtwork.count)
            var frame = Data([UInt8(frameIndex & 0xFF)])
            frame.append(pendingArtwork.subdata(in: artworkOffset..<end))
            guard peripheral.updateValue(frame, for: c,
                                         onSubscribedCentrals: artworkCentrals)
            else { return } // queue full — isReadyToUpdateSubscribers resumes us
            frameIndex += 1
            artworkOffset = end
        }
        pendingArtwork = Data()
        artworkOffset = 0
        sendArtworkFrame(Data([0xFF]))
    }

    private func sendArtworkFrame(_ frame: Data) {
        guard let c = artworkChar, !artworkCentrals.isEmpty else { return }
        _ = peripheral.updateValue(frame, for: c, onSubscribedCentrals: artworkCentrals)
    }

    /// Push a one-byte status value to the watch (e.g. battery %).
    func sendStatus(_ bytes: Data) {
        guard let c = statusChar, !subscribedCentrals.isEmpty else { return }
        peripheral.updateValue(bytes, for: c, onSubscribedCentrals: subscribedCentrals)
    }
}

extension BleServer: CBPeripheralManagerDelegate {
    func peripheralManagerDidUpdateState(_ peripheral: CBPeripheralManager) {
        state = peripheral.state
        if peripheral.state == .poweredOn { publish() }
        NSLog("[Tandem] bt state %d", peripheral.state.rawValue)
    }

    func peripheralManagerDidStartAdvertising(_ peripheral: CBPeripheralManager, error: Error?) {
        advertising = error == nil
        if let e = error { note("advertise error: \(e.localizedDescription)") }
        else { note("advertising Tandem service") }
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           didAdd service: CBService, error: Error?) {
        if let e = error { note("add service error: \(e.localizedDescription)") }
    }

    /// iOS relaunched the app to continue peripheral work after a kill.
    /// Re-publish and recover centrals that stayed subscribed through it.
    func peripheralManager(_ peripheral: CBPeripheralManager,
                           willRestoreState dict: [String: Any]) {
        publish()
        if let services = dict[CBPeripheralManagerRestoredStateServicesKey] as? [CBMutableService] {
            for s in services {
                for ch in s.characteristics ?? [] {
                    guard let mutable = ch as? CBMutableCharacteristic else { continue }
                    let centrals = mutable.subscribedCentrals ?? []
                    if ch.uuid == TandemGatt.status { subscribedCentrals = centrals }
                    if ch.uuid == TandemGatt.artwork { artworkCentrals = centrals }
                }
            }
        }
        watchConnected = !subscribedCentrals.isEmpty || !artworkCentrals.isEmpty
        note("BLE state restored")
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           central: CBCentral,
                           didSubscribeTo characteristic: CBCharacteristic) {
        if characteristic.uuid == TandemGatt.status {
            subscribedCentrals.append(central)
            onStatusSubscribed?()
        }
        if characteristic.uuid == TandemGatt.artwork {
            artworkCentrals.append(central)
        }
        watchConnected = true
        note("watch subscribed to \(characteristic.uuid.uuidString.suffix(4))")
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           central: CBCentral,
                           didUnsubscribeFrom characteristic: CBCharacteristic) {
        subscribedCentrals.removeAll { $0 == central }
        artworkCentrals.removeAll { $0 == central }
        watchConnected = subscribedCentrals.isEmpty == false || artworkCentrals.isEmpty == false
        note("watch unsubscribed")
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           didReceiveWrite requests: [CBATTRequest]) {
        for req in requests {
            guard let data = req.value else { continue }
            switch req.characteristic.uuid {
            case TandemGatt.healthData:
                if let (t, s, e, v) = HealthPacket.decode(data) {
                    note("health \(t) = \(v)")
                    onHealthPacket?(t, s, e, v)
                }
            case TandemGatt.command:
                if data.first == 0x05, let query = String(data: data.dropFirst(), encoding: .utf8) {
                    note("artwork: \(query)")
                    serveArtwork(query)
                } else if data.first == 0x06, let payload = String(data: data.dropFirst(), encoding: .utf8) {
                    // "service|recipient|text" — relay through a Shortcut.
                    let parts = payload.split(separator: "|", maxSplits: 2,
                                              omittingEmptySubsequences: false).map(String.init)
                    if parts.count == 3 {
                        note("reply \(parts[0]) -> \(parts[1])")
                        onReply?(parts[0], parts[1], parts[2])
                    }
                } else if let first = data.first, let cmd = TandemCommand(rawValue: first) {
                    note("command \(cmd)")
                    onCommand?(cmd)
                }
            default: break
            }
            if req.characteristic.properties.contains(.write) {
                peripheral.respond(to: req, withResult: .success)
            }
        }
    }

    func peripheralManagerIsReady(toUpdateSubscribers peripheral: CBPeripheralManager) {
        pumpArtwork()
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           didReceiveRead request: CBATTRequest) {
        if request.characteristic.uuid == TandemGatt.status {
            request.value = StatusPayload.battery()
        }
        peripheral.respond(to: request, withResult: .success)
    }
}

enum StatusPayload {
    /// [0x01, batteryPercent]
    static func battery() -> Data {
        UIDevice.current.isBatteryMonitoringEnabled = true
        let level = UIDevice.current.batteryLevel
        let pct = level < 0 ? 0 : UInt8(level * 100)
        return Data([0x01, pct])
    }
}

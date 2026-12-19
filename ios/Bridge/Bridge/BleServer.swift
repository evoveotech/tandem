import Combine
import CoreBluetooth
import Foundation
import UIKit

/// Hosts the Bridge GATT service on the iPhone and routes writes to handlers.
final class BleServer: NSObject, ObservableObject {
    @Published var state: CBManagerState = .unknown
    @Published var advertising = false
    @Published var watchConnected = false
    @Published var log: [String] = []

    var onHealthPacket: ((HealthPacketType, Date, Date, Double) -> Void)?
    var onCommand: ((BridgeCommand) -> Void)?

    private var peripheral: CBPeripheralManager!
    private var statusChar: CBMutableCharacteristic?
    private var artworkChar: CBMutableCharacteristic?
    private var subscribedCentrals: [CBCentral] = []
    private var artworkCentrals: [CBCentral] = []
    private var pendingArtwork = Data()

    override init() {
        super.init()
        peripheral = CBPeripheralManager(delegate: self, queue: nil)
    }

    private func note(_ s: String) {
        NSLog("[Bridge] %@", s)
        DispatchQueue.main.async { self.log.insert(s, at: 0); self.log = Array(self.log.prefix(60)) }
    }

    private func publish() {
        let health = CBMutableCharacteristic(
            type: BridgeGatt.healthData,
            properties: [.write, .writeWithoutResponse],
            value: nil, permissions: [.writeEncryptionRequired])
        let command = CBMutableCharacteristic(
            type: BridgeGatt.command,
            properties: [.write, .writeWithoutResponse],
            value: nil, permissions: [.writeEncryptionRequired])
        let status = CBMutableCharacteristic(
            type: BridgeGatt.status,
            properties: [.read, .notify],
            value: nil, permissions: [.readEncryptionRequired])
        let artwork = CBMutableCharacteristic(
            type: BridgeGatt.artwork,
            properties: [.notify],
            value: nil, permissions: [])
        artworkChar = artwork
        statusChar = status
        let service = CBMutableService(type: BridgeGatt.service, primary: true)
        service.characteristics = [health, command, status, artwork]
        peripheral.add(service)
        peripheral.startAdvertising([
            CBAdvertisementDataServiceUUIDsKey: [BridgeGatt.service],
            CBAdvertisementDataLocalNameKey: "Bridge-iPhone",
        ])
    }

    /// Streams a JPEG to the watch as framed notifies:
    /// each frame is [index:1][chunk...]; a single 0xFF byte terminates the image.
    private func serveArtwork(_ query: String) {
        let parts = query.split(separator: "|", maxSplits: 1).map(String.init)
        let title = parts.first ?? ""
        let artist = parts.count > 1 ? parts[1] : ""
        pendingArtwork = Data()   // abort any in-flight stream
        artworkOffset = 0
        frameIndex = 0
        Task {
            guard let jpeg = await ArtworkFetcher.fetch(title: title, artist: artist) else {
                note("artwork: none found")
                sendArtworkFrame(Data([0xFF]))
                return
            }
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
        NSLog("[Bridge] bt state %d", peripheral.state.rawValue)
    }

    func peripheralManagerDidStartAdvertising(_ peripheral: CBPeripheralManager, error: Error?) {
        advertising = error == nil
        if let e = error { note("advertise error: \(e.localizedDescription)") }
        else { note("advertising Bridge service") }
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           didAdd service: CBService, error: Error?) {
        if let e = error { note("add service error: \(e.localizedDescription)") }
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           central: CBCentral,
                           didSubscribeTo characteristic: CBCharacteristic) {
        if characteristic.uuid == BridgeGatt.status {
            subscribedCentrals.append(central)
        }
        if characteristic.uuid == BridgeGatt.artwork {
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
            case BridgeGatt.healthData:
                if let (t, s, e, v) = HealthPacket.decode(data) {
                    note("health \(t) = \(v)")
                    onHealthPacket?(t, s, e, v)
                }
            case BridgeGatt.command:
                if data.first == 0x05, let query = String(data: data.dropFirst(), encoding: .utf8) {
                    note("artwork: \(query)")
                    serveArtwork(query)
                } else if let first = data.first, let cmd = BridgeCommand(rawValue: first) {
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
        if request.characteristic.uuid == BridgeGatt.status {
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

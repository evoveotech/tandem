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
    private var subscribedCentrals: [CBCentral] = []

    override init() {
        super.init()
        peripheral = CBPeripheralManager(delegate: self, queue: nil)
    }

    private func note(_ s: String) {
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
        statusChar = status
        let service = CBMutableService(type: BridgeGatt.service, primary: true)
        service.characteristics = [health, command, status]
        peripheral.add(service)
        peripheral.startAdvertising([
            CBAdvertisementDataServiceUUIDsKey: [BridgeGatt.service],
            CBAdvertisementDataLocalNameKey: "Bridge-iPhone",
        ])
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
        watchConnected = true
        note("watch subscribed to \(characteristic.uuid.uuidString.suffix(4))")
    }

    func peripheralManager(_ peripheral: CBPeripheralManager,
                           central: CBCentral,
                           didUnsubscribeFrom characteristic: CBCharacteristic) {
        subscribedCentrals.removeAll { $0 == central }
        watchConnected = false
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
                if let first = data.first, let cmd = BridgeCommand(rawValue: first) {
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

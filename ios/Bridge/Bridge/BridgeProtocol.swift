import CoreBluetooth
import Foundation

/// Shared protocol between the Wear OS app and this iOS app.
/// The iPhone is the GATT server; the watch is the client.
enum BridgeGatt {
    static let service = CBUUID(string: "E5B00001-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    /// Watch → iPhone: binary health packets (write, writeWithoutResponse)
    static let healthData = CBUUID(string: "E5B00002-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    /// Watch → iPhone: single-byte commands (write)
    static let command = CBUUID(string: "E5B00003-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    /// iPhone → Watch: status notifies (battery, acks)
    static let status = CBUUID(string: "E5B00004-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
}

enum BridgeCommand: UInt8 {
    case ringPhone = 0x01
    case stopRing = 0x02
    case takePhoto = 0x03
    case requestBattery = 0x04
}

enum HealthPacketType: UInt8 {
    case heartRate = 0x01
    case steps = 0x02
}

/// Health packet: type(1) + epochMs(8 LE) + value(u32 LE).
enum HealthPacket {
    static func decode(_ data: Data) -> (type: HealthPacketType, date: Date, value: UInt32)? {
        guard data.count >= 13,
              let type = HealthPacketType(rawValue: data[0])
        else { return nil }
        var epochMs: UInt64 = 0
        for i in 0..<8 { epochMs |= UInt64(data[1 + i]) << (8 * i) }
        var value: UInt32 = 0
        for i in 0..<4 { value |= UInt32(data[9 + i]) << (8 * i) }
        return (type, Date(timeIntervalSince1970: TimeInterval(epochMs) / 1000), value)
    }
}

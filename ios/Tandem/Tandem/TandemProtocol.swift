import CoreBluetooth
import Foundation

/// Shared protocol between the Wear OS app and this iOS app.
/// The iPhone is the GATT server; the watch is the client.
enum TandemGatt {
    static let service = CBUUID(string: "E5B00001-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    /// Watch → iPhone: binary health packets (write, writeWithoutResponse)
    static let healthData = CBUUID(string: "E5B00002-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    /// Watch → iPhone: single-byte commands (write)
    static let command = CBUUID(string: "E5B00003-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    /// iPhone → Watch: status notifies (battery, acks)
    static let artwork = CBUUID(string: "E5B00005-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
    static let status = CBUUID(string: "E5B00004-3B1A-4C2E-9F5A-7D2C1A0B8E5F")
}

enum TandemCommand: UInt8 {
    case ringPhone = 0x01
    case stopRing = 0x02
    case takePhoto = 0x03
    case requestBattery = 0x04
}

enum HealthPacketType: UInt8 {
    case heartRate = 0x10
    case steps = 0x11
    case distance = 0x12
    case floors = 0x13
    case calories = 0x14
    case sleep = 0x15
    case spo2 = 0x16
}

/// Health packet v2: type(1) + startMs(8 LE) + endMs(8 LE) + float32(4 LE) = 21 B.
enum HealthPacket {
    static func decode(_ data: Data) -> (type: HealthPacketType, start: Date, end: Date, value: Double)? {
        guard data.count >= 21,
              let type = HealthPacketType(rawValue: data[0])
        else { return nil }
        func u64(_ off: Int) -> UInt64 {
            var v: UInt64 = 0
            for i in 0..<8 { v |= UInt64(data[off + i]) << (8 * i) }
            return v
        }
        var bits: UInt32 = 0
        for i in 0..<4 { bits |= UInt32(data[17 + i]) << (8 * i) }
        return (type,
                Date(timeIntervalSince1970: TimeInterval(u64(1)) / 1000),
                Date(timeIntervalSince1970: TimeInterval(u64(9)) / 1000),
                Double(Float(bitPattern: bits)))
    }
}

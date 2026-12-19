import Foundation
import HealthKit

final class HealthStore {
    private let store = HKHealthStore()

    func authorize() async throws {
        let types: Set<HKSampleType> = [
            HKQuantityType(.heartRate),
            HKQuantityType(.stepCount),
        ]
        try await store.requestAuthorization(toShare: types, read: [])
    }

    func saveHeartRate(_ bpm: UInt32, at date: Date) async throws {
        let q = HKQuantity(unit: .init(from: "count/min"), doubleValue: Double(bpm))
        let s = HKQuantitySample(type: HKQuantityType(.heartRate), quantity: q,
                                 start: date, end: date)
        try await store.save(s)
    }

    func saveSteps(_ count: UInt32, at date: Date) async throws {
        let q = HKQuantity(unit: .count(), doubleValue: Double(count))
        let s = HKQuantitySample(type: HKQuantityType(.stepCount), quantity: q,
                                 start: date, end: date)
        try await store.save(s)
    }
}

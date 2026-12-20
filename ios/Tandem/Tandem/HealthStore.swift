import Foundation
import HealthKit

/// Writes watch-sourced metrics into Apple Health with real start/end times.
final class HealthStore {
    private let store = HKHealthStore()

    private let quantityTypes: [HealthPacketType: HKQuantityTypeIdentifier] = [
        .heartRate: .heartRate,
        .steps: .stepCount,
        .distance: .distanceWalkingRunning,
        .floors: .flightsClimbed,
        .calories: .activeEnergyBurned,
        .spo2: .oxygenSaturation,
    ]

    func authorize() async throws {
        var share = Set(quantityTypes.values.map { HKQuantityType($0) as HKSampleType })
        share.insert(HKCategoryType(.sleepAnalysis))
        try await store.requestAuthorization(toShare: share, read: [])
    }

    func save(type: HealthPacketType, start: Date, end: Date, value: Double) async throws {
        if type == .sleep {
            let sample = HKCategorySample(
                type: HKCategoryType(.sleepAnalysis),
                value: HKCategoryValueSleepAnalysis.asleepUnspecified.rawValue,
                start: start, end: end)
            try await store.save(sample)
            return
        }
        guard let id = quantityTypes[type] else { return }
        let unit: HKUnit = switch type {
        case .heartRate: .init(from: "count/min")
        case .steps, .floors: .count()
        case .distance: .meter()
        case .calories: .kilocalorie()
        case .spo2: .percent()
        default: .count()
        }
        let v = type == .spo2 ? value / 100 : value // watch sends e.g. 98.7
        let q = HKQuantity(unit: unit, doubleValue: v)
        try await store.save(HKQuantitySample(
            type: HKQuantityType(id), quantity: q, start: start, end: end))
    }
}

import Foundation
import Intents
import UIKit

/// Mirrors the iPhone's Focus (DND) state to the watch as a
/// `[0x02, 0/1]` status payload. INFocusStatusCenter exposes no change
/// notification, so we poll: on app activation, on a 60 s timer while
/// running, and whenever the watch (re)subscribes so it learns the
/// current state immediately rather than waiting for the next flip.
final class FocusMonitor {
    var onState: ((Bool) -> Void)?

    private var authorized = false
    private var last: Bool?
    private var timer: Timer?

    func start() {
        INFocusStatusCenter.default.requestAuthorization { [weak self] status in
            DispatchQueue.main.async {
                self?.authorized = (status == .authorized)
                self?.poll()
            }
        }
        NotificationCenter.default.addObserver(
            forName: UIApplication.didBecomeActiveNotification,
            object: nil, queue: .main
        ) { [weak self] _ in self?.poll() }
        timer = Timer.scheduledTimer(withTimeInterval: 60, repeats: true) { [weak self] _ in
            self?.poll()
        }
    }

    /// Unconditional push — used when the watch subscribes so it gets
    /// the flag even when nothing changed since the last poll.
    func pushNow() {
        guard authorized else { return }
        onState?(current())
    }

    private func poll() {
        guard authorized else { return }
        let f = current()
        guard f != last else { return }
        last = f
        onState?(f)
    }

    private func current() -> Bool {
        INFocusStatusCenter.default.focusStatus.isFocused ?? false
    }

    deinit { timer?.invalidate() }
}

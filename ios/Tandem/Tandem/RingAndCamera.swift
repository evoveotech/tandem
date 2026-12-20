import AVFoundation
import AudioToolbox
import Foundation
import UIKit

/// Plays a repeating alert tone until stopped (find-my-phone).
final class RingController: ObservableObject {
    @Published var ringing = false
    private var timer: Timer?

    func start() {
        ringing = true
        fire()
        timer = Timer.scheduledTimer(withTimeInterval: 1.2, repeats: true) { [weak self] _ in
            self?.fire()
        }
    }

    func stop() {
        ringing = false
        timer?.invalidate(); timer = nil
    }

    private func fire() {
        AudioServicesPlaySystemSound(1005) // SMSReceived4
        AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
    }
}

/// Minimal single-shot camera: captures a still to Photos when app is open.
final class CameraController: NSObject, ObservableObject {
    @Published var lastShot: UIImage?
    let session = AVCaptureSession()
    private let output = AVCapturePhotoOutput()
    private var ready = false

    func prepare() {
        guard !ready else { return }
        AVCaptureDevice.requestAccess(for: .video) { [weak self] ok in
            guard ok, let self else { return }
            self.session.beginConfiguration()
            guard let cam = AVCaptureDevice.default(.builtInWideAngleCamera,
                                                    for: .video, position: .back),
                  let input = try? AVCaptureDeviceInput(device: cam),
                  self.session.canAddInput(input),
                  self.session.canAddOutput(self.output)
            else {
                self.session.commitConfiguration()
                return
            }
            self.session.addInput(input)
            self.session.addOutput(self.output)
            self.session.commitConfiguration()
            DispatchQueue.global(qos: .userInitiated).async {
                self.session.startRunning()
                DispatchQueue.main.async { self.ready = true }
            }
        }
    }

    func shoot() {
        guard ready else { return }
        output.capturePhoto(with: AVCapturePhotoSettings(), delegate: self)
    }
}

extension CameraController: AVCapturePhotoCaptureDelegate {
    func photoOutput(_ output: AVCapturePhotoOutput,
                     didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        guard let data = photo.fileDataRepresentation(),
              let img = UIImage(data: data) else { return }
        DispatchQueue.main.async { self.lastShot = img }
        UIImageWriteToSavedPhotosAlbum(img, nil, nil, nil)
    }
}

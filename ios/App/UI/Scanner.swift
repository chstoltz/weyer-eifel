import AVFoundation
import SwiftUI

/// QR-Code lesen. Das Kamerabild bleibt auf dem Gerät; weitergegeben wird nur der gelesene Text.
struct Scanner: View {
    let onClose: () -> Void
    let onFound: (String) -> Void
    @State private var allowed: Bool?

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if allowed == true {
                CameraView(onFound: onFound).ignoresSafeArea()
                RoundedRectangle(cornerRadius: 24).stroke(Color.white.opacity(0.9), lineWidth: 3).frame(width: 240, height: 240)
                VStack {
                    Spacer()
                    Text("QR-Code in den Rahmen halten").foregroundStyle(.white)
                        .padding(.horizontal, 16).padding(.vertical, 10).background(Color.black.opacity(0.55)).clipShape(Capsule())
                        .padding(.bottom, 48)
                }
            } else if allowed == false {
                VStack(spacing: 16) {
                    Image(systemName: "camera.fill").font(.system(size: 44))
                    Text("Zum Lesen von QR-Codes braucht die App die Kamera. Die Erlaubnis lässt sich in den Einstellungen erteilen.").multilineTextAlignment(.center)
                    Button("Einstellungen öffnen") {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }
                    .buttonStyle(.borderedProminent)
                }
                .foregroundStyle(.white)
                .padding(32)
            }
        }
        .overlay(alignment: .topLeading) {
            Button(action: onClose) {
                Image(systemName: "xmark").font(.headline).foregroundStyle(.white).frame(width: 44, height: 44).background(Color.black.opacity(0.55)).clipShape(Circle())
            }
            .accessibilityLabel("Schließen")
            .padding(16)
        }
        .task {
            switch AVCaptureDevice.authorizationStatus(for: .video) {
            case .authorized: allowed = true
            case .notDetermined: allowed = await AVCaptureDevice.requestAccess(for: .video)
            default: allowed = false
            }
        }
    }
}

private struct CameraView: UIViewControllerRepresentable {
    let onFound: (String) -> Void

    func makeUIViewController(context: Context) -> CameraController {
        let controller = CameraController()
        controller.onFound = onFound
        return controller
    }

    func updateUIViewController(_ controller: CameraController, context: Context) { controller.onFound = onFound }
}

final class CameraController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    var onFound: (String) -> Void = { _ in }
    private let session = AVCaptureSession()
    private let queue = DispatchQueue(label: "de.weyer-eifel.app.kamera")
    private var preview: AVCaptureVideoPreviewLayer?
    private var found = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        guard let camera = AVCaptureDevice.default(for: .video), let input = try? AVCaptureDeviceInput(device: camera), session.canAddInput(input) else { return }
        session.addInput(input)
        let output = AVCaptureMetadataOutput()
        guard session.canAddOutput(output) else { return }
        session.addOutput(output)
        output.setMetadataObjectsDelegate(self, queue: .main)
        if output.availableMetadataObjectTypes.contains(.qr) { output.metadataObjectTypes = [.qr] }
        let layer = AVCaptureVideoPreviewLayer(session: session)
        layer.videoGravity = .resizeAspectFill
        view.layer.addSublayer(layer)
        preview = layer
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        preview?.frame = view.bounds
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        let session = session
        queue.async { if !session.isRunning { session.startRunning() } }
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        let session = session
        queue.async { if session.isRunning { session.stopRunning() } }
    }

    func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput objects: [AVMetadataObject], from connection: AVCaptureConnection) {
        guard !found, let text = (objects.first as? AVMetadataMachineReadableCodeObject)?.stringValue, !text.isEmpty else { return }
        found = true
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        onFound(text)
    }
}

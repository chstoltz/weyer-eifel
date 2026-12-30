import SwiftUI
import WebKit
import WeyerKit

/// Leser: eine Seite von weyer-eifel.de in der Gestaltung der App, ohne Skripte und ohne fremde Einbettungen.
struct Reader: View {
    let url: String
    @Environment(Nav.self) private var nav
    @Environment(\.colorScheme) private var scheme
    @State private var loader: Loader<Page>

    init(url: String) {
        self.url = url
        _loader = State(initialValue: Loader(url) { try Pages.parse($0, url: url) })
    }

    var body: some View {
        Loading(loader: loader) { page, offline, time in
            VStack(spacing: 0) {
                if offline { OfflineNote(time: time) }
                WebPage(html: Pages.document(page, Theme.page(scheme)), base: url) { nav.link($0) }
            }
            .background(Color.wSurface)
        }
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                if let address = URL(string: url) {
                    ShareLink(item: address) { Image(systemName: "square.and.arrow.up") }.accessibilityLabel("Teilen")
                }
                Button { nav.outside(url) } label: { Image(systemName: "safari") }.accessibilityLabel("Im Browser öffnen")
            }
        }
    }
}

private struct WebPage: UIViewRepresentable {
    let html: String
    let base: String
    let open: (String) -> Void

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        config.defaultWebpagePreferences.allowsContentJavaScript = false
        config.websiteDataStore = .nonPersistent()
        let view = WKWebView(frame: .zero, configuration: config)
        view.navigationDelegate = context.coordinator
        view.isOpaque = false
        view.backgroundColor = .clear
        view.scrollView.backgroundColor = .clear
        view.allowsLinkPreview = false
        return view
    }

    func updateUIView(_ view: WKWebView, context: Context) {
        context.coordinator.open = open
        if context.coordinator.shown != html {
            context.coordinator.shown = html
            view.loadHTMLString(html, baseURL: URL(string: base))
        }
    }

    final class Coordinator: NSObject, WKNavigationDelegate {
        var shown = ""
        var open: (String) -> Void = { _ in }

        /// Kein Verweis lädt im Leser selbst: Die App entscheidet, was damit geschieht.
        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if action.navigationType == .other, action.targetFrame?.isMainFrame == true {
                decisionHandler(.allow)                   // das Dokument der App selbst
                return
            }
            decisionHandler(.cancel)
            if action.navigationType == .linkActivated, let target = action.request.url?.absoluteString { open(target) }
        }
    }
}

/// Ein Bild in voller Größe; mit zwei Fingern vergrößern und verschieben, Doppeltipp setzt zurück.
struct Zoom: View {
    let url: String
    @State private var scale = 1.0
    @State private var pinch = 1.0
    @State private var offset = CGSize.zero
    @State private var drag = CGSize.zero

    var body: some View {
        GeometryReader { area in
            Picture(url: url, fit: true)
                .frame(width: area.size.width, height: area.size.height)
                .scaleEffect(scale * pinch)
                .offset(x: offset.width + drag.width, y: offset.height + drag.height)
                .contentShape(Rectangle())
                .gesture(
                    MagnifyGesture()
                        .onChanged { pinch = $0.magnification }
                        .onEnded { value in
                            scale = min(max(scale * value.magnification, 1), 6)
                            pinch = 1
                            offset = limited(offset, area.size)
                        }
                        .simultaneously(with: DragGesture()
                            .onChanged { if scale > 1 { drag = $0.translation } }
                            .onEnded { value in
                                if scale > 1 { offset = limited(CGSize(width: offset.width + value.translation.width, height: offset.height + value.translation.height), area.size) }
                                drag = .zero
                            })
                )
                .onTapGesture(count: 2) {
                    withAnimation { scale = scale > 1 ? 1 : 2.5; offset = .zero }
                }
        }
        .background(Color.black)
        .clipped()
    }

    private func limited(_ value: CGSize, _ size: CGSize) -> CGSize {
        let w = size.width * (scale - 1) / 2, h = size.height * (scale - 1) / 2
        return CGSize(width: min(max(value.width, -w), w), height: min(max(value.height, -h), h))
    }
}

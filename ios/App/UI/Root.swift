import SwiftUI
import WeyerKit

/// Vier Reiter, je mit eigenem Stapel; darüber die Rückfragen zu fremden Verweisen und der QR-Scanner.
struct RootView: View {
    @Environment(Nav.self) private var nav

    var body: some View {
        @Bindable var nav = nav
        TabView(selection: $nav.tab) {
            ForEach(MainTab.allCases, id: \.self) { tab in
                NavigationStack(path: Binding(get: { nav.paths[tab] ?? [] }, set: { nav.paths[tab] = $0 })) {
                    first(tab)
                        .navigationTitle(tab == .news ? "Weyer" : tab.label)
                        .navigationBarTitleDisplayMode(.inline)
                        .toolbar {
                            ToolbarItem(placement: .topBarTrailing) {
                                Button { nav.scanning = true } label: { Image(systemName: "qrcode.viewfinder") }
                                    .accessibilityLabel("QR-Code scannen")
                            }
                        }
                        .navigationDestination(for: Screen.self) { screen in
                            opened(screen).navigationBarTitleDisplayMode(.inline)
                        }
                }
                .tabItem { Label(tab.label, systemImage: tab.icon) }
                .tag(tab)
            }
        }
        .fullScreenCover(isPresented: $nav.scanning) {
            Scanner(onClose: { nav.scanning = false }, onFound: { nav.scanned($0) })
        }
        .alert("Im Browser öffnen?", isPresented: Binding(get: { nav.ask != nil }, set: { if !$0 { nav.ask = nil } }), presenting: nav.ask) { url in
            Button("Öffnen") { nav.outside(url) }
            Button("Abbrechen", role: .cancel) {}
        } message: { url in
            Text("Dieser Verweis führt aus der App hinaus zu \(Site.host(url)):\n\n\(url)")
        }
        .alert("Inhalt des QR-Codes", isPresented: Binding(get: { nav.note != nil }, set: { if !$0 { nav.note = nil } }), presenting: nav.note) { _ in
            Button("Schließen", role: .cancel) {}
        } message: { text in
            Text(String(text.prefix(600)))
        }
        .overlay(alignment: .bottom) {
            if let toast = nav.toast {
                Text(toast).font(.subheadline).foregroundStyle(.white)
                    .padding(.horizontal, 16).padding(.vertical, 10)
                    .background(Color.black.opacity(0.82)).clipShape(Capsule())
                    .padding(.bottom, 70).padding(.horizontal, 24)
                    .transition(.opacity)
                    .task(id: toast) {
                        try? await Task.sleep(for: .seconds(3))
                        if !Task.isCancelled { nav.toast = nil }
                    }
            }
        }
        .animation(.default, value: nav.toast)
    }

    @ViewBuilder private func first(_ tab: MainTab) -> some View {
        switch tab {
        case .news: News()
        case .dates: Dates()
        case .discover: Discover()
        case .service: Service()
        }
    }

    @ViewBuilder private func opened(_ screen: Screen) -> some View {
        switch screen {
        case .reader(let url): Reader(url: url).navigationTitle("Weyer")
        case .picture(let url): Zoom(url: url).navigationTitle("Bild")
        case .map(let layer, let focus): MapScreen(layer: layer, focus: focus).navigationTitle(layer.title)
        case .trail: Trail().navigationTitle("Geschichtspfad")
        case .market: Market().navigationTitle("Dorftrödel")
        case .pickups: Pickups().navigationTitle("Abfallkalender")
        case .guide(let key): GuideScreen(key: key).navigationTitle(Store.shared.places.guides[key]?.title ?? "Weyer")
        case .hikes: Hikes().navigationTitle("Wanderwege")
        case .clubs: ClubList().navigationTitle("Vereine")
        case .about: About().navigationTitle("Über die App")
        case .section(let title, let items): SectionList(items: items).navigationTitle(title)
        }
    }
}

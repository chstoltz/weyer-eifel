import SwiftUI
import WeyerKit

struct Busy: View {
    var body: some View { ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity) }
}

struct Failed: View {
    let message: String
    let retry: () -> Void

    var body: some View {
        VStack(spacing: 14) {
            Image(systemName: "icloud.slash").font(.system(size: 44)).foregroundStyle(Color.wMuted)
            Text(message).multilineTextAlignment(.center)
            Button("Erneut versuchen", action: retry).buttonStyle(.borderedProminent)
        }
        .padding(32)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// Hinweis über einer Liste, wenn nur der gespeicherte Stand gezeigt werden kann.
struct OfflineNote: View {
    let time: Date

    var body: some View {
        Label("Keine Verbindung – Stand vom \(Berlin.text(time, "d. MMMM, H:mm 'Uhr'"))", systemImage: "icloud.slash")
            .font(.footnote)
            .padding(.horizontal, 16).padding(.vertical, 8)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.wSecondaryContainer)
    }
}

/// Rahmen für alles, was von der Internetseite kommt: Warten, Fehler mit neuem Versuch, sonst der Inhalt.
struct Loading<T: Sendable, Content: View>: View {
    let loader: Loader<T>
    @ViewBuilder let content: (T, Bool, Date) -> Content

    var body: some View {
        Group {
            switch loader.state {
            case .busy: Busy()
            case .failed(let message): Failed(message: message) { Task { await loader.load(force: true) } }
            case .ready(let value, let time, let offline): content(value, offline, time)
            }
        }
        .task { await loader.load() }
    }
}

/// Karte mit abgerundeten Ecken, wie sie alle Listen verwenden.
struct Card<Content: View>: View {
    var color = Color.wCard
    @ViewBuilder let content: Content

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

/// Zeile mit Symbol, Titel und Erklärung, wie sie Entdecken und Service verwenden.
struct Tile: View {
    let icon: String
    let title: String
    var text = ""
    var tint = Color.wPrimary
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Card {
                HStack(spacing: 14) {
                    Image(systemName: icon).font(.system(size: 20)).foregroundStyle(tint)
                        .frame(width: 44, height: 44).background(tint.opacity(0.14)).clipShape(Circle())
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title).font(.headline).foregroundStyle(Color.wOnSurface).lineLimit(2).multilineTextAlignment(.leading)
                        if !text.isEmpty { Text(text).font(.subheadline).foregroundStyle(Color.wMuted).multilineTextAlignment(.leading) }
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Color.wMuted)
                }
                .padding(14)
            }
        }
        .buttonStyle(.plain)
    }
}

struct SectionTitle: View {
    let title: String
    init(_ title: String) { self.title = title }

    var body: some View {
        Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(Color.wPrimary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.leading, 4).padding(.top, 12).padding(.bottom, 2)
    }
}

/// Scrollende Seite mit einheitlichem Rand.
struct Sheet<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) { content }
                .padding(.horizontal, 16).padding(.vertical, 8)
        }
        .background(Color.wSurface)
    }
}

/// Bild aus dem Netz; solange es lädt oder fehlt, bleibt die Fläche ruhig.
struct Picture: View {
    let url: String
    var fit = false

    var body: some View {
        AsyncImage(url: URL(string: Site.image(url))) { phase in
            if let image = phase.image {
                image.resizable().aspectRatio(contentMode: fit ? .fit : .fill)
            } else {
                Color.wSecondaryContainer
            }
        }
    }
}

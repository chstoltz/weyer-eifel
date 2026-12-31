import SwiftUI
import WeyerKit

/// Aktuelles: die Meldungen der Internetseite, darüber der nächste Termin.
struct News: View {
    @Environment(Nav.self) private var nav
    @State private var posts = Loader(Site.feed) { try Feed.parse($0) }
    @State private var events = Loader(Site.events) { try Events.parse($0) }

    var body: some View {
        Loading(loader: posts) { list, offline, time in
            ScrollView {
                LazyVStack(spacing: 12) {
                    if offline { OfflineNote(time: time).padding(.horizontal, -16) }
                    let today = Day.today()
                    let next = Array((events.state.value ?? []).filter { $0.day >= today }.prefix(3))
                    if !next.isEmpty {
                        Button { nav.category = ""; nav.home(.dates) } label: { NextEvents(events: next, today: next[0].day == today) }.buttonStyle(.plain)
                    }
                    if list.isEmpty { Text("Zurzeit gibt es keine Meldungen.").padding(24) }
                    ForEach(list, id: \.link) { post in
                        Button { nav.link(post.link) } label: { PostCard(post: post) }.buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16).padding(.bottom, 16).padding(.top, offline ? 0 : 12)
            }
            .background(Color.wSurface)
            .refreshable {
                await posts.load(force: true)
                await events.load(force: true)
            }
        }
        .task { await events.load() }
    }
}

/// Die nächsten Termine über den Meldungen: „Heute in Weyer“, wenn heute etwas ist.
private struct NextEvents: View {
    let events: [Event]
    let today: Bool

    var body: some View {
        Card(color: .wPrimaryContainer) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "calendar").font(.system(size: 26))
                VStack(alignment: .leading, spacing: 6) {
                    Text(today ? "Heute in Weyer" : "Demnächst in Weyer").font(.caption.weight(.semibold))
                    ForEach(events) { event in
                        VStack(alignment: .leading, spacing: 2) {
                            Text(event.title).font(.headline).multilineTextAlignment(.leading)
                            Text(Reminder.text(event)).font(.subheadline).multilineTextAlignment(.leading)
                        }
                    }
                }
            }
            .foregroundStyle(Color.wOnPrimaryContainer)
            .padding(14)
        }
    }
}

private struct PostCard: View {
    let post: Post

    var body: some View {
        Card {
            VStack(alignment: .leading, spacing: 0) {
                if let image = post.image {
                    Color.wSecondaryContainer.aspectRatio(16.0 / 9.0, contentMode: .fit)
                        .overlay { Picture(url: image) }
                        .clipped()
                }
                VStack(alignment: .leading, spacing: 4) {
                    Text(post.title).font(.headline).foregroundStyle(Color.wOnSurface).multilineTextAlignment(.leading)
                    if let date = post.date { Text(Berlin.text(date, "d. MMMM yyyy")).font(.footnote).foregroundStyle(Color.wMuted) }
                }
                .padding(14)
            }
        }
    }
}

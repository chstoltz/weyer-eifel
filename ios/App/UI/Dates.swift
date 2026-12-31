import EventKit
import EventKitUI
import SwiftUI
import WeyerKit

/// Termine: Veranstaltungskalender der Internetseite, nach Art filterbar, mit Erinnerung und Übernahme in den Kalender.
struct Dates: View {
    @Environment(Nav.self) private var nav
    @State private var loader = Loader(Site.events) { try Events.parse($0) }
    @State private var query = ""
    @State private var grid = false
    @State private var month = Day.today()
    @State private var day: Day?
    @State private var open: Event?
    @State private var calendar: Event?
    @State private var reminded = Store.shared.strings(Store.remind)

    var body: some View {
        Loading(loader: loader) { all, offline, time in
            let coming = all.filter { $0.day >= Day.today() }
            let categories = Set(coming.map(\.category).filter { !$0.isEmpty }).sorted()
            let category = categories.contains(nav.category) ? nav.category : ""
            let matching = coming.filter { (category.isEmpty || $0.category == category) && Events.matches($0, query) }
            let shown = !grid ? matching : matching.filter { event in day.map { event.day == $0 } ?? (event.day.year == month.year && event.day.month == month.month) }
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 10) {
                    if offline { OfflineNote(time: time).padding(.horizontal, -16) }
                    HStack(spacing: 8) {
                        HStack(spacing: 6) {
                            Image(systemName: "magnifyingglass").foregroundStyle(Color.wMuted)
                            TextField("Termine durchsuchen", text: $query).autocorrectionDisabled()
                        }
                        .padding(.horizontal, 12).padding(.vertical, 9)
                        .background(Color.wCard).clipShape(RoundedRectangle(cornerRadius: 12))
                        Button { grid.toggle(); day = nil } label: {
                            Image(systemName: grid ? "list.bullet" : "calendar").frame(width: 44, height: 40)
                        }
                        .accessibilityLabel(grid ? "Als Liste zeigen" : "Als Monat zeigen")
                    }
                    .padding(.top, 10)
                    if categories.count > 1 {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                Chip(title: "Alle", on: category.isEmpty) { nav.category = "" }
                                ForEach(categories, id: \.self) { c in Chip(title: c, on: category == c) { nav.category = category == c ? "" : c } }
                            }
                        }
                    }
                    if grid {
                        MonthGrid(month: month, marked: Set(matching.map(\.day)), selected: day, today: Day.today(),
                                  onMonth: { month = $0; day = nil }, onDay: { day = day == $0 ? nil : $0 })
                    }
                    if shown.isEmpty {
                        Text(coming.isEmpty ? "Zurzeit sind keine Termine eingetragen." : grid ? "Keine Termine in dieser Auswahl." : "Keine passenden Termine.").padding(24)
                    }
                    ForEach(months(shown), id: \.name) { month in
                        Text(month.name).font(.subheadline.weight(.semibold)).foregroundStyle(Color.wPrimary).padding(.leading, 4).padding(.top, 10)
                        ForEach(month.events) { event in
                            EventRow(event: event, reminded: reminded.contains(event.id), open: { open = event }, remind: { toggle(event) })
                        }
                    }
                }
                .padding(.horizontal, 16).padding(.bottom, 16)
            }
            .background(Color.wSurface)
            .refreshable { await loader.load(force: true) }
        }
        .sheet(item: $open) { event in
            EventSheet(event: event, reminded: reminded.contains(event.id), remind: { toggle(event) }, calendar: { open = nil; calendar = event },
                       details: { link in open = nil; nav.open(.reader(link)) }, picture: { url in open = nil; nav.open(.picture(url)) })
                .presentationDetents([.medium, .large])
        }
        .sheet(item: $calendar) { event in CalendarEditor(event: event).ignoresSafeArea() }
    }

    private func months(_ events: [Event]) -> [(name: String, events: [Event])] {
        var result: [(name: String, events: [Event])] = []
        for event in events {
            let name = event.day.text("MMMM yyyy")
            if result.last?.name == name { result[result.count - 1].events.append(event) } else { result.append((name, [event])) }
        }
        return result
    }

    private func toggle(_ event: Event) {
        let on = !reminded.contains(event.id)
        Task {
            if on {
                switch await Reminders.schedule(event) {
                case .done: break
                case .started: nav.toast = "Der Termin hat schon begonnen."; return
                case .denied: nav.toast = "Ohne die Erlaubnis für Mitteilungen kann die App nicht erinnern."; return
                }
            } else {
                Reminders.cancel(event.id)
            }
            Store.shared.toggle(Store.remind, event.id, on)
            reminded = Store.shared.strings(Store.remind)
            nav.toast = on ? "Erinnerung am Vortag um 18 Uhr" : "Erinnerung entfernt"
        }
    }
}

/// Ein Monat als Raster; Tage mit Terminen sind hinterlegt, Antippen wählt den Tag.
private struct MonthGrid: View {
    /// Irgendein Tag des gezeigten Monats
    let month: Day
    let marked: Set<Day>
    let selected: Day?
    let today: Day
    let onMonth: (Day) -> Void
    let onDay: (Day) -> Void

    var body: some View {
        let first = Day(month.year, month.month, 1)
        let next = month.month == 12 ? Day(month.year + 1, 1, 1) : Day(month.year, month.month + 1, 1)
        let before = month.month == 1 ? Day(month.year - 1, 12, 1) : Day(month.year, month.month - 1, 1)
        let length = next.adding(days: -1).day
        // Montag = 0
        let lead = (Berlin.calendar.component(.weekday, from: first.date) + 5) % 7
        let cells: [Int] = Array(repeating: 0, count: lead) + Array(1...length)
        VStack(spacing: 4) {
            HStack {
                Button { onMonth(before) } label: { Image(systemName: "chevron.left").frame(width: 44, height: 36) }
                    .disabled(first <= Day(today.year, today.month, 1))
                    .accessibilityLabel("Monat zurück")
                Text(first.text("MMMM yyyy")).font(.headline).frame(maxWidth: .infinity)
                Button { onMonth(next) } label: { Image(systemName: "chevron.right").frame(width: 44, height: 36) }
                    .accessibilityLabel("Monat vor")
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 4) {
                ForEach(["Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"], id: \.self) { Text($0).font(.caption).foregroundStyle(Color.wMuted) }
                ForEach(Array(cells.enumerated()), id: \.offset) { cell in
                    if cell.element == 0 {
                        Color.clear.frame(height: 34)
                    } else {
                        let date = Day(month.year, month.month, cell.element)
                        let on = marked.contains(date)
                        Button { onDay(date) } label: {
                            Text("\(cell.element)").fontWeight(on ? .semibold : .regular)
                                .foregroundStyle(date == selected ? Color.white : on ? Color.wOnPrimaryContainer : date < today ? Color.wMuted : Color.wOnSurface)
                                .frame(maxWidth: .infinity).frame(height: 34)
                                .background(date == selected ? Color.wPrimary : on ? Color.wPrimaryContainer : Color.clear)
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                        .buttonStyle(.plain)
                        .disabled(!on)
                    }
                }
            }
        }
    }
}

private struct Chip: View {
    let title: String
    let on: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(.subheadline)
                .padding(.horizontal, 12).padding(.vertical, 7)
                .foregroundStyle(on ? Color.wOnPrimaryContainer : Color.wOnSurface)
                .background(on ? Color.wPrimaryContainer : Color.wCard)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.wLine, lineWidth: on ? 0 : 1))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

private struct EventRow: View {
    let event: Event
    let reminded: Bool
    let open: () -> Void
    let remind: () -> Void

    var body: some View {
        Card {
            HStack(spacing: 12) {
                Button(action: open) {
                    HStack(spacing: 12) {
                        VStack(spacing: 0) {
                            Text(event.day.text("EEE").replacingOccurrences(of: ".", with: "")).font(.caption).foregroundStyle(Color.wAccent)
                            Text("\(event.day.day)").font(.title2.weight(.semibold)).foregroundStyle(Color.wOnSurface)
                        }
                        .frame(width: 46)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(event.title).font(.headline).foregroundStyle(Color.wOnSurface).multilineTextAlignment(.leading)
                            let line = [event.time.map { "\($0.clock) Uhr" } ?? "", event.venue].filter { !$0.isEmpty }.joined(separator: " · ")
                            if !line.isEmpty { Text(line).font(.subheadline).foregroundStyle(Color.wMuted).multilineTextAlignment(.leading) }
                        }
                        Spacer(minLength: 0)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                Button(action: remind) {
                    Image(systemName: reminded ? "bell.fill" : "bell").foregroundStyle(reminded ? Color.wPrimary : Color.wMuted).frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(reminded ? "Erinnerung entfernen" : "Erinnern")
            }
            .padding(.leading, 14).padding(.vertical, 8).padding(.trailing, 4)
        }
    }
}

private struct EventSheet: View {
    let event: Event
    let reminded: Bool
    let remind: () -> Void
    let calendar: () -> Void
    let details: (String) -> Void
    let picture: (String) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Text(event.title).font(.title2.weight(.semibold))
                Text(Reminder.text(event)).font(.body)
                if !event.address.isEmpty { Text(event.address).foregroundStyle(Color.wMuted) }
                if !event.category.isEmpty { Text(event.category).font(.subheadline.weight(.medium)).foregroundStyle(Color.wPrimary) }
                HStack(spacing: 8) {
                    Button(action: calendar) { Label("In den Kalender", systemImage: "calendar.badge.plus") }
                    Button(action: remind) { Label(reminded ? "Erinnerung an" : "Erinnern", systemImage: reminded ? "bell.fill" : "bell") }
                }
                if let link = event.link { Button { details(link) } label: { Label("Einzelheiten ansehen", systemImage: "arrow.up.right.square") } }
                if let url = event.image ?? event.thumb {
                    Button { picture(url) } label: {
                        Picture(url: url, fit: true).frame(maxWidth: .infinity).frame(maxHeight: 520).clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Plakat")
                }
            }
            .buttonStyle(.bordered)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
        }
    }
}

/// Termin an den Kalender des Geräts übergeben; gespeichert wird erst dort, nach Bestätigung.
/// Das Fenster gehört zum System: Die App selbst bekommt keinen Zugriff auf den Kalender.
private struct CalendarEditor: UIViewControllerRepresentable {
    let event: Event
    @Environment(\.dismiss) private var dismiss

    func makeCoordinator() -> Coordinator { Coordinator(dismiss: { dismiss() }) }

    func makeUIViewController(context: Context) -> EKEventEditViewController {
        let store = EKEventStore()
        let entry = EKEvent(eventStore: store)
        entry.title = event.title
        entry.location = [event.venue, event.address].filter { !$0.isEmpty }.joined(separator: ", ")
        entry.notes = event.link
        entry.timeZone = Berlin.zone
        entry.isAllDay = event.time == nil
        entry.startDate = event.start
        // Ganztägige Termine enden im Kalender am selben Tag
        entry.endDate = event.time == nil ? event.start : Reminder.end(event)
        let editor = EKEventEditViewController()
        editor.eventStore = store
        editor.event = entry
        editor.editViewDelegate = context.coordinator
        return editor
    }

    func updateUIViewController(_ controller: EKEventEditViewController, context: Context) {}

    final class Coordinator: NSObject, EKEventEditViewDelegate {
        let dismiss: () -> Void
        init(dismiss: @escaping () -> Void) { self.dismiss = dismiss }

        func eventEditViewController(_ controller: EKEventEditViewController, didCompleteWith action: EKEventEditViewAction) { dismiss() }
    }
}

import SwiftUI
import WeyerKit

/// Farbe einer Abfallart, angelehnt an die Farben der Tonnen. Dieselben Werte wie in der Android-App.
private func wasteColor(_ kind: String) -> Color {
    let k = kind.lowercased()
    func rgb(_ v: UInt32) -> Color { Color(red: Double((v >> 16) & 0xFF) / 255, green: Double((v >> 8) & 0xFF) / 255, blue: Double(v & 0xFF) / 255) }
    if k.contains("bio") { return rgb(0x8D5A2B) }
    if k.contains("papier") { return rgb(0x1E6FD9) }
    if k.contains("leicht") || k.contains("gelb") { return rgb(0xE0A800) }
    if k.contains("grün") { return rgb(0x2E7D32) }
    if k.contains("weihnacht") { return rgb(0x1B5E20) }
    if k.contains("rest") { return rgb(0x546E7A) }
    return rgb(0x6A4FB3)
}

private struct Dot: View {
    let kind: String

    var body: some View { Circle().fill(wasteColor(kind)).frame(width: 12, height: 12).accessibilityHidden(true) }
}

/// Abfallkalender: die nächsten Abfuhrtermine in Weyer; Abfallarten, die man nicht braucht, lassen sich ausblenden.
struct Pickups: View {
    @State private var loader = Loader(Site.waste) { try Waste.parse($0) }
    @State private var hidden = Store.shared.strings(Store.wasteHidden)
    @State private var remind = Store.shared.flag(Store.wasteRemind)
    @Environment(Nav.self) private var nav

    var body: some View {
        Loading(loader: loader) { all, offline, time in
            let today = Day.today()
            let kinds = Waste.kinds(all)
            let shown = Waste.coming(all, today: today, hidden: hidden)
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 10) {
                    if offline { OfflineNote(time: time).padding(.horizontal, -16) }
                    if kinds.count > 1 {
                        Text("Antippen blendet eine Abfallart aus oder wieder ein.").font(.subheadline).foregroundStyle(Color.wMuted).padding(.leading, 4).padding(.top, 10)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(kinds, id: \.self) { kind in
                                    KindChip(kind: kind, on: !hidden.contains(kind)) { toggle(kind) }
                                }
                            }
                        }
                    }
                    Toggle(isOn: Binding(get: { remind }, set: { on in switched(on, all) })) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Am Vorabend erinnern").font(.headline).foregroundStyle(Color.wOnSurface)
                            Text("Mitteilung um 18 Uhr, nur für die eingeblendeten Abfallarten").font(.footnote).foregroundStyle(Color.wMuted)
                        }
                    }
                    .padding(.horizontal, 4).padding(.top, 6)
                    if shown.isEmpty { Text("Zurzeit sind keine Abfuhrtermine eingetragen.").padding(24) }
                    ForEach(months(shown), id: \.name) { month in
                        Text(month.name).font(.subheadline.weight(.semibold)).foregroundStyle(Color.wPrimary).padding(.leading, 4).padding(.top, 10)
                        ForEach(month.days) { pickup in
                            PickupRow(pickup: pickup, soon: Waste.soon(pickup.day, today: today))
                        }
                    }
                    Text("Termine für Weyer aus dem Abfallkalender des Kreises (Abfall+), einmal am Tag abgeglichen. Angaben ohne Gewähr.")
                        .font(.footnote).foregroundStyle(Color.wMuted).padding(.horizontal, 4).padding(.top, 8)
                }
                .padding(.horizontal, 16).padding(.bottom, 16)
            }
            .background(Color.wSurface)
            .refreshable { await loader.load(force: true) }
            .task(id: all) { await WasteReminders.plan(all) }
        }
    }

    private func toggle(_ kind: String) {
        Store.shared.toggle(Store.wasteHidden, kind, !hidden.contains(kind))
        hidden = Store.shared.strings(Store.wasteHidden)
        if let all = loader.state.value { Task { await WasteReminders.plan(all) } }
    }

    private func switched(_ on: Bool, _ all: [Pickup]) {
        remind = on
        Task {
            if !on { await WasteReminders.disable() }
            else if !(await WasteReminders.enable(all)) {
                remind = false
                nav.toast = "Ohne die Erlaubnis für Mitteilungen kann die App nicht erinnern."
            }
        }
    }

    private func months(_ list: [Pickup]) -> [(name: String, days: [Pickup])] {
        var result: [(name: String, days: [Pickup])] = []
        for pickup in list {
            let name = pickup.day.text("MMMM yyyy")
            if result.last?.name == name { result[result.count - 1].days.append(pickup) } else { result.append((name, [pickup])) }
        }
        return result
    }
}

private struct KindChip: View {
    let kind: String
    let on: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Dot(kind: kind)
                Text(kind).font(.subheadline)
            }
            .padding(.horizontal, 12).padding(.vertical, 7)
            .foregroundStyle(on ? Color.wOnPrimaryContainer : Color.wMuted)
            .background(on ? Color.wPrimaryContainer : Color.wCard)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(Color.wLine, lineWidth: on ? 0 : 1))
            .opacity(on ? 1 : 0.7)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

private struct PickupRow: View {
    let pickup: Pickup
    let soon: String

    var body: some View {
        Card {
            HStack(spacing: 12) {
                VStack(spacing: 0) {
                    Text(pickup.day.text("EEE").replacingOccurrences(of: ".", with: "")).font(.caption).foregroundStyle(Color.wAccent)
                    Text("\(pickup.day.day)").font(.title2.weight(.semibold)).foregroundStyle(Color.wOnSurface)
                }
                .frame(width: 46)
                VStack(alignment: .leading, spacing: 2) {
                    ForEach(pickup.kinds, id: \.self) { kind in
                        HStack(spacing: 8) {
                            Dot(kind: kind)
                            Text(kind).font(.headline).foregroundStyle(Color.wOnSurface).multilineTextAlignment(.leading)
                        }
                    }
                }
                Spacer(minLength: 0)
                if !soon.isEmpty { Text(soon).font(.subheadline.weight(.semibold)).foregroundStyle(Color.wAccent) }
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .accessibilityElement(children: .combine)
        }
    }
}

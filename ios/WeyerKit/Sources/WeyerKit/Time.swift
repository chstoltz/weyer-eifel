import Foundation

/// Zeitangaben der Internetseite sind Ortszeit; gerechnet und geschrieben wird für Europe/Berlin auf Deutsch.
public enum Berlin {
    public static let zone = TimeZone(identifier: "Europe/Berlin") ?? .current
    public static let locale = Locale(identifier: "de_DE")
    public static let calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = zone
        c.locale = locale
        return c
    }()

    /// Datum nach Muster schreiben, z. B. „EEEE, d. MMMM“.
    public static func text(_ date: Date, _ pattern: String) -> String {
        let f = DateFormatter()
        f.calendar = calendar
        f.locale = locale
        f.timeZone = zone
        f.dateFormat = pattern
        return f.string(from: date)
    }
}

/// Ein Kalendertag.
public struct Day: Hashable, Comparable, Sendable {
    public let year: Int, month: Int, day: Int

    public init(_ year: Int, _ month: Int, _ day: Int) { self.year = year; self.month = month; self.day = day }

    /// „2027-01-08“
    public init?(_ iso: String) {
        guard let g = Pattern.groups(#"^(\d{4})-(\d{2})-(\d{2})$"#, in: iso), let y = Int(g[1]), let m = Int(g[2]), let d = Int(g[3]),
              (1...12).contains(m), (1...31).contains(d) else { return nil }
        self.init(y, m, d)
    }

    public init(_ date: Date) {
        let c = Berlin.calendar.dateComponents([.year, .month, .day], from: date)
        self.init(c.year ?? 1970, c.month ?? 1, c.day ?? 1)
    }

    public static func today(_ now: Date = Date()) -> Day { Day(now) }

    public static func < (a: Day, b: Day) -> Bool { (a.year, a.month, a.day) < (b.year, b.month, b.day) }

    /// Beginn des Tages.
    public var date: Date { Berlin.calendar.date(from: DateComponents(year: year, month: month, day: day)) ?? Date(timeIntervalSince1970: 0) }

    public func adding(days: Int) -> Day { Day(Berlin.calendar.date(byAdding: .day, value: days, to: date) ?? date) }

    public func text(_ pattern: String) -> String { Berlin.text(date, pattern) }
}

/// Tag mit Uhrzeit, wie sie am Ort gilt.
public struct Moment: Hashable, Comparable, Sendable {
    public let day: Day, hour: Int, minute: Int

    public init(_ day: Day, _ hour: Int, _ minute: Int) { self.day = day; self.hour = hour; self.minute = minute }

    /// „2027-01-08T19:00“, was danach steht, zählt nicht.
    public init?(_ iso: String) {
        guard let g = Pattern.groups(#"^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})"#, in: iso), let d = Day(g[1]), let h = Int(g[2]), let m = Int(g[3]), h < 24, m < 60 else { return nil }
        self.init(d, h, m)
    }

    public static func < (a: Moment, b: Moment) -> Bool { a.day != b.day ? a.day < b.day : (a.hour, a.minute) < (b.hour, b.minute) }

    public var date: Date {
        Berlin.calendar.date(from: DateComponents(year: day.year, month: day.month, day: day.day, hour: hour, minute: minute)) ?? day.date
    }

    /// „19:00“
    public var clock: String { "\(hour):" + (minute < 10 ? "0" : "") + "\(minute)" }
}

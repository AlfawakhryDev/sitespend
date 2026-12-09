import Foundation

enum Format {
    private static let currency: NumberFormatter = {
        let f = NumberFormatter()
        f.numberStyle = .currency
        f.currencyCode = "EGP"
        f.maximumFractionDigits = 0
        f.locale = Locale(identifier: "en_US")
        return f
    }()

    static func money(_ value: Decimal) -> String {
        currency.string(from: value as NSDecimalNumber) ?? "EGP \(value)"
    }

    static func moneyShort(_ value: Decimal) -> String {
        let d = NSDecimalNumber(decimal: value).doubleValue
        if abs(d) >= 1_000_000 { return String(format: "EGP %.1fM", d / 1_000_000) }
        if abs(d) >= 1_000 { return String(format: "EGP %.0fK", d / 1_000) }
        return String(format: "EGP %.0f", d)
    }

    private static let isoDay: DateFormatter = {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = TimeZone(identifier: "UTC")
        f.dateFormat = "yyyy-MM-dd"
        return f
    }()

    private static let shortDay: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_GB")
        f.timeZone = TimeZone(identifier: "UTC")
        f.setLocalizedDateFormatFromTemplate("d MMM")
        return f
    }()

    static func day(_ date: Date) -> String { isoDay.string(from: date) }
    static func date(fromDay day: String) -> Date? { isoDay.date(from: String(day.prefix(10))) }

    static func shortDate(_ day: String) -> String {
        guard let date = date(fromDay: day) else { return day }
        return shortDay.string(from: date)
    }

    static func monthName(_ yyyyMM: String) -> String {
        guard let date = isoDay.date(from: yyyyMM + "-01") else { return yyyyMM }
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_GB")
        f.timeZone = TimeZone(identifier: "UTC")
        f.dateFormat = "MMM"
        return f.string(from: date)
    }
}

import Foundation

/// A project's budget runway: the share already approved, the share awaiting review, and a plain-language
/// line about when the money runs out. Same rules as the web app, so both clients tell the same story.
struct Runway: Equatable {
    let approvedFraction: Double
    let pendingFraction: Double
    let overflow: Bool
    let note: String

    init(budget: Decimal, approved: Decimal, pending: Decimal, forecast: Forecast) {
        let b = NSDecimalNumber(decimal: budget).doubleValue
        let a = NSDecimalNumber(decimal: approved).doubleValue
        let p = NSDecimalNumber(decimal: pending).doubleValue
        func share(_ v: Double) -> Double { b > 0 ? max(0, v / b) : 0 }
        approvedFraction = min(share(a), 1)
        pendingFraction = min(share(p), 1 - approvedFraction)
        overflow = share(a + p) > 1

        switch forecast.risk {
        case .over:
            note = a >= b ? "Budget used up" : "Pending spend would break the budget"
        default:
            if let days = forecast.daysLeft, let date = forecast.runOutDate {
                note = "Runs out \(Format.shortDate(date)) at current pace (\(days) days)"
            } else {
                note = "No approved spend in the last 30 days"
            }
        }
    }

    init(project: ProjectSummary) {
        self.init(budget: project.budget, approved: project.approved, pending: project.pending, forecast: project.forecast)
    }
}

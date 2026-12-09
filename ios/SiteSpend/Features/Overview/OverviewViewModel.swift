import Foundation
import Observation

@MainActor
@Observable
final class OverviewViewModel {
    private(set) var state: Loadable<Dashboard> = .idle
    private(set) var briefing: String?
    private(set) var briefingError: String?
    private(set) var isBriefing = false

    private let service: SpendService

    init(service: SpendService) {
        self.service = service
    }

    func load() async {
        if state.value == nil { state = .loading }
        do {
            state = .loaded(try await service.dashboard())
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    /// Projects most at risk first, so the screen leads with what needs attention.
    var projectsByRisk: [ProjectSummary] {
        (state.value?.projects ?? []).sorted { $0.forecast.risk.rank > $1.forecast.risk.rank }
    }

    var headline: String {
        guard let d = state.value else { return "" }
        if d.projectsAtRisk > 0 {
            return "\(d.projectsAtRisk) of \(d.projectCount) projects could run out of budget within 30 days."
        }
        return "\(d.projectCount) active projects, none at risk this month."
    }

    func writeBriefing(refresh: Bool) async {
        isBriefing = true
        briefingError = nil
        defer { isBriefing = false }
        do {
            briefing = try await service.insights(refresh: refresh)
        } catch {
            briefingError = error.localizedDescription
        }
    }
}

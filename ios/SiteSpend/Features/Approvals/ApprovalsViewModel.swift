import Foundation
import Observation

@MainActor
@Observable
final class ApprovalsViewModel {
    private(set) var state: Loadable<[Expense]> = .idle
    private(set) var working: Set<Int> = []
    private(set) var errors: [Int: String] = [:]
    var notes: [Int: String] = [:]

    private let service: SpendService
    private let currentUserId: Int

    init(service: SpendService, currentUserId: Int) {
        self.service = service
        self.currentUserId = currentUserId
    }

    func load() async {
        if state.value == nil { state = .loading }
        do { state = .loaded(try await service.pendingExpenses()) } catch { state = .failed(error.localizedDescription) }
    }

    var flaggedCount: Int { state.value?.filter { $0.reviewFlag != nil }.count ?? 0 }

    /// Separation of duties: the API refuses it too, but the app doesn't offer it.
    func canReview(_ expense: Expense) -> Bool { expense.submittedById != currentUserId }

    func approve(_ expense: Expense) async {
        await review(expense) { try await self.service.approve(expenseId: expense.id) }
    }

    func reject(_ expense: Expense) async {
        let note = notes[expense.id, default: ""].trimmingCharacters(in: .whitespacesAndNewlines)
        guard !note.isEmpty else {
            errors[expense.id] = "Add a reason so the site team knows what to fix."
            return
        }
        await review(expense) { try await self.service.reject(expenseId: expense.id, note: note) }
    }

    private func review(_ expense: Expense, _ action: @escaping () async throws -> Expense) async {
        working.insert(expense.id)
        errors[expense.id] = nil
        defer { working.remove(expense.id) }
        do {
            _ = try await action()
            if case .loaded(let items) = state {
                state = .loaded(items.filter { $0.id != expense.id })
            }
        } catch {
            errors[expense.id] = error.localizedDescription
        }
    }
}

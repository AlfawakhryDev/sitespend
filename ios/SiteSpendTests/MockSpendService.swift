import Foundation
@testable import SiteSpend

/// Controllable fake for view model tests: each call returns what the test sets, or throws its error.
final class MockSpendService: SpendService, @unchecked Sendable {
    var loginResult: Result<Session, Error> = .success(Fixtures.session)
    var pending: [Expense] = []
    var approveError: Error?
    var rejectedNotes: [Int: String] = [:]
    var upload: Result<ReceiptUpload, Error> = .success(ReceiptUpload(receiptKey: "1/r.jpg", extracted: nil, aiMessage: nil))
    var submitted: [(Int, NewExpense)] = []
    var answer: Result<String, Error> = .success("Answer")

    func login(email: String, password: String) async throws -> Session { try loginResult.get() }
    func signup(company: String, name: String, email: String, password: String) async throws -> Session { try loginResult.get() }
    func deleteAccount() async throws {}
    func dashboard() async throws -> Dashboard { throw APIError.invalidResponse }
    func projects() async throws -> [ProjectSummary] { [Fixtures.project] }
    func project(id: Int) async throws -> ProjectSummary { Fixtures.project }
    func createProject(_ project: NewProject) async throws -> ProjectSummary { Fixtures.project }
    func expenses(status: ExpenseStatus?) async throws -> [Expense] { pending }
    func expenses(projectId: Int) async throws -> [Expense] { pending }
    func submitExpense(projectId: Int, _ expense: NewExpense) async throws -> Expense {
        submitted.append((projectId, expense))
        return Fixtures.expense(id: 99, submittedBy: 2)
    }
    func pendingExpenses() async throws -> [Expense] { pending }
    func approve(expenseId: Int) async throws -> Expense {
        if let approveError { throw approveError }
        return Fixtures.expense(id: expenseId, submittedBy: 2)
    }
    func reject(expenseId: Int, note: String) async throws -> Expense {
        rejectedNotes[expenseId] = note
        return Fixtures.expense(id: expenseId, submittedBy: 2)
    }
    func receiptLink(expenseId: Int) async throws -> URL { URL(string: "https://example.com/r")! }
    func uploadReceipt(_ data: Data, fileName: String, mimeType: String) async throws -> ReceiptUpload { try upload.get() }
    func ask(_ question: String) async throws -> String { try answer.get() }
    func insights(refresh: Bool) async throws -> String { "Insights" }
    func team() async throws -> Team { Team(members: [], invites: []) }
    func invite(email: String, role: Role) async throws -> CreatedInvite {
        CreatedInvite(id: 1, email: email, role: role, token: "t", expiresAt: "2026-12-17T00:00:00Z")
    }
}

enum Fixtures {
    static let user = User(id: 1, email: "finance@sitespend.dev", fullName: "Sara Nabil", role: .finance,
                           companyId: 1, companyName: "Nile Builders", demoCompany: false)
    static let session = Session(token: "token-123", user: user)
    static let project = ProjectSummary(id: 5, name: "Tower", client: "Nile", location: nil, budget: 1000, approved: 500,
                                        pending: 200, remaining: 500,
                                        forecast: Forecast(risk: .ok, burnPerDay: 10, daysLeft: 50, runOutDate: "2027-01-30"))

    static func expense(id: Int, submittedBy: Int, flag: String? = nil) -> Expense {
        Expense(id: id, projectId: 5, projectName: "Tower", description: "Cement", vendor: "Suez Cement",
                category: .materials, amount: 400, expenseDate: "2026-12-01", status: .pending,
                submittedById: submittedBy, submittedBy: "Omar", reviewedBy: nil, reviewNote: nil,
                hasReceipt: false, aiFlagLevel: flag, aiFlagReason: flag == nil ? nil : "Looks like a duplicate")
    }
}

struct TestError: LocalizedError {
    let message: String
    var errorDescription: String? { message }
}

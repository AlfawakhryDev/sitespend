import Foundation

/// Canned data for SwiftUI previews and as the environment default.
struct PreviewSpendService: SpendService {
    static let user = User(id: 1, email: "finance@sitespend.dev", fullName: "Sara Nabil", role: .finance,
                           companyId: 1, companyName: "Nile Builders (demo)", demoCompany: true)
    static let project = ProjectSummary(id: 1, name: "New Capital Retail Fit-out", client: "Horizon Malls",
                                        location: "New Administrative Capital", budget: 80000, approved: 59000,
                                        pending: 6900, remaining: 21000,
                                        forecast: Forecast(risk: .high, burnPerDay: 1043, daysLeft: 20, runOutDate: "2026-12-30"))
    static let expense = Expense(id: 7, projectId: 1, projectName: "New Capital Retail Fit-out",
                                 description: "Rebar delivery, floors 11-12", vendor: "Ezz Steel", category: .materials,
                                 amount: 12400, expenseDate: "2026-12-02", status: .pending, submittedById: 2,
                                 submittedBy: "Omar Hassan", reviewedBy: nil, reviewNote: nil, hasReceipt: true,
                                 aiFlagLevel: "high", aiFlagReason: "Possible duplicate: same vendor and amount as an approved expense 1 day earlier")

    func login(email: String, password: String) async throws -> Session { Session(token: "t", user: Self.user) }
    func signup(company: String, name: String, email: String, password: String) async throws -> Session { Session(token: "t", user: Self.user) }
    func deleteAccount() async throws {}
    static let months: [MonthTotal] = [
        MonthTotal(month: "2026-07", approved: 20000, pending: 0),
        MonthTotal(month: "2026-08", approved: 24000, pending: 0),
        MonthTotal(month: "2026-09", approved: 28000, pending: 0),
        MonthTotal(month: "2026-10", approved: 32000, pending: 0),
        MonthTotal(month: "2026-11", approved: 36000, pending: 0),
        MonthTotal(month: "2026-12", approved: 40000, pending: 30500),
    ]

    func dashboard() async throws -> Dashboard {
        let categories: [CategoryTotal] = [CategoryTotal(category: .materials, amount: 120000)]
        return Dashboard(totalBudget: 730000, approved: 245000, pending: 30500, remaining: 485000, projectCount: 3,
                         projectsAtRisk: 1, pendingCount: 3, flaggedCount: 1, monthly: Self.months,
                         byCategory: categories, projects: [Self.project], recent: [Self.expense])
    }

    func projects() async throws -> [ProjectSummary] { [Self.project] }
    func project(id: Int) async throws -> ProjectSummary { Self.project }
    func createProject(_ project: NewProject) async throws -> ProjectSummary { Self.project }
    func expenses(status: ExpenseStatus?) async throws -> [Expense] { [Self.expense] }
    func expenses(projectId: Int) async throws -> [Expense] { [Self.expense] }
    func submitExpense(projectId: Int, _ expense: NewExpense) async throws -> Expense { Self.expense }
    func pendingExpenses() async throws -> [Expense] { [Self.expense] }
    func approve(expenseId: Int) async throws -> Expense { Self.expense }
    func reject(expenseId: Int, note: String) async throws -> Expense { Self.expense }
    func receiptLink(expenseId: Int) async throws -> URL { URL(string: "https://example.com")! }
    func uploadReceipt(_ data: Data, fileName: String, mimeType: String) async throws -> ReceiptUpload {
        ReceiptUpload(receiptKey: "1/x.jpg", extracted: nil, aiMessage: nil)
    }
    func ask(_ question: String) async throws -> String { "The New Capital Retail Fit-out runs out first, around 30 Dec." }
    func insights(refresh: Bool) async throws -> String { "• New Capital Retail Fit-out could run out in 20 days." }
    func team() async throws -> Team { Team(members: [], invites: []) }
    func invite(email: String, role: Role) async throws -> CreatedInvite {
        CreatedInvite(id: 1, email: email, role: role, token: "abc", expiresAt: "2026-12-17T00:00:00Z")
    }
}

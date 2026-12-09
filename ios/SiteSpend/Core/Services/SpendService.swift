import Foundation

/// Everything the app asks of the backend. Views and view models depend on this protocol, never on
/// URLSession, so tests and previews swap in a fake.
protocol SpendService: Sendable {
    func login(email: String, password: String) async throws -> Session
    func signup(company: String, name: String, email: String, password: String) async throws -> Session
    func deleteAccount() async throws

    func dashboard() async throws -> Dashboard
    func projects() async throws -> [ProjectSummary]
    func project(id: Int) async throws -> ProjectSummary
    func createProject(_ project: NewProject) async throws -> ProjectSummary

    func expenses(status: ExpenseStatus?) async throws -> [Expense]
    func expenses(projectId: Int) async throws -> [Expense]
    func submitExpense(projectId: Int, _ expense: NewExpense) async throws -> Expense
    func pendingExpenses() async throws -> [Expense]
    func approve(expenseId: Int) async throws -> Expense
    func reject(expenseId: Int, note: String) async throws -> Expense
    func receiptLink(expenseId: Int) async throws -> URL
    func uploadReceipt(_ data: Data, fileName: String, mimeType: String) async throws -> ReceiptUpload

    func ask(_ question: String) async throws -> String
    func insights(refresh: Bool) async throws -> String

    func team() async throws -> Team
    func invite(email: String, role: Role) async throws -> CreatedInvite
}

struct LiveSpendService: SpendService {
    let client: APIClient

    private struct Credentials: Encodable { let email: String; let password: String }
    private struct Signup: Encodable { let companyName: String; let fullName: String; let email: String; let password: String }
    private struct Question: Encodable { let question: String }
    private struct Note: Encodable { let note: String }
    private struct InviteRequest: Encodable { let email: String; let role: Role }

    func login(email: String, password: String) async throws -> Session {
        try await client.send(.post("/auth/login", json: Credentials(email: email, password: password), requiresAuth: false))
    }

    func signup(company: String, name: String, email: String, password: String) async throws -> Session {
        try await client.send(.post("/auth/signup",
                                    json: Signup(companyName: company, fullName: name, email: email, password: password),
                                    requiresAuth: false))
    }

    func deleteAccount() async throws {
        let _: NoContent = try await client.send(.delete("/auth/account"))
    }

    func dashboard() async throws -> Dashboard { try await client.send(.get("/dashboard")) }
    func projects() async throws -> [ProjectSummary] { try await client.send(.get("/projects")) }
    func project(id: Int) async throws -> ProjectSummary { try await client.send(.get("/projects/\(id)")) }

    func createProject(_ project: NewProject) async throws -> ProjectSummary {
        try await client.send(.post("/projects", json: project))
    }

    func expenses(status: ExpenseStatus?) async throws -> [Expense] {
        try await client.send(.get("/expenses", query: status.map { [URLQueryItem(name: "status", value: $0.rawValue)] } ?? []))
    }

    func expenses(projectId: Int) async throws -> [Expense] {
        try await client.send(.get("/projects/\(projectId)/expenses"))
    }

    func submitExpense(projectId: Int, _ expense: NewExpense) async throws -> Expense {
        try await client.send(.post("/projects/\(projectId)/expenses", json: expense))
    }

    func pendingExpenses() async throws -> [Expense] { try await client.send(.get("/expenses/pending")) }
    func approve(expenseId: Int) async throws -> Expense { try await client.send(.post("/expenses/\(expenseId)/approve")) }

    func reject(expenseId: Int, note: String) async throws -> Expense {
        try await client.send(.post("/expenses/\(expenseId)/reject", json: Note(note: note)))
    }

    func receiptLink(expenseId: Int) async throws -> URL {
        let link: ReceiptLink = try await client.send(.get("/expenses/\(expenseId)/receipt"))
        guard let url = URL(string: link.url) else { throw APIError.invalidResponse }
        return url
    }

    func uploadReceipt(_ data: Data, fileName: String, mimeType: String) async throws -> ReceiptUpload {
        let form = MultipartForm(fieldName: "file", fileName: fileName, mimeType: mimeType, data: data)
        return try await client.send(Endpoint(method: .post, path: "/receipts", body: .multipart(form)))
    }

    func ask(_ question: String) async throws -> String {
        let answer: Answer = try await client.send(.post("/ai/ask", json: Question(question: question)))
        return answer.answer
    }

    func insights(refresh: Bool) async throws -> String {
        let result: Insights = try await client.send(.get("/ai/insights", query: refresh ? [URLQueryItem(name: "refresh", value: "true")] : []))
        return result.summary
    }

    func team() async throws -> Team { try await client.send(.get("/team")) }

    func invite(email: String, role: Role) async throws -> CreatedInvite {
        try await client.send(.post("/team/invites", json: InviteRequest(email: email, role: role)))
    }
}

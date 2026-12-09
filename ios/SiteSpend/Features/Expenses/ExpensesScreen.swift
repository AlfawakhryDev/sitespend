import SwiftUI

struct ExpensesScreen: View {
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service
    @State private var status: ExpenseStatus?
    @State private var state: Loadable<[Expense]> = .idle
    @State private var projects: [ProjectSummary] = []
    @State private var showNew = false

    var body: some View {
        NavigationStack {
            Group {
                switch state {
                case .idle, .loading: ProgressView()
                case .failed(let message): ErrorState(message: message) { await load() }
                case .loaded(let items):
                    if items.isEmpty {
                        ContentUnavailableView("No expenses here", systemImage: "list.bullet.rectangle",
                                               description: Text("Logged expenses show up here with their status."))
                    } else {
                        List(items) { expense in
                            NavigationLink { ExpenseDetailScreen(expense: expense) } label: { ExpenseRow(expense: expense) }
                        }
                        .refreshable { await load() }
                    }
                }
            }
            .navigationTitle("Expenses")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Menu {
                        Picker("Status", selection: $status) {
                            Text("All").tag(ExpenseStatus?.none)
                            ForEach(ExpenseStatus.allCases, id: \.self) { Text($0.title).tag(ExpenseStatus?.some($0)) }
                        }
                    } label: { Label("Filter", systemImage: "line.3.horizontal.decrease.circle") }
                }
                if session.user?.role.canLogSpend == true {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button { showNew = true } label: { Label("Log expense", systemImage: "plus") }
                    }
                }
            }
            .sheet(isPresented: $showNew) {
                NewExpenseScreen(projects: projects) { Task { await load() } }
            }
        }
        .task(id: status) { await load() }
    }

    private func load() async {
        if state.value == nil { state = .loading }
        do {
            async let items = service.expenses(status: status)
            async let all = service.projects()
            state = .loaded(try await items)
            projects = (try? await all) ?? projects
        } catch {
            state = .failed(error.localizedDescription)
        }
    }
}

struct ExpenseDetailScreen: View {
    let expense: Expense
    @Environment(\.spendService) private var service
    @Environment(\.openURL) private var openURL
    @State private var receiptError: String?

    var body: some View {
        List {
            Section {
                LabeledContent("Amount", value: Format.money(expense.amount))
                LabeledContent("Vendor", value: expense.vendor ?? "Not given")
                LabeledContent("Category", value: expense.category.title)
                LabeledContent("Date", value: Format.shortDate(expense.expenseDate))
                LabeledContent("Project", value: expense.projectName)
                LabeledContent("Logged by", value: expense.submittedBy)
                HStack { Text("Status"); Spacer(); StatusBadge(status: expense.status) }
                if let reviewer = expense.reviewedBy { LabeledContent("Reviewed by", value: reviewer) }
                if let note = expense.reviewNote { LabeledContent("Note", value: note) }
            }
            if expense.reviewFlag != nil {
                Section("Review flag") { FlagBanner(expense: expense) }
            }
            if expense.hasReceipt {
                Section {
                    Button("View receipt") {
                        Task {
                            do { openURL(try await service.receiptLink(expenseId: expense.id)) }
                            catch { receiptError = error.localizedDescription }
                        }
                    }
                    if let receiptError { Text(receiptError).foregroundStyle(Theme.danger) }
                } footer: {
                    Text("Receipts are private. Each view uses a link that expires after five minutes.")
                }
            }
        }
        .navigationTitle(expense.description)
        .navigationBarTitleDisplayMode(.inline)
    }
}

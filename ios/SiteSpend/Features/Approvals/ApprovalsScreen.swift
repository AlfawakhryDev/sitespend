import SwiftUI

struct ApprovalsScreen: View {
    var onChange: () async -> Void = {}
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service
    @State private var model: ApprovalsViewModel?

    var body: some View {
        NavigationStack {
            Group {
                if let model { content(model) } else { ProgressView() }
            }
            .navigationTitle("Approvals")
        }
        .task {
            if model == nil, let user = session.user {
                model = ApprovalsViewModel(service: service, currentUserId: user.id)
            }
            await model?.load()
        }
    }

    @ViewBuilder
    private func content(_ model: ApprovalsViewModel) -> some View {
        @Bindable var model = model
        switch model.state {
        case .idle, .loading: ProgressView()
        case .failed(let message): ErrorState(message: message) { await model.load() }
        case .loaded(let items):
            if items.isEmpty {
                ContentUnavailableView("All caught up", systemImage: "checkmark.seal",
                                       description: Text("New expenses from site teams appear here for review."))
            } else {
                List {
                    Section {
                        ForEach(items) { expense in card(expense, model: model) }
                    } header: {
                        Text("\(items.count) waiting\(model.flaggedCount > 0 ? ", \(model.flaggedCount) flagged" : ""). Oldest first.")
                    }
                }
                .refreshable { await model.load() }
            }
        }
    }

    private func card(_ expense: Expense, model: ApprovalsViewModel) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(Format.money(expense.amount)).font(.display(20)).monospacedDigit()
                Spacer()
                Text(expense.category.title).font(.caption).foregroundStyle(.secondary)
            }
            Text("\(expense.vendor ?? "Unknown vendor"): \(expense.description)")
            Text("\(expense.projectName), \(Format.shortDate(expense.expenseDate)), by \(expense.submittedBy)\(expense.hasReceipt ? "" : ", no receipt")")
                .font(.caption).foregroundStyle(.secondary)
            FlagBanner(expense: expense)

            if model.canReview(expense) {
                TextField("Reason, if you reject it", text: Binding(
                    get: { model.notes[expense.id, default: ""] },
                    set: { model.notes[expense.id] = $0 }))
                    .textFieldStyle(.roundedBorder)
                HStack {
                    Button("Reject", role: .destructive) { Task { await model.reject(expense); await onChange() } }
                        .buttonStyle(.bordered)
                    Spacer()
                    Button("Approve") { Task { await model.approve(expense); await onChange() } }
                        .buttonStyle(.borderedProminent)
                        .tint(Theme.ink)
                }
                .disabled(model.working.contains(expense.id))
            } else {
                Text("You logged this one, so someone else on your team reviews it.")
                    .font(.footnote).foregroundStyle(.secondary)
            }
            if let error = model.errors[expense.id] {
                Text(error).font(.footnote).foregroundStyle(Theme.danger)
            }
        }
        .padding(.vertical, 6)
    }
}

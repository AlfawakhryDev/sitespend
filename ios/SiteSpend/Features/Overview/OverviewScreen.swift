import Charts
import SwiftUI

struct OverviewScreen: View {
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service
    @State private var model: OverviewViewModel?
    @State private var showAccount = false
    @State private var showNewExpense = false

    var body: some View {
        NavigationStack {
            Group {
                if let model {
                    content(model)
                } else {
                    ProgressView()
                }
            }
            .navigationTitle(session.user?.companyName ?? "Overview")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { showAccount = true } label: { Image(systemName: "person.crop.circle") }
                        .accessibilityLabel("Account and team")
                }
                if session.user?.role.canLogSpend == true {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button { showNewExpense = true } label: { Label("Log expense", systemImage: "plus") }
                    }
                }
            }
            .navigationDestination(for: Route.self) { route in
                switch route {
                case .project(let project): ProjectDetailScreen(project: project)
                }
            }
            .sheet(isPresented: $showAccount) { AccountScreen() }
            .sheet(isPresented: $showNewExpense) {
                NewExpenseScreen(projects: model?.state.value?.projects ?? []) {
                    Task { await model?.load() }
                }
            }
        }
        .task {
            if model == nil { model = OverviewViewModel(service: service) }
            await model?.load()
        }
    }

    @ViewBuilder
    private func content(_ model: OverviewViewModel) -> some View {
        switch model.state {
        case .idle, .loading:
            ProgressView()
        case .failed(let message):
            ErrorState(message: message) { await model.load() }
        case .loaded(let d):
            List {
                Section {
                    VStack(alignment: .leading, spacing: 14) {
                        Text(model.headline).font(.subheadline).foregroundStyle(.secondary)
                        Grid(alignment: .leading, horizontalSpacing: 20, verticalSpacing: 12) {
                            GridRow {
                                figure("Budget", d.totalBudget)
                                figure("Approved", d.approved)
                            }
                            GridRow {
                                figure("Awaiting review", d.pending)
                                figure("Left to spend", d.remaining)
                            }
                        }
                    }
                    .padding(.vertical, 6)
                }

                Section("Budget runway") {
                    if d.projects.isEmpty {
                        Text("No projects yet. Finance adds projects with their budgets.").foregroundStyle(.secondary)
                    }
                    ForEach(model.projectsByRisk) { project in
                        NavigationLink(value: Route.project(project)) { RunwayRow(project: project) }
                    }
                }

                Section("Spend by month") {
                    SpendChart(months: d.monthly).frame(height: 180).padding(.vertical, 8)
                }

                Section {
                    if let briefing = model.briefing {
                        Text(briefing).font(.callout)
                    } else {
                        Text("A short read of which projects need attention and why, written from your figures.")
                            .font(.footnote).foregroundStyle(.secondary)
                    }
                    if let error = model.briefingError {
                        Text(error).font(.footnote).foregroundStyle(Theme.danger)
                    }
                    Button {
                        Task { await model.writeBriefing(refresh: model.briefing != nil) }
                    } label: {
                        HStack {
                            Text(model.briefing == nil ? "Write the briefing" : "Refresh")
                            if model.isBriefing { Spacer(); ProgressView() }
                        }
                    }
                    .disabled(model.isBriefing || d.projects.isEmpty)
                } header: {
                    Label("AI briefing", systemImage: "sparkles")
                }

                if !d.recent.isEmpty {
                    Section("Latest activity") {
                        ForEach(d.recent) { ExpenseRow(expense: $0) }
                    }
                }
            }
            .refreshable { await model.load() }
        }
    }

    private func figure(_ title: String, _ value: Decimal) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(Format.moneyShort(value)).font(.display(19)).monospacedDigit()
        }
    }
}

struct SpendChart: View {
    let months: [MonthTotal]

    private struct Bar: Identifiable {
        let id = UUID()
        let month: String
        let kind: String
        let value: Double
    }

    private var bars: [Bar] {
        months.flatMap { m in [
            Bar(month: Format.monthName(m.month), kind: "Approved", value: NSDecimalNumber(decimal: m.approved).doubleValue),
            Bar(month: Format.monthName(m.month), kind: "Awaiting review", value: NSDecimalNumber(decimal: m.pending).doubleValue),
        ] }
    }

    var body: some View {
        Chart(bars) { bar in
            BarMark(x: .value("Month", bar.month), y: .value("EGP", bar.value))
                .foregroundStyle(by: .value("Status", bar.kind))
        }
        .chartForegroundStyleScale(["Approved": Theme.steel, "Awaiting review": Theme.steelSoft])
        .chartYAxis {
            AxisMarks { value in
                AxisGridLine()
                AxisValueLabel { if let v = value.as(Double.self) { Text(Format.moneyShort(Decimal(v))) } }
            }
        }
        .accessibilityLabel("Spend per month for the last six months")
    }
}

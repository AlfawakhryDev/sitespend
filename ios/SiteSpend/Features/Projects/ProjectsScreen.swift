import Observation
import SwiftUI

@MainActor
@Observable
final class ProjectsViewModel {
    private(set) var state: Loadable<[ProjectSummary]> = .idle
    private let service: SpendService

    init(service: SpendService) { self.service = service }

    func load() async {
        if state.value == nil { state = .loading }
        do { state = .loaded(try await service.projects()) } catch { state = .failed(error.localizedDescription) }
    }

    func create(name: String, client: String, location: String, budget: Decimal) async throws {
        _ = try await service.createProject(NewProject(name: name, client: client, location: location, budget: budget))
        await load()
    }
}

struct ProjectsScreen: View {
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service
    @State private var model: ProjectsViewModel?
    @State private var showNew = false

    var body: some View {
        NavigationStack {
            Group {
                switch model?.state ?? .idle {
                case .idle, .loading: ProgressView()
                case .failed(let message): ErrorState(message: message) { await model?.load() }
                case .loaded(let projects):
                    if projects.isEmpty {
                        ContentUnavailableView("No projects yet", systemImage: "building.2",
                                               description: Text("Add a project and its budget to start tracking spend."))
                    } else {
                        List(projects) { project in
                            NavigationLink(value: Route.project(project)) { RunwayRow(project: project) }
                        }
                        .refreshable { await model?.load() }
                    }
                }
            }
            .navigationTitle("Projects")
            .toolbar {
                if session.user?.role.canCreateProjects == true {
                    Button { showNew = true } label: { Label("Add project", systemImage: "plus") }
                }
            }
            .navigationDestination(for: Route.self) { route in
                switch route {
                case .project(let project): ProjectDetailScreen(project: project)
                }
            }
            .sheet(isPresented: $showNew) {
                if let model { NewProjectSheet(model: model) }
            }
        }
        .task {
            if model == nil { model = ProjectsViewModel(service: service) }
            await model?.load()
        }
    }
}

private struct NewProjectSheet: View {
    let model: ProjectsViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var client = ""
    @State private var location = ""
    @State private var budget: Decimal?
    @State private var error: String?
    @State private var saving = false

    var body: some View {
        NavigationStack {
            Form {
                TextField("Project name", text: $name)
                TextField("Client", text: $client)
                TextField("Location", text: $location)
                TextField("Budget (EGP)", value: $budget, format: .number).keyboardType(.decimalPad)
                if let error { Text(error).foregroundStyle(Theme.danger) }
            }
            .navigationTitle("New project")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        Task {
                            saving = true
                            defer { saving = false }
                            do {
                                try await model.create(name: name, client: client, location: location, budget: budget ?? 0)
                                dismiss()
                            } catch { self.error = error.localizedDescription }
                        }
                    }
                    .disabled(saving || name.isEmpty || client.isEmpty || (budget ?? 0) <= 0)
                }
            }
        }
    }
}

struct ProjectDetailScreen: View {
    let project: ProjectSummary
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service
    @State private var current: ProjectSummary?
    @State private var expenses: Loadable<[Expense]> = .idle
    @State private var showNewExpense = false

    var body: some View {
        let p = current ?? project
        List {
            Section {
                VStack(alignment: .leading, spacing: 10) {
                    Text([p.client, p.location].compactMap { $0 }.joined(separator: ", ")).foregroundStyle(.secondary)
                    RunwayBar(runway: Runway(project: p), risk: p.forecast.risk)
                    HStack {
                        RiskBadge(risk: p.forecast.risk)
                        Spacer()
                        Text(Runway(project: p).note).font(.caption).foregroundStyle(.secondary)
                    }
                    LabeledContent("Budget", value: Format.money(p.budget))
                    LabeledContent("Approved", value: Format.money(p.approved))
                    LabeledContent("Awaiting review", value: Format.money(p.pending))
                    LabeledContent("Spending pace", value: "\(Format.money(p.forecast.burnPerDay))/day")
                }
                .padding(.vertical, 4)
            }
            Section("Expenses") {
                switch expenses {
                case .idle, .loading: ProgressView()
                case .failed(let message): Text(message).foregroundStyle(Theme.danger)
                case .loaded(let items):
                    if items.isEmpty { Text("Nothing logged on this project yet.").foregroundStyle(.secondary) }
                    ForEach(items) { expense in
                        NavigationLink { ExpenseDetailScreen(expense: expense) } label: {
                            ExpenseRow(expense: expense, showProject: false)
                        }
                    }
                }
            }
        }
        .navigationTitle(p.name)
        .toolbar {
            if session.user?.role.canLogSpend == true {
                Button { showNewExpense = true } label: { Label("Log expense", systemImage: "plus") }
            }
        }
        .sheet(isPresented: $showNewExpense) {
            NewExpenseScreen(projects: [p], defaultProjectId: p.id) { Task { await load() } }
        }
        .refreshable { await load() }
        .task { await load() }
    }

    private func load() async {
        async let summary = service.project(id: project.id)
        async let items = service.expenses(projectId: project.id)
        do {
            current = try await summary
            expenses = .loaded(try await items)
        } catch {
            expenses = .failed(error.localizedDescription)
        }
    }
}

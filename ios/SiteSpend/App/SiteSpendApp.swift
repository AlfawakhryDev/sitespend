import SwiftUI

@main
struct SiteSpendApp: App {
    @State private var env = AppEnvironment.live()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(env.session)
                .environment(\.spendService, env.service)
                .tint(Theme.ink)
        }
    }
}

struct RootView: View {
    @Environment(SessionStore.self) private var session

    var body: some View {
        if let user = session.user {
            MainTabs(user: user)
        } else {
            AuthFlow()
        }
    }
}

struct MainTabs: View {
    let user: User
    @Environment(\.spendService) private var service
    @State private var pendingCount = 0

    var body: some View {
        TabView {
            OverviewScreen()
                .tabItem { Label("Overview", systemImage: "chart.bar.xaxis") }
            ProjectsScreen()
                .tabItem { Label("Projects", systemImage: "building.2") }
            ExpensesScreen()
                .tabItem { Label("Expenses", systemImage: "list.bullet.rectangle") }
            if user.role.canReview {
                ApprovalsScreen(onChange: refreshPending)
                    .tabItem { Label("Approvals", systemImage: "checkmark.seal") }
                    .badge(pendingCount)
            }
            AskScreen()
                .tabItem { Label("Ask", systemImage: "sparkles") }
        }
        .task { await refreshPending() }
    }

    private func refreshPending() async {
        guard user.role.canReview else { return }
        pendingCount = (try? await service.pendingExpenses().count) ?? 0
    }
}

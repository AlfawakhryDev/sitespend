import SwiftUI

struct AccountScreen: View {
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service
    @Environment(\.dismiss) private var dismiss
    @State private var team: Loadable<Team> = .idle
    @State private var inviteEmail = ""
    @State private var inviteRole: Role = .siteManager
    @State private var inviteLink: URL?
    @State private var message: String?
    @State private var confirmDelete = false

    private let webBase = URL(string: "https://diljcsh390fss.cloudfront.net")!

    var body: some View {
        NavigationStack {
            List {
                if let user = session.user {
                    Section {
                        LabeledContent("Name", value: user.fullName)
                        LabeledContent("Email", value: user.email)
                        LabeledContent("Role", value: user.role.title)
                        LabeledContent("Company", value: user.companyName)
                    }
                    if user.role == .owner {
                        Section {
                            TextField("name@company.com", text: $inviteEmail)
                                .keyboardType(.emailAddress).textInputAutocapitalization(.never).autocorrectionDisabled()
                            Picker("Role", selection: $inviteRole) {
                                Text("Site manager: logs spend").tag(Role.siteManager)
                                Text("Finance: approves spend").tag(Role.finance)
                            }
                            Button("Create invite link") { Task { await invite() } }.disabled(inviteEmail.isEmpty)
                            if let inviteLink {
                                ShareLink(item: inviteLink, message: Text("Join \(user.companyName) on SiteSpend")) {
                                    Label("Share invite link", systemImage: "square.and.arrow.up")
                                }
                            }
                        } header: { Text("Invite a teammate") } footer: {
                            Text("The link works once and expires in 7 days.")
                        }
                    }
                    Section("Team") {
                        switch team {
                        case .loaded(let t):
                            ForEach(t.members) { m in
                                LabeledContent(m.fullName, value: m.role.title)
                            }
                            ForEach(t.invites) { i in
                                LabeledContent(i.email, value: "Invited")
                            }
                        case .failed(let error): Text(error).foregroundStyle(Theme.danger)
                        default: ProgressView()
                        }
                    }
                    if let message { Section { Text(message).foregroundStyle(Theme.danger) } }
                    Section {
                        Button("Sign out") { session.signOut(); dismiss() }
                        Button("Delete my account", role: .destructive) { confirmDelete = true }
                            .disabled(user.demoCompany)
                    } footer: {
                        Text(user.demoCompany
                             ? "The shared demo accounts can't be deleted."
                             : "Deleting removes your name and email and signs you out. Expenses you logged stay on your company's records.")
                    }
                }
            }
            .navigationTitle("Account")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
            .confirmationDialog("Delete your account?", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("Delete account", role: .destructive) { Task { await deleteAccount() } }
            } message: {
                Text("This can't be undone.")
            }
        }
        .task { await loadTeam() }
    }

    private func loadTeam() async {
        do { team = .loaded(try await service.team()) } catch { team = .failed(error.localizedDescription) }
    }

    private func invite() async {
        message = nil
        do {
            let created = try await service.invite(email: inviteEmail, role: inviteRole)
            var components = URLComponents(url: webBase.appendingPathComponent("invite"), resolvingAgainstBaseURL: false)
            components?.queryItems = [URLQueryItem(name: "token", value: created.token)]
            inviteLink = components?.url
            inviteEmail = ""
            await loadTeam()
        } catch {
            message = error.localizedDescription
        }
    }

    private func deleteAccount() async {
        do {
            try await service.deleteAccount()
            session.signOut()
            dismiss()
        } catch {
            message = error.localizedDescription
        }
    }
}

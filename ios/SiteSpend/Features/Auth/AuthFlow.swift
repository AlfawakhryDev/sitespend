import SwiftUI

struct AuthFlow: View {
    @Environment(SessionStore.self) private var session
    @Environment(\.spendService) private var service

    var body: some View {
        AuthForm(model: AuthViewModel(service: service, session: session))
    }
}

private struct AuthForm: View {
    @State var model: AuthViewModel
    @FocusState private var focused: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 22) {
                HStack(spacing: 10) {
                    Rectangle().fill(Theme.safety).frame(width: 14, height: 14).rotationEffect(.degrees(45))
                    Text("SiteSpend").font(.display(22))
                }
                .padding(.top, 24)

                Text("Know when each site runs out of money, before it does.")
                    .font(.display(28))
                    .fixedSize(horizontal: false, vertical: true)

                RunwayRow(project: PreviewSpendService.project)
                    .padding(14)
                    .background(.background, in: RoundedRectangle(cornerRadius: 12))

                Picker("Mode", selection: $model.mode) {
                    Text("Sign in").tag(AuthViewModel.Mode.signIn)
                    Text("Create company").tag(AuthViewModel.Mode.signUp)
                }
                .pickerStyle(.segmented)

                VStack(spacing: 12) {
                    if model.mode == .signUp {
                        field("Company name", text: $model.company, content: .organizationName)
                        field("Your name", text: $model.name, content: .name)
                    }
                    field("Email", text: $model.email, content: .emailAddress, keyboard: .emailAddress)
                    SecureField("Password", text: $model.password)
                        .textContentType(model.mode == .signIn ? .password : .newPassword)
                        .padding(12)
                        .background(.background, in: RoundedRectangle(cornerRadius: 10))
                        .focused($focused)
                    if model.mode == .signUp {
                        Text(model.fieldErrors["password"].map { "Password \($0)" } ?? "At least 10 characters")
                            .font(.caption)
                            .foregroundStyle(model.fieldErrors["password"] == nil ? Color.secondary : Theme.danger)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }

                if let error = model.error {
                    Text(error).font(.footnote).foregroundStyle(Theme.danger)
                }

                Button {
                    focused = false
                    Task { await model.submit() }
                } label: {
                    if model.isWorking { ProgressView() } else {
                        Text(model.mode == .signIn ? "Sign in" : "Create account")
                    }
                }
                .buttonStyle(PrimaryButtonStyle())
                .disabled(!model.canSubmit)

                if model.mode == .signIn {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Try the demo company").font(.subheadline.weight(.semibold))
                        HStack {
                            Button("Finance") { model.useDemo("finance@sitespend.dev") }
                            Button("Site manager") { model.useDemo("manager@sitespend.dev") }
                        }
                        .buttonStyle(.bordered)
                    }
                }
            }
            .padding(20)
        }
        .background(Theme.paper)
        .scrollDismissesKeyboard(.interactively)
    }

    private func field(_ title: String, text: Binding<String>, content: UITextContentType,
                       keyboard: UIKeyboardType = .default) -> some View {
        TextField(title, text: text)
            .textContentType(content)
            .keyboardType(keyboard)
            .textInputAutocapitalization(keyboard == .emailAddress ? .never : .words)
            .autocorrectionDisabled(keyboard == .emailAddress)
            .padding(12)
            .background(.background, in: RoundedRectangle(cornerRadius: 10))
            .focused($focused)
    }
}

#Preview {
    AuthFlow()
        .environment(SessionStore(persistence: InMemorySessionPersistence(), tokens: TokenBox()))
}

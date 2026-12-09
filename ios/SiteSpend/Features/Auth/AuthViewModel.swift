import Foundation
import Observation

@MainActor
@Observable
final class AuthViewModel {
    enum Mode { case signIn, signUp }

    var mode: Mode = .signIn
    var company = ""
    var name = ""
    var email = ""
    var password = ""
    private(set) var isWorking = false
    private(set) var error: String?
    private(set) var fieldErrors: [String: String] = [:]

    private let service: SpendService
    private let session: SessionStore

    init(service: SpendService, session: SessionStore) {
        self.service = service
        self.session = session
    }

    var canSubmit: Bool {
        let base = !email.trimmingCharacters(in: .whitespaces).isEmpty && !password.isEmpty
        switch mode {
        case .signIn: return base && !isWorking
        case .signUp: return base && password.count >= 10 && !company.isEmpty && !name.isEmpty && !isWorking
        }
    }

    func useDemo(_ email: String) {
        mode = .signIn
        self.email = email
        password = "demo1234"
    }

    func submit() async {
        isWorking = true
        error = nil
        fieldErrors = [:]
        defer { isWorking = false }
        do {
            let result: Session
            switch mode {
            case .signIn:
                result = try await service.login(email: email.trimmingCharacters(in: .whitespaces), password: password)
            case .signUp:
                result = try await service.signup(company: company, name: name,
                                                  email: email.trimmingCharacters(in: .whitespaces), password: password)
            }
            password = ""
            session.signIn(result)
        } catch let apiError as APIError {
            error = apiError.errorDescription
            fieldErrors = apiError.fieldErrors
        } catch {
            self.error = error.localizedDescription
        }
    }
}

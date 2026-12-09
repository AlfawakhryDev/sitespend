import Foundation
import SwiftUI

/// Composition root: builds the object graph once at launch and hands it to the views.
@MainActor
final class AppEnvironment {
    let session: SessionStore
    let service: SpendService

    init(session: SessionStore, service: SpendService) {
        self.session = session
        self.service = service
    }

    static func live() -> AppEnvironment {
        let base = (Bundle.main.object(forInfoDictionaryKey: "SiteSpendAPIBaseURL") as? String)
            .flatMap(URL.init(string:)) ?? URL(string: "https://diljcsh390fss.cloudfront.net")!
        let tokens = TokenBox()
        let session = SessionStore(persistence: KeychainSessionPersistence(), tokens: tokens)
        let client = HTTPAPIClient(baseURL: base, tokens: tokens, onUnauthorized: {
            Task { @MainActor in session.signOut() }
        })
        return AppEnvironment(session: session, service: LiveSpendService(client: client))
    }
}

private struct SpendServiceKey: EnvironmentKey {
    static let defaultValue: SpendService = PreviewSpendService()
}

extension EnvironmentValues {
    var spendService: SpendService {
        get { self[SpendServiceKey.self] }
        set { self[SpendServiceKey.self] = newValue }
    }
}

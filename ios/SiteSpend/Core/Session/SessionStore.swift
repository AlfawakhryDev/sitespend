import Foundation
import Observation

/// Single source of truth for who is signed in. Restores the session from the Keychain at launch,
/// keeps the network layer's token in step, and signs out when the API rejects the token.
@MainActor
@Observable
final class SessionStore {
    private(set) var session: Session?
    private let persistence: SessionPersistence
    private let tokens: TokenBox

    init(persistence: SessionPersistence, tokens: TokenBox) {
        self.persistence = persistence
        self.tokens = tokens
        if let data = persistence.load(), let saved = try? JSONCoding.decoder.decode(Session.self, from: data) {
            session = saved
            tokens.value = saved.token
        }
    }

    var user: User? { session?.user }

    func signIn(_ session: Session) {
        self.session = session
        tokens.value = session.token
        if let data = try? JSONCoding.encoder.encode(session) {
            persistence.save(data)
        }
    }

    func signOut() {
        session = nil
        tokens.value = nil
        persistence.clear()
    }
}

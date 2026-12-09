import Foundation

/// Errors shown to people. The server's own message is kept because it is written for them
/// ("Approving this expense would exceed the project budget by 50.00").
enum APIError: LocalizedError, Equatable {
    case server(status: Int, message: String, fieldErrors: [String: String])
    case unauthorized
    case offline
    case invalidResponse

    var errorDescription: String? {
        switch self {
        case .server(let status, let message, _):
            return status == 403 ? "Your role can't do that." : message
        case .unauthorized:
            return "Your session ended. Sign in again."
        case .offline:
            return "You're offline. Check your connection and try again."
        case .invalidResponse:
            return "Something went wrong. Try again."
        }
    }

    var fieldErrors: [String: String] {
        if case .server(_, _, let fields) = self { return fields }
        return [:]
    }

    /// The API's error body: `{ status, message, fieldErrors, timestamp }`.
    struct Body: Decodable {
        let message: String?
        let fieldErrors: [String: String]?
    }
}

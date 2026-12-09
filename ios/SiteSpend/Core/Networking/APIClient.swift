import Foundation

protocol APIClient: Sendable {
    func send<Response: Decodable>(_ endpoint: Endpoint<Response>) async throws -> Response
}

/// Holds the bearer token for the network layer. The session store writes it; requests read it.
final class TokenBox: @unchecked Sendable {
    private let lock = NSLock()
    private var token: String?

    var value: String? {
        get { lock.withLock { token } }
        set { lock.withLock { token = newValue } }
    }
}

final class HTTPAPIClient: APIClient, @unchecked Sendable {
    private let baseURL: URL
    private let session: URLSession
    private let tokens: TokenBox
    private let onUnauthorized: @Sendable () -> Void

    init(baseURL: URL, session: URLSession = .shared, tokens: TokenBox,
         onUnauthorized: @escaping @Sendable () -> Void = {}) {
        self.baseURL = baseURL
        self.session = session
        self.tokens = tokens
        self.onUnauthorized = onUnauthorized
    }

    func send<Response: Decodable>(_ endpoint: Endpoint<Response>) async throws -> Response {
        let request = try makeRequest(endpoint)
        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch let error as URLError where [.notConnectedToInternet, .networkConnectionLost, .timedOut].contains(error.code) {
            throw APIError.offline
        }
        guard let http = response as? HTTPURLResponse else { throw APIError.invalidResponse }

        switch http.statusCode {
        case 200..<300:
            if Response.self == NoContent.self || data.isEmpty {
                if let empty = NoContent() as? Response { return empty }
            }
            do {
                return try JSONCoding.decoder.decode(Response.self, from: data)
            } catch {
                throw APIError.invalidResponse
            }
        case 401 where endpoint.requiresAuth:
            onUnauthorized()
            throw APIError.unauthorized
        default:
            let body = try? JSONCoding.decoder.decode(APIError.Body.self, from: data)
            throw APIError.server(status: http.statusCode,
                                  message: body?.message ?? "Something went wrong (\(http.statusCode)). Try again.",
                                  fieldErrors: body?.fieldErrors ?? [:])
        }
    }

    /// Pure function from an endpoint to a URLRequest, so request building is unit-tested on its own.
    func makeRequest<Response>(_ endpoint: Endpoint<Response>) throws -> URLRequest {
        guard var components = URLComponents(url: baseURL.appendingPathComponent("api" + endpoint.path),
                                             resolvingAgainstBaseURL: false) else {
            throw APIError.invalidResponse
        }
        if !endpoint.query.isEmpty { components.queryItems = endpoint.query }
        guard let url = components.url else { throw APIError.invalidResponse }

        var request = URLRequest(url: url, timeoutInterval: 60)
        request.httpMethod = endpoint.method.rawValue
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if endpoint.requiresAuth, let token = tokens.value {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        switch endpoint.body {
        case .json(let data):
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            request.httpBody = data
        case .multipart(let form):
            request.setValue(form.contentType, forHTTPHeaderField: "Content-Type")
            request.httpBody = form.encoded()
        case .none:
            break
        }
        return request
    }
}

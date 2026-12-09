import Foundation

enum HTTPMethod: String {
    case get = "GET", post = "POST", delete = "DELETE"
}

/// A typed description of one API call. Building requests from values keeps every call testable
/// without a network, and the response type is fixed at compile time.
struct Endpoint<Response: Decodable> {
    enum Body {
        case json(Data)
        case multipart(MultipartForm)
    }

    var method: HTTPMethod = .get
    var path: String
    var query: [URLQueryItem] = []
    var body: Body?
    var requiresAuth = true

    static func get(_ path: String, query: [URLQueryItem] = []) -> Endpoint {
        Endpoint(method: .get, path: path, query: query)
    }

    static func post<B: Encodable>(_ path: String, json body: B, requiresAuth: Bool = true) -> Endpoint {
        Endpoint(method: .post, path: path, body: .json(try! JSONCoding.encoder.encode(body)), requiresAuth: requiresAuth)
    }

    static func post(_ path: String) -> Endpoint {
        Endpoint(method: .post, path: path)
    }

    static func delete(_ path: String) -> Endpoint {
        Endpoint(method: .delete, path: path)
    }
}

/// For calls that return 204 No Content.
struct NoContent: Decodable {}

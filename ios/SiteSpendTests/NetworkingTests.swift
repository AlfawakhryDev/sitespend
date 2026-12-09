import XCTest
@testable import SiteSpend

final class StubURLProtocol: URLProtocol {
    nonisolated(unsafe) static var handler: ((URLRequest) -> (Int, Data))?
    nonisolated(unsafe) static var lastRequest: URLRequest?

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        Self.lastRequest = request
        let (status, data) = Self.handler?(request) ?? (500, Data())
        let response = HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: data)
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}
}

final class NetworkingTests: XCTestCase {
    private let base = URL(string: "https://api.example.com")!
    private var tokens: TokenBox!
    private var unauthorizedCount = 0
    private var client: HTTPAPIClient!

    override func setUp() {
        super.setUp()
        tokens = TokenBox()
        unauthorizedCount = 0
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        client = HTTPAPIClient(baseURL: base, session: URLSession(configuration: config), tokens: tokens,
                               onUnauthorized: { [weak self] in self?.unauthorizedCount += 1 })
    }

    func testBuildsAuthorizedJsonRequests() throws {
        tokens.value = "abc"
        struct Body: Encodable { let note: String }
        let request = try client.makeRequest(Endpoint<Expense>.post("/expenses/3/reject", json: Body(note: "No receipt")))
        XCTAssertEqual(request.url?.absoluteString, "https://api.example.com/api/expenses/3/reject")
        XCTAssertEqual(request.httpMethod, "POST")
        XCTAssertEqual(request.value(forHTTPHeaderField: "Authorization"), "Bearer abc")
        XCTAssertEqual(request.value(forHTTPHeaderField: "Content-Type"), "application/json")
        XCTAssertEqual(String(data: request.httpBody!, encoding: .utf8), #"{"note":"No receipt"}"#)
    }

    func testPublicEndpointsNeverSendTheToken() throws {
        tokens.value = "abc"
        struct Creds: Encodable { let email: String; let password: String }
        let request = try client.makeRequest(Endpoint<Session>.post("/auth/login", json: Creds(email: "a", password: "b"), requiresAuth: false))
        XCTAssertNil(request.value(forHTTPHeaderField: "Authorization"))
    }

    func testAddsQueryItems() throws {
        let request = try client.makeRequest(Endpoint<[Expense]>.get("/expenses", query: [URLQueryItem(name: "status", value: "PENDING")]))
        XCTAssertEqual(request.url?.absoluteString, "https://api.example.com/api/expenses?status=PENDING")
    }

    func testBuildsMultipartUploads() throws {
        let form = MultipartForm(fieldName: "file", fileName: "r.jpg", mimeType: "image/jpeg", data: Data([1, 2, 3]))
        let request = try client.makeRequest(Endpoint<ReceiptUpload>(method: .post, path: "/receipts", body: .multipart(form)))
        XCTAssertEqual(request.value(forHTTPHeaderField: "Content-Type"), "multipart/form-data; boundary=\(form.boundary)")
        let body = String(decoding: request.httpBody!, as: UTF8.self)
        XCTAssertTrue(body.contains(#"name="file"; filename="r.jpg""#))
        XCTAssertTrue(body.hasSuffix("--\(form.boundary)--\r\n"))
    }

    func testDecodesSuccessfulResponses() async throws {
        StubURLProtocol.handler = { _ in (200, Data(#"{"answer":"Tower runs out first."}"#.utf8)) }
        let answer: Answer = try await client.send(.get("/ai/ask"))
        XCTAssertEqual(answer.answer, "Tower runs out first.")
    }

    func testSurfacesTheServersMessageAndFieldErrors() async {
        StubURLProtocol.handler = { _ in
            (409, Data(#"{"status":409,"message":"Approving this expense would exceed the project budget by 50.00","fieldErrors":{"amount":"must be greater than 0"}}"#.utf8))
        }
        do {
            let _: Expense = try await client.send(.post("/expenses/1/approve"))
            XCTFail("Expected an error")
        } catch let error as APIError {
            XCTAssertEqual(error.errorDescription, "Approving this expense would exceed the project budget by 50.00")
            XCTAssertEqual(error.fieldErrors["amount"], "must be greater than 0")
        } catch {
            XCTFail("Unexpected \(error)")
        }
    }

    func testUnauthorizedSignsOut() async {
        StubURLProtocol.handler = { _ in (401, Data()) }
        do {
            let _: Dashboard = try await client.send(.get("/dashboard"))
            XCTFail("Expected an error")
        } catch {
            XCTAssertEqual(error as? APIError, .unauthorized)
            XCTAssertEqual(unauthorizedCount, 1)
        }
    }

    func testNoContentResponses() async throws {
        StubURLProtocol.handler = { _ in (204, Data()) }
        let _: NoContent = try await client.send(.delete("/auth/account"))
        XCTAssertEqual(StubURLProtocol.lastRequest?.httpMethod, "DELETE")
    }
}

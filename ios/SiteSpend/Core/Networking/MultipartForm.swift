import Foundation

/// A single-file multipart/form-data body, used to upload receipts.
struct MultipartForm {
    let boundary = "SiteSpend-\(UUID().uuidString)"
    let fieldName: String
    let fileName: String
    let mimeType: String
    let data: Data

    var contentType: String { "multipart/form-data; boundary=\(boundary)" }

    func encoded() -> Data {
        var body = Data()
        body.append(Data("--\(boundary)\r\n".utf8))
        body.append(Data("Content-Disposition: form-data; name=\"\(fieldName)\"; filename=\"\(fileName)\"\r\n".utf8))
        body.append(Data("Content-Type: \(mimeType)\r\n\r\n".utf8))
        body.append(data)
        body.append(Data("\r\n--\(boundary)--\r\n".utf8))
        return body
    }
}

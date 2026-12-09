import Foundation
import Security

/// Where the signed-in session is kept between launches.
protocol SessionPersistence: Sendable {
    func load() -> Data?
    func save(_ data: Data)
    func clear()
}

/// Keychain storage, readable only on this device after first unlock and never backed up to other devices.
struct KeychainSessionPersistence: SessionPersistence {
    var service = "dev.alfawakhry.sitespend"
    var account = "session"

    private var query: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: service,
         kSecAttrAccount as String: account]
    }

    func load() -> Data? {
        var q = query
        q[kSecReturnData as String] = true
        q[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: AnyObject?
        guard SecItemCopyMatching(q as CFDictionary, &result) == errSecSuccess else { return nil }
        return result as? Data
    }

    func save(_ data: Data) {
        clear()
        var q = query
        q[kSecValueData as String] = data
        q[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(q as CFDictionary, nil)
    }

    func clear() {
        SecItemDelete(query as CFDictionary)
    }
}

/// For tests and previews.
final class InMemorySessionPersistence: SessionPersistence, @unchecked Sendable {
    private let lock = NSLock()
    private var stored: Data?

    init(_ initial: Data? = nil) { stored = initial }

    func load() -> Data? { lock.withLock { stored } }
    func save(_ data: Data) { lock.withLock { stored = data } }
    func clear() { lock.withLock { stored = nil } }
}

import Foundation
import Observation

/// Logging an expense. A receipt can be attached first: the API stores it privately and AI proposes the
/// fields, which only fill in what the person hasn't typed. They always confirm before submitting.
@MainActor
@Observable
final class NewExpenseViewModel {
    enum ScanState: Equatable { case none, scanning, filled, attachedOnly(String), failed(String) }

    var projectId: Int?
    var description = ""
    var vendor = ""
    var category: ExpenseCategory = .materials
    var amount: Decimal?
    var date = Date()
    private(set) var receiptKey: String?
    private(set) var scan: ScanState = .none
    private(set) var isSaving = false
    private(set) var error: String?
    private(set) var fieldErrors: [String: String] = [:]

    let projects: [ProjectSummary]
    private let service: SpendService

    init(service: SpendService, projects: [ProjectSummary], defaultProjectId: Int? = nil) {
        self.service = service
        self.projects = projects
        self.projectId = defaultProjectId ?? (projects.count == 1 ? projects.first?.id : nil)
    }

    var canSubmit: Bool {
        projectId != nil && !description.trimmingCharacters(in: .whitespaces).isEmpty && (amount ?? 0) > 0
            && !isSaving && scan != .scanning
    }

    func attachReceipt(_ data: Data, fileName: String, mimeType: String) async {
        scan = .scanning
        error = nil
        do {
            let upload = try await service.uploadReceipt(data, fileName: fileName, mimeType: mimeType)
            receiptKey = upload.receiptKey
            if let extracted = upload.extracted {
                apply(extracted)
                scan = .filled
            } else {
                scan = .attachedOnly(upload.aiMessage ?? "Receipt attached. Fill in the details below.")
            }
        } catch {
            scan = .failed(error.localizedDescription)
        }
    }

    /// Fills only empty fields, so AI never overwrites something the person typed.
    func apply(_ r: ExtractedReceipt) {
        if vendor.isEmpty, let v = r.vendor { vendor = v }
        if description.isEmpty, let d = r.description { description = d }
        if amount == nil, let a = r.amount { amount = a }
        if let day = r.date, let parsed = Format.date(fromDay: day) { date = parsed }
        category = r.category
    }

    /// Returns true when saved.
    func submit() async -> Bool {
        guard let projectId, let amount else { return false }
        isSaving = true
        error = nil
        fieldErrors = [:]
        defer { isSaving = false }
        do {
            _ = try await service.submitExpense(projectId: projectId, NewExpense(
                description: description.trimmingCharacters(in: .whitespaces),
                vendor: vendor.trimmingCharacters(in: .whitespaces),
                category: category, amount: amount, expenseDate: Format.day(date), receiptKey: receiptKey))
            return true
        } catch let apiError as APIError {
            error = apiError.errorDescription
            fieldErrors = apiError.fieldErrors
            return false
        } catch {
            self.error = error.localizedDescription
            return false
        }
    }
}

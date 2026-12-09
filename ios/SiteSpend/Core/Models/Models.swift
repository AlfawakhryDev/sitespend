import Foundation

enum Role: String, Codable, CaseIterable, Sendable {
    case owner = "OWNER", finance = "FINANCE", siteManager = "SITE_MANAGER"

    var title: String {
        switch self {
        case .owner: "Owner"
        case .finance: "Finance"
        case .siteManager: "Site manager"
        }
    }

    var canReview: Bool { self != .siteManager }
    var canLogSpend: Bool { self != .finance }
    var canCreateProjects: Bool { self != .siteManager }
}

enum ExpenseStatus: String, Codable, CaseIterable, Sendable {
    case pending = "PENDING", approved = "APPROVED", rejected = "REJECTED"
    var title: String { rawValue.capitalized }
}

enum ExpenseCategory: String, Codable, CaseIterable, Identifiable, Sendable {
    case materials = "MATERIALS", labor = "LABOR", equipment = "EQUIPMENT", subcontractor = "SUBCONTRACTOR", other = "OTHER"
    var id: String { rawValue }
    var title: String { rawValue.capitalized }
}

enum Risk: String, Codable, Sendable {
    case ok = "OK", watch = "WATCH", high = "HIGH", over = "OVER"

    var title: String {
        switch self {
        case .ok: "On track"
        case .watch: "Watch"
        case .high: "High"
        case .over: "Over"
        }
    }

    var rank: Int {
        switch self {
        case .ok: 0
        case .watch: 1
        case .high: 2
        case .over: 3
        }
    }
}

struct User: Codable, Equatable, Sendable {
    let id: Int
    let email: String
    let fullName: String
    let role: Role
    let companyId: Int
    let companyName: String
    let demoCompany: Bool
}

struct Session: Codable, Equatable, Sendable {
    let token: String
    let user: User
}

struct Forecast: Codable, Hashable, Sendable {
    let risk: Risk
    let burnPerDay: Decimal
    let daysLeft: Int?
    let runOutDate: String?
}

struct ProjectSummary: Codable, Identifiable, Hashable, Sendable {
    let id: Int
    let name: String
    let client: String
    let location: String?
    let budget: Decimal
    let approved: Decimal
    let pending: Decimal
    let remaining: Decimal
    let forecast: Forecast
}

struct Expense: Codable, Identifiable, Hashable, Sendable {
    let id: Int
    let projectId: Int
    let projectName: String
    let description: String
    let vendor: String?
    let category: ExpenseCategory
    let amount: Decimal
    let expenseDate: String
    let status: ExpenseStatus
    let submittedById: Int
    let submittedBy: String
    let reviewedBy: String?
    let reviewNote: String?
    let hasReceipt: Bool
    let aiFlagLevel: String?
    let aiFlagReason: String?

    /// A flag worth showing to a reviewer: a duplicate match or an AI concern.
    var reviewFlag: String? {
        guard let level = aiFlagLevel, level != "none", let reason = aiFlagReason, !reason.isEmpty else { return nil }
        return reason
    }

    var isHighFlag: Bool { aiFlagLevel == "high" }
}

struct MonthTotal: Codable, Hashable, Sendable {
    let month: String
    let approved: Decimal
    let pending: Decimal
}

struct CategoryTotal: Codable, Hashable, Sendable {
    let category: ExpenseCategory
    let amount: Decimal
}

struct Dashboard: Codable, Sendable {
    let totalBudget: Decimal
    let approved: Decimal
    let pending: Decimal
    let remaining: Decimal
    let projectCount: Int
    let projectsAtRisk: Int
    let pendingCount: Int
    let flaggedCount: Int
    let monthly: [MonthTotal]
    let byCategory: [CategoryTotal]
    let projects: [ProjectSummary]
    let recent: [Expense]
}

struct ExtractedReceipt: Codable, Equatable, Sendable {
    let vendor: String?
    let amount: Decimal?
    let date: String?
    let category: ExpenseCategory
    let description: String?
}

struct ReceiptUpload: Codable, Sendable {
    let receiptKey: String
    let extracted: ExtractedReceipt?
    let aiMessage: String?
}

struct NewExpense: Encodable, Equatable, Sendable {
    let description: String
    let vendor: String
    let category: ExpenseCategory
    let amount: Decimal
    let expenseDate: String
    let receiptKey: String?
}

struct NewProject: Encodable, Sendable {
    let name: String
    let client: String
    let location: String
    let budget: Decimal
}

struct TeamMember: Codable, Identifiable, Hashable, Sendable {
    let id: Int
    let fullName: String
    let email: String
    let role: Role
}

struct PendingInvite: Codable, Identifiable, Hashable, Sendable {
    let id: Int
    let email: String
    let role: Role
    let invitedBy: String
    let expiresAt: String
}

struct Team: Codable, Sendable {
    let members: [TeamMember]
    let invites: [PendingInvite]
}

struct CreatedInvite: Codable, Sendable {
    let id: Int
    let email: String
    let role: Role
    let token: String
    let expiresAt: String
}

struct Answer: Codable, Sendable { let answer: String }
struct Insights: Codable, Sendable { let summary: String; let generatedAt: String }
struct ReceiptLink: Codable, Sendable { let url: String }

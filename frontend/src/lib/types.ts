export type Role = 'OWNER' | 'FINANCE' | 'SITE_MANAGER'
export type ExpenseStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type ExpenseCategory = 'MATERIALS' | 'LABOR' | 'EQUIPMENT' | 'SUBCONTRACTOR' | 'OTHER'
export type Risk = 'OK' | 'WATCH' | 'HIGH' | 'OVER'

export const CATEGORIES: ExpenseCategory[] = ['MATERIALS', 'LABOR', 'EQUIPMENT', 'SUBCONTRACTOR', 'OTHER']

export interface User {
  id: number
  email: string
  fullName: string
  role: Role
  companyId: number
  companyName: string
  demoCompany: boolean
}

export interface Session {
  token: string
  user: User
}

export interface Forecast {
  risk: Risk
  burnPerDay: number
  daysLeft: number | null
  runOutDate: string | null
}

export interface ProjectSummary {
  id: number
  name: string
  client: string
  location: string | null
  budget: number
  approved: number
  pending: number
  remaining: number
  forecast: Forecast
}

export interface Expense {
  id: number
  projectId: number
  projectName: string
  description: string
  vendor: string | null
  category: ExpenseCategory
  amount: number
  expenseDate: string
  status: ExpenseStatus
  submittedById: number
  submittedBy: string
  reviewedBy: string | null
  reviewNote: string | null
  hasReceipt: boolean
  aiFlagLevel: 'none' | 'low' | 'high' | null
  aiFlagReason: string | null
  createdAt: string
  reviewedAt: string | null
}

export interface Dashboard {
  totalBudget: number
  approved: number
  pending: number
  remaining: number
  projectCount: number
  projectsAtRisk: number
  pendingCount: number
  flaggedCount: number
  monthly: { month: string; approved: number; pending: number }[]
  byCategory: { category: ExpenseCategory; amount: number }[]
  projects: ProjectSummary[]
  recent: Expense[]
}

export interface ExtractedReceipt {
  vendor: string | null
  amount: number | null
  date: string | null
  category: ExpenseCategory
  description: string | null
}

export interface ReceiptUpload {
  receiptKey: string
  extracted: ExtractedReceipt | null
  aiMessage: string | null
}

export interface Team {
  members: { id: number; fullName: string; email: string; role: Role }[]
  invites: { id: number; email: string; role: Role; invitedBy: string; expiresAt: string }[]
}

export interface CreatedInvite {
  id: number
  email: string
  role: Role
  token: string
  expiresAt: string
}

export interface InvitePreview {
  companyName: string
  email: string
  role: Role
  invitedBy: string
}

export interface AiStatus {
  monthSpentUsd: number
  monthCapUsd: number
  companyCallsToday: number
  companyDailyLimit: number
}

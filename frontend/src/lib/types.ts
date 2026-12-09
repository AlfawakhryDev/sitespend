export type Role = 'SITE_MANAGER' | 'FINANCE'
export type ExpenseStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type ExpenseCategory = 'MATERIALS' | 'LABOR' | 'EQUIPMENT' | 'SUBCONTRACTOR' | 'OTHER'

export const CATEGORIES: ExpenseCategory[] = ['MATERIALS', 'LABOR', 'EQUIPMENT', 'SUBCONTRACTOR', 'OTHER']

export interface User {
  id: number
  email: string
  fullName: string
  role: Role
}

export interface Session {
  token: string
  user: User
}

export interface ProjectSummary {
  id: number
  name: string
  client: string
  budget: number
  approved: number
  pending: number
  remaining: number
}

export interface Expense {
  id: number
  projectId: number
  projectName: string
  description: string
  category: ExpenseCategory
  amount: number
  status: ExpenseStatus
  submittedBy: string
  reviewedBy: string | null
  reviewNote: string | null
  createdAt: string
  reviewedAt: string | null
}

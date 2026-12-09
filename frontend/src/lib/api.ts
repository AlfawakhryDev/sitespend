import type { Expense, ExpenseCategory, ProjectSummary, Session } from './types'

const SESSION_KEY = 'sitespend.session'

export class ApiError extends Error {
  readonly status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export function loadSession(): Session | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY)
    return raw ? (JSON.parse(raw) as Session) : null
  } catch {
    return null
  }
}

export function saveSession(session: Session | null): void {
  try {
    if (session) localStorage.setItem(SESSION_KEY, JSON.stringify(session))
    else localStorage.removeItem(SESSION_KEY)
  } catch {
    // Storage can be unavailable (private mode); the session then lasts for this tab only.
  }
}

async function request<T>(path: string, token: string | null, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const res = await fetch(`/api${path}`, { ...init, headers })
  if (!res.ok) {
    let message = res.status === 401 ? 'Your session has expired. Please sign in again.' : `Request failed (${res.status})`
    try {
      const body = await res.json()
      if (body?.message) message = body.message
    } catch {
      // Non-JSON error body: keep the default message.
    }
    throw new ApiError(res.status, message)
  }
  return (await res.json()) as T
}

export const api = {
  login: (email: string, password: string) =>
    request<Session>('/auth/login', null, { method: 'POST', body: JSON.stringify({ email, password }) }),
  projects: (token: string) => request<ProjectSummary[]>('/projects', token),
  project: (token: string, id: number) => request<ProjectSummary>(`/projects/${id}`, token),
  createProject: (token: string, name: string, client: string, budget: number) =>
    request<ProjectSummary>('/projects', token, { method: 'POST', body: JSON.stringify({ name, client, budget }) }),
  expenses: (token: string, projectId: number) => request<Expense[]>(`/projects/${projectId}/expenses`, token),
  submitExpense: (token: string, projectId: number, description: string, category: ExpenseCategory, amount: number) =>
    request<Expense>(`/projects/${projectId}/expenses`, token, {
      method: 'POST',
      body: JSON.stringify({ description, category, amount }),
    }),
  pending: (token: string) => request<Expense[]>('/expenses/pending', token),
  approve: (token: string, id: number) => request<Expense>(`/expenses/${id}/approve`, token, { method: 'POST' }),
  reject: (token: string, id: number, note: string) =>
    request<Expense>(`/expenses/${id}/reject`, token, { method: 'POST', body: JSON.stringify({ note }) }),
}

import type {
  AiStatus, CreatedInvite, Dashboard, Expense, ExpenseCategory, ExpenseStatus, InvitePreview, ProjectSummary,
  ReceiptUpload, Role, Session, Team, User,
} from './types'

const SESSION_KEY = 'sitespend.session'

export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: Record<string, string>
  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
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

let onUnauthorized: () => void = () => {}
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn
}

async function request<T>(path: string, token: string | null, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {}
  if (!(init.body instanceof FormData)) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`
  const res = await fetch(`/api${path}`, { ...init, headers })
  if (!res.ok) {
    let message = `Something went wrong (${res.status}). Try again.`
    let fieldErrors: Record<string, string> = {}
    try {
      const body = await res.json()
      if (body?.message) message = body.message
      if (body?.fieldErrors) fieldErrors = body.fieldErrors
    } catch {
      // Non-JSON error body: keep the default message.
    }
    if (res.status === 401 && token) {
      message = 'Your session ended. Sign in again.'
      onUnauthorized()
    }
    if (res.status === 403) message = "Your role can't do that."
    throw new ApiError(res.status, message, fieldErrors)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

const post = (body?: unknown): RequestInit => ({ method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) })

export const api = {
  login: (email: string, password: string) => request<Session>('/auth/login', null, post({ email, password })),
  signup: (companyName: string, fullName: string, email: string, password: string) =>
    request<Session>('/auth/signup', null, post({ companyName, fullName, email, password })),
  me: (t: string) => request<User>('/auth/me', t),

  dashboard: (t: string) => request<Dashboard>('/dashboard', t),
  projects: (t: string) => request<ProjectSummary[]>('/projects', t),
  project: (t: string, id: number) => request<ProjectSummary>(`/projects/${id}`, t),
  createProject: (t: string, body: { name: string; client: string; location: string; budget: number }) =>
    request<ProjectSummary>('/projects', t, post(body)),

  expenses: (t: string, status?: ExpenseStatus) => request<Expense[]>(`/expenses${status ? `?status=${status}` : ''}`, t),
  projectExpenses: (t: string, projectId: number) => request<Expense[]>(`/projects/${projectId}/expenses`, t),
  submitExpense: (t: string, projectId: number, body: {
    description: string; vendor: string; category: ExpenseCategory; amount: number; expenseDate: string; receiptKey: string | null
  }) => request<Expense>(`/projects/${projectId}/expenses`, t, post(body)),
  pending: (t: string) => request<Expense[]>('/expenses/pending', t),
  approve: (t: string, id: number) => request<Expense>(`/expenses/${id}/approve`, t, post()),
  reject: (t: string, id: number, note: string) => request<Expense>(`/expenses/${id}/reject`, t, post({ note })),
  receiptUrl: (t: string, id: number) => request<{ url: string }>(`/expenses/${id}/receipt`, t),
  uploadReceipt: (t: string, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request<ReceiptUpload>('/receipts', t, { method: 'POST', body: form })
  },

  ask: (t: string, question: string) => request<{ answer: string }>('/ai/ask', t, post({ question })),
  insights: (t: string, refresh = false) =>
    request<{ summary: string; generatedAt: string }>(`/ai/insights${refresh ? '?refresh=true' : ''}`, t),
  aiStatus: (t: string) => request<AiStatus>('/ai/status', t),

  team: (t: string) => request<Team>('/team', t),
  invite: (t: string, email: string, role: Role) => request<CreatedInvite>('/team/invites', t, post({ email, role })),
  revokeInvite: (t: string, id: number) => request<void>(`/team/invites/${id}`, t, { method: 'DELETE' }),
  invitePreview: (token: string) => request<InvitePreview>(`/invites/preview?token=${encodeURIComponent(token)}`, null),
  acceptInvite: (token: string, fullName: string, password: string) =>
    request<Session>('/invites/accept', null, post({ token, fullName, password })),
}

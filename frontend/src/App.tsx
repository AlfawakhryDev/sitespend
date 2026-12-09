import { useCallback, useEffect, useState } from 'react'
import { ApprovalQueue } from './components/ApprovalQueue'
import { Dashboard } from './components/Dashboard'
import { LoginForm } from './components/LoginForm'
import { ProjectView } from './components/ProjectView'
import { api, ApiError, loadSession, saveSession } from './lib/api'
import { label } from './lib/budget'
import type { Expense, ProjectSummary, Session } from './lib/types'

type View = { kind: 'projects' } | { kind: 'project'; id: number } | { kind: 'approvals' }

export default function App() {
  const [session, setSession] = useState<Session | null>(loadSession)
  const [view, setView] = useState<View>({ kind: 'projects' })
  const [projects, setProjects] = useState<ProjectSummary[]>([])
  const [project, setProject] = useState<ProjectSummary | null>(null)
  const [expenses, setExpenses] = useState<Expense[]>([])
  const [pending, setPending] = useState<Expense[]>([])
  const [error, setError] = useState<string | null>(null)

  const token = session?.token ?? null

  const logout = useCallback(() => {
    saveSession(null)
    setSession(null)
    setView({ kind: 'projects' })
  }, [])

  const refresh = useCallback(async () => {
    if (!token) return
    try {
      setError(null)
      if (view.kind === 'projects') setProjects(await api.projects(token))
      if (view.kind === 'project') {
        const [p, x] = await Promise.all([api.project(token, view.id), api.expenses(token, view.id)])
        setProject(p)
        setExpenses(x)
      }
      if (view.kind === 'approvals') setPending(await api.pending(token))
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) logout()
      else setError(err instanceof Error ? err.message : 'Something went wrong')
    }
  }, [token, view, logout])

  useEffect(() => {
    void refresh()
  }, [refresh])

  async function login(email: string, password: string) {
    const s = await api.login(email, password)
    saveSession(s)
    setSession(s)
  }

  if (!session || !token) {
    return <main className="center"><LoginForm onLogin={login} /></main>
  }

  const isFinance = session.user.role === 'FINANCE'

  return (
    <>
      <header>
        <span className="brand">SiteSpend</span>
        <nav>
          <button className={view.kind !== 'approvals' ? 'tab active' : 'tab'}
            onClick={() => setView({ kind: 'projects' })}>Projects</button>
          {isFinance && (
            <button className={view.kind === 'approvals' ? 'tab active' : 'tab'}
              onClick={() => setView({ kind: 'approvals' })}>Approvals</button>
          )}
        </nav>
        <span className="user">
          {session.user.fullName} · {label(session.user.role)}
          <button className="link" onClick={logout}>Sign out</button>
        </span>
      </header>
      <main>
        {error && <p role="alert" className="error">{error}</p>}
        {view.kind === 'projects' && (
          <Dashboard projects={projects} role={session.user.role}
            onOpen={(id) => setView({ kind: 'project', id })}
            onCreate={async (name, client, budget) => {
              await api.createProject(token, name, client, budget)
              await refresh()
            }} />
        )}
        {view.kind === 'project' && project?.id === view.id && (
          <ProjectView project={project} expenses={expenses} role={session.user.role}
            onBack={() => setView({ kind: 'projects' })}
            onSubmit={async (description, category, amount) => {
              await api.submitExpense(token, view.id, description, category, amount)
              await refresh()
            }} />
        )}
        {view.kind === 'approvals' && (
          <ApprovalQueue expenses={pending}
            onApprove={async (id) => { await api.approve(token, id); await refresh() }}
            onReject={async (id, note) => { await api.reject(token, id, note); await refresh() }} />
        )}
      </main>
    </>
  )
}

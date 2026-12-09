import { useState, type FormEvent } from 'react'
import { formatMoney } from '../lib/budget'
import type { ProjectSummary, Role } from '../lib/types'
import { BudgetBar } from './BudgetBar'

interface Props {
  projects: ProjectSummary[]
  role: Role
  onOpen: (id: number) => void
  onCreate: (name: string, client: string, budget: number) => Promise<void>
}

export function Dashboard({ projects, role, onOpen, onCreate }: Props) {
  const [name, setName] = useState('')
  const [client, setClient] = useState('')
  const [budget, setBudget] = useState('')
  const [error, setError] = useState<string | null>(null)

  async function create(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      await onCreate(name, client, Number(budget))
      setName('')
      setClient('')
      setBudget('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not create project')
    }
  }

  return (
    <section>
      <h2>Projects</h2>
      <div className="grid">
        {projects.map((p) => (
          <button key={p.id} className="card project" onClick={() => onOpen(p.id)}>
            <strong>{p.name}</strong>
            <span className="muted">{p.client}</span>
            <BudgetBar project={p} />
            <span>
              {formatMoney(p.remaining)} left of {formatMoney(p.budget)}
            </span>
          </button>
        ))}
        {projects.length === 0 && <p className="muted">No projects yet.</p>}
      </div>

      {role === 'FINANCE' && (
        <form className="card inline-form" onSubmit={create}>
          <h3>New project</h3>
          <input placeholder="Project name" value={name} onChange={(e) => setName(e.target.value)} required />
          <input placeholder="Client" value={client} onChange={(e) => setClient(e.target.value)} required />
          <input placeholder="Budget (EGP)" type="number" min="1" step="0.01" value={budget}
            onChange={(e) => setBudget(e.target.value)} required />
          <button type="submit">Create</button>
          {error && <p role="alert" className="error">{error}</p>}
        </form>
      )}
    </section>
  )
}

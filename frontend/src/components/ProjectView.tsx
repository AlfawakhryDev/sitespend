import { useState, type FormEvent } from 'react'
import { formatMoney, label } from '../lib/budget'
import { CATEGORIES, type Expense, type ExpenseCategory, type ProjectSummary, type Role } from '../lib/types'
import { BudgetBar } from './BudgetBar'

interface Props {
  project: ProjectSummary
  expenses: Expense[]
  role: Role
  onBack: () => void
  onSubmit: (description: string, category: ExpenseCategory, amount: number) => Promise<void>
}

export function ProjectView({ project, expenses, role, onBack, onSubmit }: Props) {
  const [description, setDescription] = useState('')
  const [category, setCategory] = useState<ExpenseCategory>('MATERIALS')
  const [amount, setAmount] = useState('')
  const [error, setError] = useState<string | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      await onSubmit(description, category, Number(amount))
      setDescription('')
      setAmount('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not submit expense')
    }
  }

  return (
    <section>
      <button className="link" onClick={onBack}>← All projects</button>
      <h2>{project.name}</h2>
      <p className="muted">{project.client}</p>
      <div className="stats">
        <div><small>Budget</small><strong>{formatMoney(project.budget)}</strong></div>
        <div><small>Approved</small><strong>{formatMoney(project.approved)}</strong></div>
        <div><small>Pending</small><strong>{formatMoney(project.pending)}</strong></div>
        <div><small>Remaining</small><strong>{formatMoney(project.remaining)}</strong></div>
      </div>
      <BudgetBar project={project} />

      {role === 'SITE_MANAGER' && (
        <form className="card inline-form" onSubmit={submit}>
          <h3>Log an expense</h3>
          <input placeholder="What was it for?" value={description} onChange={(e) => setDescription(e.target.value)} required />
          <select value={category} onChange={(e) => setCategory(e.target.value as ExpenseCategory)}>
            {CATEGORIES.map((c) => <option key={c} value={c}>{label(c)}</option>)}
          </select>
          <input placeholder="Amount (EGP)" type="number" min="0.01" step="0.01" value={amount}
            onChange={(e) => setAmount(e.target.value)} required />
          <button type="submit">Submit for approval</button>
          {error && <p role="alert" className="error">{error}</p>}
        </form>
      )}

      <table>
        <thead>
          <tr><th>Date</th><th>Description</th><th>Category</th><th className="num">Amount</th><th>Status</th></tr>
        </thead>
        <tbody>
          {expenses.map((x) => (
            <tr key={x.id}>
              <td>{new Date(x.createdAt).toLocaleDateString()}</td>
              <td>{x.description}{x.reviewNote && <small className="muted"> — {x.reviewNote}</small>}</td>
              <td>{label(x.category)}</td>
              <td className="num">{formatMoney(x.amount)}</td>
              <td><span className={`pill ${x.status.toLowerCase()}`}>{label(x.status)}</span></td>
            </tr>
          ))}
          {expenses.length === 0 && <tr><td colSpan={5} className="muted">No expenses logged yet.</td></tr>}
        </tbody>
      </table>
    </section>
  )
}

import { useState, type FormEvent } from 'react'
import { useParams } from 'react-router-dom'
import { ExpenseDialog } from '../components/ExpenseDialog'
import { ReviewFlag, StatusPill } from '../components/ExpenseBits'
import { ReceiptLink } from '../components/ReceiptLink'
import { Runway } from '../components/Runway'
import { api, ApiError } from '../lib/api'
import { label, money, shortDate } from '../lib/format'
import { useLoad, useSession } from '../lib/session'

export function Projects() {
  const { session, token } = useSession()
  const { data, error, reload } = useLoad(api.projects)
  const canCreate = session!.user.role !== 'SITE_MANAGER'
  const [form, setForm] = useState({ name: '', client: '', location: '', budget: '' })
  const [formError, setFormError] = useState<string | null>(null)
  const [showForm, setShowForm] = useState(false)

  async function create(e: FormEvent) {
    e.preventDefault()
    setFormError(null)
    try {
      await api.createProject(token, { ...form, budget: Number(form.budget) })
      setForm({ name: '', client: '', location: '', budget: '' })
      setShowForm(false)
      reload()
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Could not add the project')
    }
  }

  return (
    <>
      <div className="page-head">
        <div><h1>Projects</h1><p>Each bar is a project budget: solid is approved, hatched is waiting for review.</p></div>
        {canCreate && !showForm && <button className="primary" onClick={() => setShowForm(true)}>Add a project</button>}
      </div>
      {showForm && (
        <form className="panel" onSubmit={create} style={{ marginBottom: 16 }}>
          <div className="panel-head"><h2>New project</h2><button type="button" className="ghost" onClick={() => setShowForm(false)}>Cancel</button></div>
          <div className="grid-2">
            <label className="field">Project name<input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required maxLength={160} /></label>
            <label className="field">Client<input value={form.client} onChange={(e) => setForm({ ...form, client: e.target.value })} required maxLength={160} /></label>
            <label className="field">Location<input value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} maxLength={160} /></label>
            <label className="field">Budget (EGP)<input type="number" min="1" step="0.01" value={form.budget} onChange={(e) => setForm({ ...form, budget: e.target.value })} required /></label>
          </div>
          {formError && <p className="error" style={{ marginTop: 10 }}>{formError}</p>}
          <div className="row" style={{ justifyContent: 'flex-end', marginTop: 14 }}><button type="submit" className="primary">Add project</button></div>
        </form>
      )}
      {error && <p className="error">{error}</p>}
      {data && (
        <section className="panel">
          {data.length === 0 ? (
            <div className="empty"><h3>No projects yet</h3><p>{canCreate ? 'Add a project and its budget to start.' : 'Your finance lead adds projects.'}</p></div>
          ) : <div className="runways">{data.map((p) => <Runway key={p.id} project={p} />)}</div>}
        </section>
      )}
    </>
  )
}

export function ProjectDetail({ onChanged }: { onChanged: () => void }) {
  const { id } = useParams()
  const projectId = Number(id)
  const { session } = useSession()
  const project = useLoad((t) => api.project(t, projectId), [projectId])
  const expenses = useLoad((t) => api.projectExpenses(t, projectId), [projectId])
  const [logging, setLogging] = useState(false)

  if (project.error) return <p className="error">{project.error}</p>
  if (!project.data) return <p className="muted">Loading…</p>
  const p = project.data
  const f = p.forecast

  return (
    <>
      <div className="page-head">
        <div><h1>{p.name}</h1><p>{p.client}{p.location ? `, ${p.location}` : ''}</p></div>
        {session!.user.role !== 'FINANCE' && <button className="primary" onClick={() => setLogging(true)}>Log an expense</button>}
      </div>
      <div className="totals">
        <div><small>Budget</small><strong>{money(p.budget)}</strong></div>
        <div><small>Approved</small><strong>{money(p.approved)}</strong></div>
        <div><small>Awaiting review</small><strong>{money(p.pending)}</strong></div>
        <div><small>Spending pace</small><strong>{money(f.burnPerDay)}/day</strong></div>
      </div>
      <section className="panel"><Runway project={p} linked={false} /></section>
      <section className="panel">
        <div className="panel-head"><h2>Expenses</h2></div>
        {expenses.data?.length === 0 && <p className="muted">Nothing logged on this project yet.</p>}
        {expenses.data && expenses.data.length > 0 && (
          <table>
            <thead><tr><th>Date</th><th>Expense</th><th className="hide-sm">Category</th><th className="num">Amount</th><th className="num">Status</th></tr></thead>
            <tbody>
              {expenses.data.map((x) => (
                <tr key={x.id}>
                  <td className="muted">{shortDate(x.expenseDate)}</td>
                  <td><strong>{x.description}</strong>
                    <div className="small muted">{[x.vendor, x.submittedBy].filter(Boolean).join(', ')} {x.hasReceipt && <ReceiptLink id={x.id} />}</div>
                    {x.reviewNote && <div className="small">Note: {x.reviewNote}</div>}
                    <div style={{ marginTop: 6 }}><ReviewFlag expense={x} /></div></td>
                  <td className="hide-sm">{label(x.category)}</td>
                  <td className="num">{money(x.amount)}</td>
                  <td className="num"><StatusPill status={x.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
      <ExpenseDialog open={logging} projects={[p]} defaultProjectId={p.id} onClose={() => setLogging(false)}
        onSaved={() => { project.reload(); expenses.reload(); onChanged() }} />
    </>
  )
}

import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ExpenseDialog } from '../components/ExpenseDialog'
import { ReviewFlag, StatusPill } from '../components/ExpenseBits'
import { Runway } from '../components/Runway'
import { SpendChart } from '../components/SpendChart'
import { api } from '../lib/api'
import { label, money, moneyShort, shortDate } from '../lib/format'
import { useLoad, useSession } from '../lib/session'

export function Overview({ onChanged }: { onChanged: () => void }) {
  const { session, token } = useSession()
  const user = session!.user
  const { data, error, reload } = useLoad(api.dashboard)
  const [logging, setLogging] = useState(false)
  const [briefing, setBriefing] = useState<string | null>(null)
  const [briefingError, setBriefingError] = useState<string | null>(null)
  const [briefingBusy, setBriefingBusy] = useState(false)

  async function brief(refresh: boolean) {
    setBriefingBusy(true); setBriefingError(null)
    try { setBriefing((await api.insights(token, refresh)).summary) }
    catch (e) { setBriefingError(e instanceof Error ? e.message : 'Briefing unavailable') }
    finally { setBriefingBusy(false) }
  }

  if (error) return <p className="error">{error}</p>
  if (!data) return <p className="muted">Loading…</p>

  const canLog = user.role !== 'FINANCE'
  const sorted = [...data.projects].sort((a, b) => rank(b.forecast.risk) - rank(a.forecast.risk))

  return (
    <>
      <div className="page-head">
        <div>
          <h1>{user.companyName}</h1>
          <p>{data.projectsAtRisk > 0
            ? `${data.projectsAtRisk} of ${data.projectCount} projects could run out of budget within 30 days.`
            : `${data.projectCount} active projects, none at risk this month.`}</p>
        </div>
        <div className="row">
          {canLog && <button className="primary" onClick={() => setLogging(true)} disabled={data.projects.length === 0}>Log an expense</button>}
          {user.role !== 'SITE_MANAGER' && data.pendingCount > 0 && <Link className="button secondary" to="/approvals">Review {data.pendingCount} waiting</Link>}
        </div>
      </div>

      <div className="totals">
        <div><small>Total budget</small><strong>{money(data.totalBudget)}</strong></div>
        <div><small>Approved spend</small><strong>{money(data.approved)}</strong></div>
        <div><small>Awaiting review</small><strong>{money(data.pending)}</strong></div>
        <div><small>Left to spend</small><strong>{money(data.remaining)}</strong></div>
      </div>

      <section className="panel">
        <div className="panel-head">
          <h2>Budget runway</h2>
          <Link to="/projects" className="small">All projects</Link>
        </div>
        {sorted.length === 0 ? (
          <div className="empty">
            <h3>No projects yet</h3>
            <p>{user.role === 'SITE_MANAGER' ? 'Ask your finance lead to add a project.' : 'Add your first project with its budget to start tracking spend.'}</p>
            {user.role !== 'SITE_MANAGER' && <Link className="button" to="/projects">Add a project</Link>}
          </div>
        ) : <div className="runways">{sorted.map((p) => <Runway key={p.id} project={p} />)}</div>}
      </section>

      <div className="cols">
        <section className="panel">
          <div className="panel-head"><h2>Spend by month</h2></div>
          <SpendChart months={data.monthly} />
          {data.byCategory.length > 0 && (
            <p className="small muted" style={{ marginTop: 12 }}>
              Biggest categories: {data.byCategory.slice(0, 3).map((c) => `${label(c.category)} ${moneyShort(c.amount)}`).join(', ')}
            </p>
          )}
        </section>
        <section className="panel">
          <div className="panel-head">
            <h2>AI briefing</h2>
            {briefing && <button className="ghost small" onClick={() => brief(true)} disabled={briefingBusy}>Refresh</button>}
          </div>
          {briefing ? <p className="briefing">{briefing}</p> : (
            <>
              <p className="muted small" style={{ marginBottom: 12 }}>A short read of which projects need attention and why, written from your figures.</p>
              <button className="secondary" onClick={() => brief(false)} disabled={briefingBusy || data.projects.length === 0}>
                {briefingBusy ? 'Writing the briefing…' : 'Write the briefing'}
              </button>
            </>
          )}
          {briefingBusy && <div className="scanning" style={{ marginTop: 12 }} />}
          {briefingError && <p className="error small" style={{ marginTop: 10 }}>{briefingError}</p>}
        </section>
      </div>

      <section className="panel" style={{ marginTop: 16 }}>
        <div className="panel-head"><h2>Latest activity</h2><Link to="/expenses" className="small">All expenses</Link></div>
        {data.recent.length === 0 ? <p className="muted">No expenses yet.</p> : (
          <table>
            <tbody>
              {data.recent.map((x) => (
                <tr key={x.id}>
                  <td className="hide-sm muted">{shortDate(x.expenseDate)}</td>
                  <td><strong>{x.vendor ?? x.description}</strong><div className="small muted">{x.projectName}, {x.submittedBy}</div>
                    <div style={{ marginTop: 6 }}><ReviewFlag expense={x} /></div></td>
                  <td className="num">{money(x.amount)}</td>
                  <td className="num"><StatusPill status={x.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <ExpenseDialog open={logging} projects={data.projects} onClose={() => setLogging(false)} onSaved={() => { reload(); onChanged() }} />
    </>
  )
}

function rank(risk: string) {
  return { OVER: 3, HIGH: 2, WATCH: 1, OK: 0 }[risk] ?? 0
}

import { useState } from 'react'
import { ExpenseDialog } from '../components/ExpenseDialog'
import { ReviewFlag, StatusPill } from '../components/ExpenseBits'
import { ReceiptLink } from '../components/ReceiptLink'
import { api } from '../lib/api'
import { label, money, shortDate } from '../lib/format'
import { useLoad, useSession } from '../lib/session'
import type { ExpenseStatus } from '../lib/types'

export function Expenses({ onChanged }: { onChanged: () => void }) {
  const { session } = useSession()
  const [status, setStatus] = useState<ExpenseStatus | ''>('')
  const { data, error, reload } = useLoad((t) => api.expenses(t, status || undefined), [status])
  const projects = useLoad(api.projects)
  const [logging, setLogging] = useState(false)

  return (
    <>
      <div className="page-head">
        <div><h1>Expenses</h1><p>Everything logged across your projects, newest first.</p></div>
        <div className="row">
          <select value={status} onChange={(e) => setStatus(e.target.value as ExpenseStatus | '')} aria-label="Filter by status" style={{ width: 'auto' }}>
            <option value="">All statuses</option>
            <option value="PENDING">Pending</option>
            <option value="APPROVED">Approved</option>
            <option value="REJECTED">Rejected</option>
          </select>
          {session!.user.role !== 'FINANCE' && <button className="primary" onClick={() => setLogging(true)}>Log an expense</button>}
        </div>
      </div>
      {error && <p className="error">{error}</p>}
      <section className="panel">
        {data && data.length === 0 && <div className="empty"><h3>No expenses here</h3><p>Logged expenses show up here with their status.</p></div>}
        {data && data.length > 0 && (
          <table>
            <thead><tr><th>Date</th><th>Expense</th><th className="hide-sm">Project</th><th className="hide-sm">Category</th><th className="num">Amount</th><th className="num">Status</th></tr></thead>
            <tbody>
              {data.map((x) => (
                <tr key={x.id}>
                  <td className="muted">{shortDate(x.expenseDate)}</td>
                  <td><strong>{x.description}</strong>
                    <div className="small muted">{[x.vendor, x.submittedBy].filter(Boolean).join(', ')} {x.hasReceipt && <ReceiptLink id={x.id} />}</div>
                    <div style={{ marginTop: 6 }}><ReviewFlag expense={x} /></div></td>
                  <td className="hide-sm">{x.projectName}</td>
                  <td className="hide-sm">{label(x.category)}</td>
                  <td className="num">{money(x.amount)}</td>
                  <td className="num"><StatusPill status={x.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
      <ExpenseDialog open={logging} projects={projects.data ?? []} onClose={() => setLogging(false)} onSaved={() => { reload(); onChanged() }} />
    </>
  )
}

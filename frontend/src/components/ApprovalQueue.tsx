import { useState } from 'react'
import { formatMoney, label } from '../lib/budget'
import type { Expense } from '../lib/types'

interface Props {
  expenses: Expense[]
  onApprove: (id: number) => Promise<void>
  onReject: (id: number, note: string) => Promise<void>
}

export function ApprovalQueue({ expenses, onApprove, onReject }: Props) {
  const [notes, setNotes] = useState<Record<number, string>>({})
  const [errors, setErrors] = useState<Record<number, string>>({})

  async function act(id: number, action: () => Promise<void>) {
    setErrors((e) => ({ ...e, [id]: '' }))
    try {
      await action()
    } catch (err) {
      setErrors((e) => ({ ...e, [id]: err instanceof Error ? err.message : 'Action failed' }))
    }
  }

  return (
    <section>
      <h2>Approval queue</h2>
      {expenses.length === 0 && <p className="muted">Nothing waiting for approval.</p>}
      {expenses.map((x) => (
        <div key={x.id} className="card approval">
          <div>
            <strong>{formatMoney(x.amount)}</strong> · {x.description}
            <div className="muted">{x.projectName} · {label(x.category)} · by {x.submittedBy}</div>
          </div>
          <div className="actions">
            <input placeholder="Reason (for rejection)" value={notes[x.id] ?? ''}
              onChange={(e) => setNotes((n) => ({ ...n, [x.id]: e.target.value }))} />
            <button onClick={() => act(x.id, () => onApprove(x.id))}>Approve</button>
            <button className="secondary" disabled={!notes[x.id]?.trim()}
              onClick={() => act(x.id, () => onReject(x.id, notes[x.id]))}>Reject</button>
          </div>
          {errors[x.id] && <p role="alert" className="error">{errors[x.id]}</p>}
        </div>
      ))}
    </section>
  )
}

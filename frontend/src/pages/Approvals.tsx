import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ReviewFlag } from '../components/ExpenseBits'
import { ReceiptLink } from '../components/ReceiptLink'
import { api } from '../lib/api'
import { label, money, shortDate } from '../lib/format'
import { useLoad, useSession } from '../lib/session'

export function Approvals({ onChanged }: { onChanged: () => void }) {
  const { session, token } = useSession()
  const { data, error, reload } = useLoad(api.pending)
  const [notes, setNotes] = useState<Record<number, string>>({})
  const [errors, setErrors] = useState<Record<number, string>>({})
  const [busy, setBusy] = useState<number | null>(null)

  async function act(id: number, action: () => Promise<unknown>) {
    setBusy(id); setErrors((e) => ({ ...e, [id]: '' }))
    try { await action(); reload(); onChanged() }
    catch (err) { setErrors((e) => ({ ...e, [id]: err instanceof Error ? err.message : 'That did not work' })) }
    finally { setBusy(null) }
  }

  const flagged = data?.filter((x) => x.aiFlagLevel === 'high' || x.aiFlagLevel === 'low').length ?? 0

  return (
    <>
      <div className="page-head">
        <div><h1>Approvals</h1>
          <p>{data ? `${data.length} waiting${flagged ? `, ${flagged} flagged for a closer look` : ''}. Oldest first.` : ' '}</p></div>
      </div>
      {error && <p className="error">{error}</p>}
      {data && data.length === 0 && <section className="panel empty"><h3>All caught up</h3><p>New expenses from site teams appear here for review.</p></section>}
      {data?.map((x) => {
        const own = x.submittedById === session!.user.id
        return (
          <section className="panel" key={x.id}>
            <div className="panel-head" style={{ alignItems: 'flex-start' }}>
              <div>
                <h2>{money(x.amount)} <span className="muted" style={{ fontWeight: 500 }}>to {x.vendor ?? 'unknown vendor'}</span></h2>
                <p style={{ marginTop: 4 }}>{x.description}</p>
                <p className="small muted" style={{ marginTop: 4 }}>
                  <Link to={`/projects/${x.projectId}`}>{x.projectName}</Link>, {label(x.category)}, {shortDate(x.expenseDate)}, by {x.submittedBy}
                  {x.hasReceipt ? <> <ReceiptLink id={x.id} /></> : ', no receipt'}
                </p>
              </div>
            </div>
            <ReviewFlag expense={x} />
            {own ? <p className="small muted" style={{ marginTop: 10 }}>You logged this one, so someone else on your team reviews it.</p> : (
              <div className="row" style={{ marginTop: 12 }}>
                <input style={{ flex: 1, minWidth: 200 }} placeholder="Reason, if you reject it" value={notes[x.id] ?? ''}
                  onChange={(e) => setNotes((n) => ({ ...n, [x.id]: e.target.value }))} aria-label="Rejection reason" />
                <button className="danger" disabled={busy === x.id || !notes[x.id]?.trim()}
                  onClick={() => act(x.id, () => api.reject(token, x.id, notes[x.id]))}>Reject</button>
                <button className="primary" disabled={busy === x.id} onClick={() => act(x.id, () => api.approve(token, x.id))}>Approve</button>
              </div>
            )}
            {errors[x.id] && <p role="alert" className="error small" style={{ marginTop: 8 }}>{errors[x.id]}</p>}
          </section>
        )
      })}
    </>
  )
}

import { label } from '../lib/format'
import type { Expense } from '../lib/types'

export function StatusPill({ status }: { status: Expense['status'] }) {
  return <span className={`pill ${status.toLowerCase()}`}>{label(status)}</span>
}

export function ReviewFlag({ expense }: { expense: Expense }) {
  if (!expense.aiFlagLevel || expense.aiFlagLevel === 'none' || !expense.aiFlagReason) return null
  return (
    <div className={`flag ${expense.aiFlagLevel}`}>
      <span className="ai-tag">{expense.aiFlagReason.startsWith('Possible duplicate') ? 'Check' : 'AI'}</span>
      <span>{expense.aiFlagReason}</span>
    </div>
  )
}

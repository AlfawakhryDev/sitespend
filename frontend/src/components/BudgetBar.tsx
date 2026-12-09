import { budgetHealth } from '../lib/budget'
import type { ProjectSummary } from '../lib/types'

export function BudgetBar({ project }: { project: ProjectSummary }) {
  const { usedPct, committedPct, health } = budgetHealth(project)
  return (
    <div className="budget">
      <div className={`bar ${health}`} aria-label={`${usedPct}% of budget approved`}>
        <span className="approved" style={{ width: `${Math.min(usedPct, 100)}%` }} />
        <span className="pending" style={{ width: `${Math.max(0, Math.min(committedPct, 100) - Math.min(usedPct, 100))}%` }} />
      </div>
      <small className="muted">
        {usedPct}% approved · {committedPct}% including pending
      </small>
    </div>
  )
}

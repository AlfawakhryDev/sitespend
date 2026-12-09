import { Link } from 'react-router-dom'
import { label, money, runway } from '../lib/format'
import type { ProjectSummary } from '../lib/types'

/** One project's budget as a runway: solid = approved, hatched = awaiting review, ticks every 10%. */
export function Runway({ project, linked = true }: { project: ProjectSummary; linked?: boolean }) {
  const r = runway(project)
  const risk = project.forecast.risk
  const body = (
    <>
      <div className="runway-name">
        <strong>{project.name}</strong>
        <span>{project.client}{project.location ? `, ${project.location}` : ''}</span>
      </div>
      <div>
        <div className="track" role="img"
          aria-label={`${Math.round(r.approvedPct)}% of ${money(project.budget)} approved, ${Math.round(r.pendingPct)}% awaiting review`}>
          <span className="approved" style={{ width: `${r.approvedPct}%` }} />
          <span className="pending" style={{ left: `${r.approvedPct}%`, width: `${r.pendingPct}%` }} />
          {r.overflow && <span className="overflow" />}
        </div>
        <div className="runway-meta">
          <span><span className={`risk-dot ${risk}`} /><span className={`risk ${risk}`}>{risk === 'OK' ? 'On track' : label(risk)}</span>, {r.note}</span>
          <span>{money(project.remaining)} left of {money(project.budget)}</span>
        </div>
      </div>
    </>
  )
  return linked
    ? <Link to={`/projects/${project.id}`} className={`runway risk-${risk}`}>{body}</Link>
    : <div className={`runway risk-${risk}`}>{body}</div>
}

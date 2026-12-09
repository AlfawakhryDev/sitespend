import { monthName, moneyShort } from '../lib/format'

export function SpendChart({ months }: { months: { month: string; approved: number; pending: number }[] }) {
  const max = Math.max(1, ...months.map((m) => m.approved + m.pending))
  return (
    <>
      <div className="chart" role="img" aria-label="Spend per month for the last six months">
        {months.map((m) => (
          <div className="col" key={m.month} title={`${monthName(m.month)}: ${moneyShort(m.approved)} approved, ${moneyShort(m.pending)} pending`}>
            <small>{m.approved + m.pending > 0 ? moneyShort(m.approved + m.pending) : ''}</small>
            <div className="stack" style={{ height: `${((m.approved + m.pending) / max) * 78}%` }}>
              <div className="a" style={{ flex: m.approved }} />
              <div className="p" style={{ flex: m.pending }} />
            </div>
            <small>{monthName(m.month)}</small>
          </div>
        ))}
      </div>
      <div className="legend">
        <span><i style={{ background: 'var(--steel)' }} />Approved</span>
        <span><i style={{ background: 'var(--steel-soft)' }} />Awaiting review</span>
      </div>
    </>
  )
}

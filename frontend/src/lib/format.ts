import type { ProjectSummary, Role } from './types'

const egp = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'EGP', maximumFractionDigits: 0 })
const compact = new Intl.NumberFormat('en-US', { notation: 'compact', maximumFractionDigits: 1 })

export const money = (value: number) => egp.format(value)
export const moneyShort = (value: number) => `EGP ${compact.format(value)}`

export function label(value: string): string {
  const s = value.replace(/_/g, ' ').toLowerCase()
  return s.charAt(0).toUpperCase() + s.slice(1)
}

export const roleName: Record<Role, string> = { OWNER: 'Owner', FINANCE: 'Finance', SITE_MANAGER: 'Site manager' }

export function shortDate(iso: string): string {
  return new Date(iso + (iso.length === 10 ? 'T00:00:00' : '')).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })
}

export function monthName(yyyyMm: string): string {
  const [y, m] = yyyyMm.split('-').map(Number)
  return new Date(y, m - 1, 1).toLocaleDateString('en-GB', { month: 'short' })
}

export function today(): string {
  return new Date().toISOString().slice(0, 10)
}

/**
 * Where a project sits on its budget runway: shares of the budget already approved and awaiting review,
 * and a plain-language line about when money runs out.
 */
export function runway(p: Pick<ProjectSummary, 'budget' | 'approved' | 'pending' | 'forecast'>) {
  const pct = (v: number) => (p.budget > 0 ? Math.max(0, (v / p.budget) * 100) : 0)
  const approvedPct = Math.min(pct(p.approved), 100)
  const pendingPct = Math.min(pct(p.pending), 100 - approvedPct)
  const f = p.forecast
  let note: string
  if (f.risk === 'OVER') note = p.approved >= p.budget ? 'Budget used up' : 'Pending spend would break the budget'
  else if (f.daysLeft === null) note = 'No approved spend in the last 30 days'
  else note = `Runs out ${shortDate(f.runOutDate!)} at current pace (${f.daysLeft} days)`
  return { approvedPct, pendingPct, note, overflow: pct(p.approved + p.pending) > 100 }
}

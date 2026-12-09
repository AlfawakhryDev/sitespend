import type { ProjectSummary } from './types'

const egp = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'EGP', maximumFractionDigits: 0 })

export function formatMoney(value: number): string {
  return egp.format(value)
}

export type BudgetHealth = 'healthy' | 'watch' | 'over'

/** Share of the budget used once pending expenses are counted, and a traffic-light status for it. */
export function budgetHealth(project: Pick<ProjectSummary, 'budget' | 'approved' | 'pending'>): {
  usedPct: number
  committedPct: number
  health: BudgetHealth
} {
  const usedPct = project.budget > 0 ? (project.approved / project.budget) * 100 : 0
  const committedPct = project.budget > 0 ? ((project.approved + project.pending) / project.budget) * 100 : 0
  const health: BudgetHealth = committedPct > 100 ? 'over' : committedPct >= 80 ? 'watch' : 'healthy'
  return { usedPct: Math.round(usedPct), committedPct: Math.round(committedPct), health }
}

export function label(value: string): string {
  return value.charAt(0) + value.slice(1).toLowerCase().replace('_', ' ')
}

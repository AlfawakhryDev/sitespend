import { describe, expect, it } from 'vitest'
import { budgetHealth, label } from './budget'

describe('budgetHealth', () => {
  it('is healthy below 80% committed', () => {
    expect(budgetHealth({ budget: 1000, approved: 500, pending: 200 })).toEqual({
      usedPct: 50, committedPct: 70, health: 'healthy',
    })
  })

  it('flags projects at 80% or more for watching', () => {
    expect(budgetHealth({ budget: 1000, approved: 600, pending: 200 }).health).toBe('watch')
  })

  it('flags projects whose pending spend would break the budget', () => {
    expect(budgetHealth({ budget: 1000, approved: 900, pending: 200 }).health).toBe('over')
  })

  it('handles a zero budget without dividing by zero', () => {
    expect(budgetHealth({ budget: 0, approved: 0, pending: 0 }).usedPct).toBe(0)
  })
})

describe('label', () => {
  it('turns enum names into readable labels', () => {
    expect(label('SITE_MANAGER')).toBe('Site manager')
    expect(label('PENDING')).toBe('Pending')
  })
})

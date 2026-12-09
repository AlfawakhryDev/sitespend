import { describe, expect, it } from 'vitest'
import { label, runway } from './format'

const base = { budget: 1000, approved: 0, pending: 0, forecast: { risk: 'OK' as const, burnPerDay: 0, daysLeft: null, runOutDate: null } }

describe('runway', () => {
  it('splits the bar into approved and pending shares', () => {
    const r = runway({ ...base, approved: 500, pending: 200 })
    expect(r.approvedPct).toBe(50)
    expect(r.pendingPct).toBe(20)
    expect(r.overflow).toBe(false)
  })

  it('never draws past the end and marks overflow', () => {
    const r = runway({ ...base, approved: 900, pending: 300, forecast: { ...base.forecast, risk: 'OVER' } })
    expect(r.approvedPct + r.pendingPct).toBe(100)
    expect(r.overflow).toBe(true)
    expect(r.note).toBe('Pending spend would break the budget')
  })

  it('explains when there is no recent spend', () => {
    expect(runway(base).note).toBe('No approved spend in the last 30 days')
  })

  it('states the run-out date and days left', () => {
    const r = runway({ ...base, approved: 100, forecast: { risk: 'HIGH', burnPerDay: 50, daysLeft: 18, runOutDate: '2026-12-28' } })
    expect(r.note).toContain('18 days')
  })
})

describe('label', () => {
  it('turns enum names into readable labels', () => {
    expect(label('SITE_MANAGER')).toBe('Site manager')
    expect(label('PENDING')).toBe('Pending')
  })
})

import { describe, expect, it } from 'vitest'
import { countdown, defaultWindow, describeDuration, fromLocalInput, toLocalInput } from './dates'

describe('date helpers', () => {
  it('round-trips an instant through the datetime-local format (minute precision, local time)', () => {
    const iso = new Date(2030, 0, 10, 14, 30).toISOString()
    expect(toLocalInput(iso)).toBe('2030-01-10T14:30')
    expect(fromLocalInput('2030-01-10T14:30')).toBe(iso)
  })
  it('handles empty and invalid input', () => {
    expect(toLocalInput(undefined)).toBe('')
    expect(toLocalInput('not a date')).toBe('')
    expect(fromLocalInput('')).toBeUndefined()
    expect(fromLocalInput('garbage')).toBeUndefined()
  })
  it('suggests a future 24 hour window', () => {
    const w = defaultWindow()
    expect(new Date(w.from).getTime()).toBeGreaterThan(Date.now())
    expect(new Date(w.to).getTime() - new Date(w.from).getTime()).toBe(24 * 3600_000)
  })
  it('describes durations and formats the hold countdown', () => {
    expect(describeDuration(1, 1)).toBe('1 hour')
    expect(describeDuration(5, 1)).toBe('5 hours')
    expect(describeDuration(24, 1)).toBe('1 day')
    expect(describeDuration(50, 3)).toBe('3 days')
    expect(countdown(125_000)).toBe('02:05')
    expect(countdown(-5)).toBe('00:00')
  })
})

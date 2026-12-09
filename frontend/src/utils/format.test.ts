import { describe, expect, it } from 'vitest'
import { formatKm, formatPrice, formatRupees, ownersLabel } from './format'

describe('formatPrice (Indian lakh/crore)', () => {
  it.each([
    [85000, '₹85,000'],
    [535000, '₹5.35 lakh'],
    [1290000, '₹12.9 lakh'],
    [1000000, '₹10 lakh'],
    [33500000, '₹3.35 crore'],
    [25000000, '₹2.5 crore'],
  ])('%i -> %s', (v, out) => expect(formatPrice(v)).toBe(out))
})

describe('other formatters', () => {
  it('groups rupees the Indian way', () => expect(formatRupees(1290000)).toBe('₹12,90,000'))
  it('formats kilometres', () => expect(formatKm(98000)).toBe('98,000 km'))
  it('labels owners', () => {
    expect(ownersLabel(1)).toBe('1st owner')
    expect(ownersLabel(2)).toBe('2nd owner')
    expect(ownersLabel(4)).toBe('4th owner')
  })
})

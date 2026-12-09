import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { TrustChip } from './TrustChip'

describe('TrustChip', () => {
  it.each([
    ['VERIFIED', 'Verified'],
    ['SELLER_PROVIDED', 'Seller-provided'],
    ['UNAVAILABLE', 'Not available'],
  ] as const)('labels %s with text, not colour alone', (p, text) => {
    render(<TrustChip provenance={p} />)
    expect(screen.getByText(text)).toBeInTheDocument()
  })
})

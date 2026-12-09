import { render, screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { quote } from '@/test/rentals'
import { PriceBreakdown } from './PriceBreakdown'

describe('PriceBreakdown', () => {
  it('lists every component of the price, with the deposit as its own refundable line', () => {
    render(<PriceBreakdown quote={quote()} />)
    const list = screen.getByLabelText('Price breakdown')
    expect(within(list).getByText(/Daily rate · 1 day/)).toBeInTheDocument()
    expect(within(list).getByText('Platform fee (10%)')).toBeInTheDocument()
    expect(within(list).getByText('GST (18%)')).toBeInTheDocument()
    expect(within(list).getByText('Refundable security deposit').nextSibling).toHaveTextContent('₹5,000')
    expect(within(list).getByText('Total to pay now').nextSibling).toHaveTextContent('₹7,596')
    expect(screen.getByText(/development assumptions/)).toBeInTheDocument()
  })
  it('shows hourly pricing and any weekly discount', () => {
    render(<PriceBreakdown quote={quote({ pricingBasis: 'HOURLY', hours: 3, days: 1, baseAmount: 450 })} />)
    expect(screen.getByText(/Hourly rate · 3 hours/)).toBeInTheDocument()
    render(<PriceBreakdown quote={quote({ days: 7, hours: 168, discountAmount: 1400 })} />)
    expect(screen.getByText('Weekly discount').nextSibling).toHaveTextContent('−₹1,400')
  })
})

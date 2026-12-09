import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { Pagination, windowed } from './Pagination'

describe('windowed', () => {
  it('shows everything for short lists', () => expect(windowed(0, 5)).toEqual([0, 1, 2, 3, 4]))
  it('collapses long lists with gaps', () => {
    expect(windowed(0, 20)).toEqual([0, 1, null, 19])
    expect(windowed(10, 20)).toEqual([0, null, 9, 10, 11, null, 19])
    expect(windowed(19, 20)).toEqual([0, null, 18, 19])
  })
})

describe('Pagination', () => {
  it('renders nothing for a single page', () => {
    const { container } = render(<Pagination page={0} totalPages={1} onChange={() => {}} />)
    expect(container).toBeEmptyDOMElement()
  })
  it('navigates and disables edges', async () => {
    const onChange = vi.fn()
    render(<Pagination page={0} totalPages={3} onChange={onChange} />)
    expect(screen.getByRole('button', { name: 'Previous page' })).toBeDisabled()
    expect(screen.getByRole('button', { name: '1' })).toHaveAttribute('aria-current', 'page')
    await userEvent.click(screen.getByRole('button', { name: 'Next page' }))
    expect(onChange).toHaveBeenCalledWith(1)
  })
})

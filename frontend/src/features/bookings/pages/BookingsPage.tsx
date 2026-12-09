import { useQuery } from '@tanstack/react-query'
import { CalendarCheck, ChevronRight, MapPin } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { PageSpinner } from '@/components/ui/Spinner'
import { errorMessage } from '@/services/errors'
import type { Booking, BookingStatus } from '@/types/rental'
import { formatRange } from '@/utils/dates'
import { formatRupees } from '@/utils/format'
import { bookingsApi } from '@/features/rentals/api'

export const BOOKING_STYLE: Record<BookingStatus, { label: string; cls: string }> = {
  PENDING: { label: 'Awaiting host', cls: 'bg-amber-50 text-amber-800' },
  PAYMENT_PENDING: { label: 'Payment pending', cls: 'bg-amber-50 text-amber-800' },
  CONFIRMED: { label: 'Confirmed', cls: 'bg-emerald-50 text-emerald-700' },
  ACTIVE: { label: 'In progress', cls: 'bg-blue-50 text-blue-700' },
  COMPLETED: { label: 'Completed', cls: 'bg-slate-100 text-slate-700' },
  CANCELLED: { label: 'Cancelled', cls: 'bg-red-50 text-red-700' },
  EXPIRED: { label: 'Expired', cls: 'bg-slate-100 text-slate-500' },
}

export function BookingStatusPill({ status }: { status: BookingStatus }) {
  const s = BOOKING_STYLE[status]
  return <span className={`rounded-full px-2.5 py-1 text-xs font-bold ${s.cls}`}>{s.label}</span>
}

function Row({ b }: { b: Booking }) {
  const unfinished = b.status === 'PAYMENT_PENDING' || b.status === 'PENDING'
  return (
    <li>
      <Link to={unfinished ? `/checkout/${b.id}` : `/account/bookings/${b.id}`} className="flex gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-card transition hover:border-accent">
        <div className="h-24 w-32 shrink-0 overflow-hidden rounded-xl bg-slate-200">{b.rental.cover && <img src={b.rental.cover.thumbUrl} alt="" className="h-full w-full object-cover" />}</div>
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2"><BookingStatusPill status={b.status} /><span className="text-xs text-slate-500">{b.ref}</span></div>
          <h3 className="mt-1 truncate text-lg font-bold">{b.rental.title}</h3>
          <p className="text-sm text-slate-600">{formatRange(b.startAt, b.endAt)}</p>
          <p className="mt-1 flex items-center gap-1 text-sm text-slate-500"><MapPin className="h-3.5 w-3.5" aria-hidden />{b.pickup.name}, {b.rental.city}</p>
        </div>
        <div className="hidden text-right sm:block"><p className="text-lg font-extrabold">{formatRupees(b.quote.totalAmount)}</p><p className="mt-1 inline-flex items-center gap-1 text-sm font-semibold text-accent">{unfinished ? 'Continue' : 'Details'}<ChevronRight className="h-4 w-4" aria-hidden /></p></div>
      </Link>
    </li>
  )
}

export default function BookingsPage() {
  const [tab, setTab] = useState<'upcoming' | 'past'>('upcoming')
  const q = useQuery({ queryKey: ['bookings'], queryFn: bookingsApi.list })
  const upcoming = (q.data ?? []).filter((b) => ['PENDING', 'PAYMENT_PENDING', 'CONFIRMED', 'ACTIVE'].includes(b.status))
  const past = (q.data ?? []).filter((b) => !['PENDING', 'PAYMENT_PENDING', 'CONFIRMED', 'ACTIVE'].includes(b.status))
  const shown = tab === 'upcoming' ? upcoming : past

  return (
    <div>
      <h1 className="text-3xl font-extrabold tracking-tight">My bookings</h1>
      <p className="mt-1 text-slate-600">Rentals you have reserved, paid for or completed.</p>
      <div role="tablist" className="mt-6 inline-flex rounded-xl bg-slate-100 p-1 text-sm font-semibold">
        {([['upcoming', `Upcoming (${upcoming.length})`], ['past', `Past (${past.length})`]] as const).map(([k, label]) => (
          <button key={k} role="tab" aria-selected={tab === k} onClick={() => setTab(k)} className={`rounded-lg px-4 py-2 ${tab === k ? 'bg-white shadow-sm' : 'text-slate-600'}`}>{label}</button>
        ))}
      </div>
      <div className="mt-6">
        {q.isPending && <PageSpinner />}
        {q.isError && <Alert kind="error">{errorMessage(q.error)}</Alert>}
        {q.data && shown.length === 0 && (
          <EmptyState icon={CalendarCheck} title={tab === 'upcoming' ? 'No upcoming rentals' : 'No past rentals yet'} action={<Link to="/rent"><Button>Find a car to rent</Button></Link>}>
            Your rentals appear here once you reserve a car.
          </EmptyState>
        )}
        <ul className="space-y-4">{shown.map((b) => <Row key={b.id} b={b} />)}</ul>
      </div>
    </div>
  )
}

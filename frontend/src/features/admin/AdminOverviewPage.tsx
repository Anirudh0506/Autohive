import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { PageSpinner } from '@/components/ui/Spinner'
import { get } from '@/services/apiClient'
import { errorMessage } from '@/services/errors'
import { formatRupees } from '@/utils/format'
interface Overview {
  users: Record<string, number>
  saleListings: Record<string, number>
  rentalListings: Record<string, number>
  bookings: Record<string, number>
  money: { collected: number; refunded: number; netHeld: number; platformFees: number; paidBookings: number; simulated: boolean }
  needsAttention: Record<string, number>
  bookingsPerDay: { date: string; count: number }[]
}
const LABEL: Record<string, string> = {
  saleListingsToReview: 'Car listings to review', rentalsToVerify: 'Rental cars to verify', partnerApplications: 'Partner applications', hostRequestsWaiting: 'Host requests waiting',
}
const KEY: Record<string, string> = { total: 'Total', last7Days: 'Joined in last 7 days', sellers: 'Sellers', rentalPartners: 'Rental partners' }
const LINK: Record<string, string> = { saleListingsToReview: '/admin/listings', rentalsToVerify: '/admin/rentals' }
function Stat({ label, value }: { label: string; value: string | number }) {
  return <div className="rounded-xl bg-white p-4 shadow-card ring-1 ring-slate-200"><p className="text-2xl font-extrabold tracking-tight">{value}</p><p className="text-sm text-slate-600">{label}</p></div>
}
function Breakdown({ title, data }: { title: string; data: Record<string, number> }) {
  const rows = Object.entries(data)
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card" aria-label={title}>
      <h2 className="font-bold">{title}</h2>
      {rows.length === 0 ? <p className="mt-2 text-sm text-slate-500">None yet</p> : (
        <dl className="mt-3 space-y-1.5 text-sm">{rows.map(([k, v]) => <div key={k} className="flex justify-between"><dt className="text-slate-600">{KEY[k] ?? k.replaceAll('_', ' ').toLowerCase()}</dt><dd className="font-semibold">{v}</dd></div>)}</dl>
      )}
    </section>
  )
}
export default function AdminOverviewPage() {
  const q = useQuery({ queryKey: ['admin-overview'], queryFn: () => get<Overview>('/admin/overview'), refetchInterval: 60_000 })
  if (q.isPending) return <PageSpinner label="Loading overview" />
  if (q.isError) return <Alert kind="error">{errorMessage(q.error)}</Alert>
  const d = q.data
  const max = Math.max(1, ...d.bookingsPerDay.map((x) => x.count))
  return (
    <div className="mx-auto max-w-6xl px-4 py-8">
      <h1 className="text-2xl font-extrabold tracking-tight">Platform overview</h1>
      <p className="mt-1 text-slate-600">Real accounts and listings only. Demo data is excluded.</p>
      <section className="mt-6" aria-label="Needs attention">
        <h2 className="font-bold">Needs attention</h2>
        <ul className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {Object.entries(d.needsAttention).map(([k, v]) => {
            const body = <><p className="text-3xl font-extrabold">{v}</p><p className="text-sm text-slate-600">{LABEL[k] ?? k}</p></>
            const cls = `block rounded-xl p-4 ring-1 ${v > 0 ? 'bg-amber-50 ring-amber-300' : 'bg-white ring-slate-200'}`
            return <li key={k}>{LINK[k] && v > 0 ? <Link to={LINK[k]} className={cls}>{body}</Link> : <div className={cls}>{body}</div>}</li>
          })}
        </ul>
      </section>
      <section className="mt-8" aria-label="Money">
        <h2 className="font-bold">Rental money</h2>
        {d.money.simulated && <div className="mt-2"><Alert kind="info">Some payments came from the simulated development gateway, so these figures are test data and no real money moved.</Alert></div>}
        <div className="mt-3 grid grid-cols-2 gap-3 lg:grid-cols-4">
          <Stat label="Collected (incl. deposits and GST)" value={formatRupees(d.money.collected)} />
          <Stat label="Refunded" value={formatRupees(d.money.refunded)} />
          <Stat label="Net held" value={formatRupees(d.money.netHeld)} />
          <Stat label={`Platform fees on ${d.money.paidBookings} kept ${d.money.paidBookings === 1 ? 'booking' : 'bookings'}`} value={formatRupees(d.money.platformFees)} />
        </div>
      </section>
      <section className="mt-8" aria-label="Bookings per day">
        <h2 className="font-bold">Booking requests, last 14 days</h2>
        <div className="mt-3 flex h-32 items-end gap-1.5 rounded-2xl border border-slate-200 bg-white p-4">
          {d.bookingsPerDay.map((x) => (
            <div key={x.date} className="flex flex-1 flex-col items-center justify-end gap-1" title={`${x.date}: ${x.count}`}>
              <span className="text-[10px] text-slate-500">{x.count || ''}</span>
              <div className="w-full rounded-t bg-accent" style={{ height: `${(x.count / max) * 100}%`, minHeight: x.count ? 4 : 1, opacity: x.count ? 1 : 0.2 }} />
            </div>
          ))}
        </div>
      </section>
      <div className="mt-8 grid gap-4 md:grid-cols-2 lg:grid-cols-4">
        <Breakdown title="Users" data={d.users} />
        <Breakdown title="Car listings" data={d.saleListings} />
        <Breakdown title="Rental cars" data={d.rentalListings} />
        <Breakdown title="Bookings" data={d.bookings} />
      </div>
    </div>
  )
}

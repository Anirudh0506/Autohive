import { useMutation, useQuery } from '@tanstack/react-query'
import { CalendarX, ChevronRight, Droplets, Fuel, Gauge, Info, MapPin, Settings2, ShieldCheck, Store, User, Users, Zap } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { DateTimeField } from '@/components/ui/DateTimeField'
import { Select } from '@/components/ui/Select'
import { Skeleton } from '@/components/ui/Skeleton'
import { ImageGallery } from '@/components/domain/ImageGallery'
import NotFoundPage from '@/features/home/NotFoundPage'
import { ApiRequestError, errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { defaultWindow, formatRange } from '@/utils/dates'
import { FUEL_LABEL, formatRupees, TRANSMISSION_LABEL } from '@/utils/format'
import { bookingsApi, rentalsApi } from '../api'
import { ReviewsSection } from '@/features/reviews/ReviewsSection'
import { PriceBreakdown } from '../components/PriceBreakdown'

export default function RentDetailPage() {
  const { id = '' } = useParams()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  const authed = useAuthStore((s) => s.status === 'authenticated')

  const fallback = defaultWindow()
  const from = params.get('from') ?? fallback.from
  const to = params.get('to') ?? fallback.to
  const setWindow = (patch: { from?: string; to?: string }) => {
    const next = new URLSearchParams(params)
    for (const [k, v] of Object.entries({ from, to, ...patch })) if (v) next.set(k, v)
    setParams(next, { replace: true })
  }

  const q = useQuery({ queryKey: ['rental', id], queryFn: () => rentalsApi.detail(id), retry: false })
  const calendar = useQuery({ queryKey: ['rental-calendar', id], queryFn: () => rentalsApi.calendar(id), enabled: q.isSuccess })
  const validWindow = new Date(to) > new Date(from)
  const quote = useQuery({ queryKey: ['quote', id, from, to], queryFn: () => rentalsApi.quote(id, from, to), enabled: q.isSuccess && validWindow, retry: false })

  const [pickup, setPickup] = useState('')
  const [drop, setDrop] = useState('')
  useEffect(() => {
    if (q.data) {
      const p = q.data.locations.find((l) => l.pickup)
      const d = q.data.locations.find((l) => l.dropoff)
      setPickup((v) => v || p?.id || '')
      setDrop((v) => v || d?.id || '')
    }
  }, [q.data])

  const reserve = useMutation({
    mutationFn: () => bookingsApi.create({ rentalId: id, startAt: from, endAt: to, pickupLocationId: pickup, dropLocationId: drop }),
    onSuccess: (b) => navigate(`/checkout/${b.id}`),
  })

  if (q.isPending) return <div className="mx-auto max-w-7xl px-4 py-8"><Skeleton className="h-8 w-1/2" /><div className="mt-6 grid gap-8 lg:grid-cols-[1fr_26rem]"><Skeleton className="aspect-[16/10] rounded-2xl" /><Skeleton className="h-96 rounded-2xl" /></div></div>
  if (q.isError) {
    if (q.error instanceof ApiRequestError && q.error.status === 404) return <NotFoundPage />
    return <div className="mx-auto max-w-3xl px-4 py-16"><Alert kind="error">{errorMessage(q.error)}</Alert></div>
  }
  const d = q.data
  const r = d.summary
  const quoteError = quote.error instanceof ApiRequestError ? quote.error : null
  const reserveError = reserve.error instanceof ApiRequestError ? reserve.error : null

  const onReserve = () => {
    if (!authed) return navigate('/login', { state: { from: location.pathname + location.search } })
    reserve.mutate()
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-6">
      <nav aria-label="Breadcrumb" className="flex items-center gap-1.5 text-sm text-slate-500">
        <Link to="/" className="hover:underline">Home</Link><ChevronRight className="h-3.5 w-3.5" aria-hidden /><Link to={`/rent?${params}`} className="hover:underline">Rent</Link><ChevronRight className="h-3.5 w-3.5" aria-hidden /><span className="font-medium text-navy-900">{r.model}</span>
      </nav>
      <header className="mt-4 flex flex-wrap items-start justify-between gap-3">
        <div><h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">{r.brand} {r.model}</h1><p className="mt-1 flex items-center gap-1.5 text-slate-600"><MapPin className="h-4 w-4" aria-hidden />{r.city} · {r.year}</p></div>
        {r.bookingMode === 'INSTANT' ? <span className="inline-flex items-center gap-1.5 rounded-full bg-warm/10 px-3.5 py-1.5 text-sm font-bold text-orange-700"><Zap className="h-4 w-4" aria-hidden />Instant booking</span>
          : <span className="inline-flex items-center gap-1.5 rounded-full bg-slate-100 px-3.5 py-1.5 text-sm font-bold text-slate-700"><Info className="h-4 w-4" aria-hidden />Host approval needed</span>}
      </header>

      <div className="mt-6 grid gap-8 lg:grid-cols-[1fr_26rem]">
        <div className="min-w-0 space-y-8">
          <ImageGallery images={d.images} alt={r.title} />
          <section aria-label="Key details" className="grid grid-cols-2 gap-3 md:grid-cols-4">
            {[[Fuel, 'Fuel', FUEL_LABEL[r.fuel]], [Settings2, 'Gearbox', TRANSMISSION_LABEL[r.transmission]], [Users, 'Seats', String(r.seats)], [Gauge, 'Included', `${r.kmAllowancePerDay} km/day`]].map(([Icon, label, value]) => {
              const I = Icon as typeof Fuel
              return <div key={label as string} className="flex items-center gap-3 rounded-xl bg-white p-3.5 shadow-card ring-1 ring-slate-200"><I className="h-5 w-5 text-accent" aria-hidden /><div><p className="text-xs text-slate-500">{label as string}</p><p className="text-sm font-semibold">{value as string}</p></div></div>
            })}
          </section>
          {d.description && <p className="leading-relaxed text-slate-700">{d.description}</p>}

          <section aria-labelledby="terms-h" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
            <h2 id="terms-h" className="text-xl font-bold">Rental terms</h2>
            <dl className="mt-4 grid gap-x-8 gap-y-3 sm:grid-cols-2">
              {[
                ['Daily price', formatRupees(r.dailyPrice)],
                ['Hourly price', r.hourlyPrice ? formatRupees(r.hourlyPrice) : 'Not offered'],
                ['Security deposit (refundable)', formatRupees(r.securityDeposit)],
                ['Kilometre allowance', `${r.kmAllowancePerDay} km per day`],
                ['Extra kilometres', `${formatRupees(d.excessKmRate)} per km`],
                ['Weekly discount', d.weeklyDiscountPct > 0 ? `${d.weeklyDiscountPct}% from 7 days` : 'None'],
                ['Minimum rental', `${d.minDurationHours} hours`],
                ['Booking notice', `${d.minNoticeHours} hours`],
              ].map(([k, v]) => <div key={k} className="flex justify-between gap-4 border-b border-slate-100 py-2 text-sm"><dt className="text-slate-500">{k}</dt><dd className="text-right font-semibold">{v}</dd></div>)}
            </dl>
            <div className="mt-6 grid gap-6 md:grid-cols-2">
              <div><h3 className="flex items-center gap-2 font-semibold"><Droplets className="h-4 w-4 text-accent" aria-hidden />Fuel policy</h3><p className="mt-1 text-sm text-slate-600">{d.fuelPolicy}</p></div>
              <div><h3 className="flex items-center gap-2 font-semibold"><ShieldCheck className="h-4 w-4 text-accent" aria-hidden />Insurance</h3><p className="mt-1 text-sm text-slate-600">{d.insuranceInfo ?? 'Ask the host about insurance cover.'}</p></div>
            </div>
            {d.pickupInstructions && <div className="mt-6"><h3 className="font-semibold">Pickup and drop-off</h3><p className="mt-1 text-sm text-slate-600">{d.pickupInstructions}</p></div>}
            <div className="mt-6"><h3 className="font-semibold">Cancellation policy</h3>
              <ul className="mt-2 space-y-1 text-sm text-slate-600">
                {d.cancellationTiers.map((t, i, a) => <li key={t.minHoursBeforePickup}>{i === 0 ? `${t.minHoursBeforePickup} hours or more before pickup` : t.minHoursBeforePickup === 0 ? `Less than ${a[i - 1].minHoursBeforePickup} hours before pickup` : `${t.minHoursBeforePickup} to ${a[i - 1].minHoursBeforePickup} hours before pickup`}: <strong>{t.refundPercent}% of the rental charge back</strong>. The security deposit is always refunded.</li>)}
              </ul>
              <p className="mt-2 text-xs text-slate-500">Refund tiers are development assumptions pending business and legal review.</p></div>
          </section>

          <section aria-labelledby="cal-h" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
            <h2 id="cal-h" className="flex items-center gap-2 text-xl font-bold"><CalendarX className="h-5 w-5 text-accent" aria-hidden />When it is not available</h2>
            {calendar.data && calendar.data.length > 0 ? (
              <ul className="mt-3 space-y-2 text-sm">{calendar.data.map((c, i) => <li key={i} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2"><span>{formatRange(c.from, c.to)}</span><span className="text-xs font-semibold text-slate-500">{c.reason === 'BOOKED' ? 'Booked' : 'Blocked by host'}</span></li>)}</ul>
            ) : <p className="mt-2 text-sm text-slate-600">No bookings or blocked dates in the next 90 days.</p>}
          </section>

          <ReviewsSection rentalId={id} />
          <section aria-label="Pickup points"><h2 className="text-xl font-bold">Pickup and drop-off points</h2>
            <ul className="mt-3 grid gap-3 sm:grid-cols-2">{d.locations.map((l) => <li key={l.id} className="rounded-xl border border-slate-200 bg-white p-4"><p className="font-semibold">{l.name}</p><p className="text-sm text-slate-600">{l.address}</p><p className="mt-1 text-xs text-slate-500">{[l.pickup && 'Pickup', l.dropoff && 'Drop-off'].filter(Boolean).join(' and ')}</p></li>)}</ul></section>
        </div>

        <aside className="lg:sticky lg:top-24 lg:self-start" aria-label="Book this car">
          <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
            <p className="text-sm text-slate-500">From</p>
            <p className="text-3xl font-extrabold tracking-tight">{formatRupees(r.dailyPrice)}<span className="text-base font-medium text-slate-500"> / day</span></p>
            {r.hourlyPrice && <p className="text-sm text-slate-500">or {formatRupees(r.hourlyPrice)} per hour for short trips</p>}
            <div className="mt-5 space-y-3">
              <DateTimeField label="Pickup" value={from} onChange={(v) => v && setWindow({ from: v })} min={new Date().toISOString()} />
              <DateTimeField label="Return" value={to} onChange={(v) => v && setWindow({ to: v })} error={!validWindow ? 'Return must be after pickup' : undefined} />
              <Select label="Pickup point" value={pickup} onChange={(e) => setPickup(e.target.value)}>{d.locations.filter((l) => l.pickup).map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}</Select>
              <Select label="Drop-off point" value={drop} onChange={(e) => setDrop(e.target.value)}>{d.locations.filter((l) => l.dropoff).map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}</Select>
            </div>
            <div className="mt-5 border-t border-slate-100 pt-4" aria-live="polite">
              {quote.isFetching && !quote.data && <Skeleton className="h-40" />}
              {quoteError && <Alert kind="warning">{quoteError.details[0]?.message ?? quoteError.message}</Alert>}
              {quote.data && !quoteError && <PriceBreakdown quote={quote.data} />}
            </div>
            {reserveError && <div className="mt-4"><Alert kind="error">{reserveError.message}</Alert></div>}
            <Button className="mt-5 w-full" size="md" onClick={onReserve} loading={reserve.isPending} disabled={!quote.data || !!quoteError || !pickup || !drop}>
              {r.bookingMode === 'INSTANT' ? 'Reserve this car' : 'Request to book'}
            </Button>
            <p className="mt-3 text-center text-xs text-slate-500">{r.bookingMode === 'INSTANT' ? 'We hold the car for you while you complete payment. You are not charged yet.' : 'The host reviews your request first. You pay only after they approve.'}</p>
          </div>
          <div className="mt-4 flex items-center gap-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
            <span className="flex h-11 w-11 items-center justify-center rounded-full bg-slate-100">{r.partner.type === 'BUSINESS' ? <Store className="h-5 w-5" aria-hidden /> : <User className="h-5 w-5" aria-hidden />}</span>
            <div><p className="font-semibold">{r.partner.name}</p><p className="text-xs text-slate-500">{r.partner.type === 'BUSINESS' ? 'Rental company' : 'Individual owner'}. Not verified by AutoHive.</p></div>
          </div>
          {r.demo && <p className="mt-4 rounded-xl bg-navy-900/5 p-3 text-xs text-slate-600"><strong>Demo listing.</strong> The host, car and prices are fictional. Booking here uses simulated payments.</p>}
        </aside>
      </div>
    </div>
  )
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Check, MapPin, Printer, Receipt } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Modal } from '@/components/ui/Modal'
import { PageSpinner } from '@/components/ui/Spinner'
import { bookingsApi } from '@/features/rentals/api'
import { ReviewForm } from '@/features/reviews/ReviewForm'
import { PriceBreakdown } from '@/features/rentals/components/PriceBreakdown'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import { formatRange } from '@/utils/dates'
import { formatRupees } from '@/utils/format'
import { BookingStatusPill } from './BookingsPage'

const STEPS = ['Reserved', 'Confirmed', 'In progress', 'Completed']
const stepIndex = (s: string) => ({ PAYMENT_PENDING: 0, PENDING: 0, CONFIRMED: 1, ACTIVE: 2, COMPLETED: 3 } as Record<string, number>)[s] ?? -1

export default function BookingDetailPage() {
  const { id = '' } = useParams()
  const [params] = useSearchParams()
  const qc = useQueryClient()
  const [cancelOpen, setCancelOpen] = useState(false)
  const [reason, setReason] = useState('')
  const q = useQuery({ queryKey: ['booking', id], queryFn: () => bookingsApi.get(id) })
  const cancellable = q.data && ['PENDING', 'PAYMENT_PENDING', 'CONFIRMED'].includes(q.data.status)
  const preview = useQuery({ queryKey: ['cancel-preview', id], queryFn: () => bookingsApi.preview(id), enabled: cancelOpen })
  const cancel = useMutation({
    mutationFn: () => bookingsApi.cancel(id, reason.trim() || undefined),
    onSuccess: () => { toast.success('Booking cancelled'); setCancelOpen(false); void qc.invalidateQueries({ queryKey: ['booking', id] }); void qc.invalidateQueries({ queryKey: ['bookings'] }) },
    onError: (e) => toast.error(errorMessage(e)),
  })

  if (q.isPending) return <PageSpinner />
  if (q.isError) return <Alert kind="error">{errorMessage(q.error)}</Alert>
  const b = q.data
  const idx = stepIndex(b.status)

  return (
    <div className="max-w-3xl">
      <Link to="/account/bookings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-accent hover:underline"><ArrowLeft className="h-4 w-4" aria-hidden />All bookings</Link>
      {params.get('confirmed') && b.status === 'CONFIRMED' && (
        <div className="mt-4"><Alert kind="success"><strong>Your booking is confirmed.</strong> {b.paymentMode === 'DEV_SIMULATED' ? 'This payment was simulated, so no money was charged.' : 'A receipt is available below.'}</Alert></div>
      )}
      <div className="mt-4 flex flex-wrap items-start justify-between gap-3">
        <div><div className="flex items-center gap-2"><BookingStatusPill status={b.status} /><span className="text-sm text-slate-500">{b.ref}</span></div>
          <h1 className="mt-2 text-3xl font-extrabold tracking-tight">{b.rental.title}</h1><p className="text-slate-600">{b.rental.partnerName} · {b.rental.city}</p></div>
        {b.rental.cover && <img src={b.rental.cover.thumbUrl} alt="" className="h-24 w-36 rounded-xl object-cover" />}
      </div>

      {idx >= 0 && (
        <ol className="mt-8 grid grid-cols-4 gap-2" aria-label="Booking progress">
          {STEPS.map((s, i) => (
            <li key={s}><div className={`h-1.5 rounded-full ${i <= idx ? 'bg-accent' : 'bg-slate-200'}`} />
              <p className={`mt-2 flex items-center gap-1 text-xs font-semibold ${i <= idx ? 'text-navy-900' : 'text-slate-400'}`}>{i < idx && <Check className="h-3 w-3" aria-hidden />}{s}</p></li>
          ))}
        </ol>
      )}

      {(b.status === 'PAYMENT_PENDING' || b.status === 'PENDING') && <div className="mt-6"><Link to={`/checkout/${b.id}`}><Button>Continue to checkout</Button></Link></div>}
      {b.status === 'CANCELLED' && <div className="mt-6"><Alert kind="warning"><strong>Cancelled.</strong> {b.cancelReason} {b.refundAmount != null && <>Refund: <strong>{formatRupees(b.refundAmount)}</strong>{b.paymentMode === 'DEV_SIMULATED' ? ' (simulated)' : ''}.</>}</Alert></div>}

      <div className="mt-8 grid gap-6 md:grid-cols-2">
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card" aria-labelledby="trip-h">
          <h2 id="trip-h" className="font-bold">Trip</h2>
          <p className="mt-2 text-sm font-semibold">{formatRange(b.startAt, b.endAt)}</p>
          <p className="mt-3 flex items-start gap-2 text-sm text-slate-600"><MapPin className="mt-0.5 h-4 w-4 shrink-0" aria-hidden /><span><strong>Pickup:</strong> {b.pickup.name}, {b.pickup.address}<br /><strong>Drop-off:</strong> {b.dropoff.name}, {b.dropoff.address}</span></p>
          {b.driverName && <p className="mt-3 text-sm text-slate-600"><strong>Driver:</strong> {b.driverName}</p>}
          {b.odometerStart != null && <p className="mt-1 text-sm text-slate-600">Odometer at pickup: {b.odometerStart.toLocaleString('en-IN')} km{b.odometerEnd != null && `, at return: ${b.odometerEnd.toLocaleString('en-IN')} km`}</p>}
        </section>
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card" aria-labelledby="price-h"><h2 id="price-h" className="mb-2 font-bold">Price</h2><PriceBreakdown quote={b.quote} totalLabel={b.paid ? 'Total paid' : 'Total to pay'} /></section>
      </div>

      {b.status === 'COMPLETED' && <ReviewForm bookingId={b.id} rentalId={b.rental.id} />}
      <div className="mt-6 flex flex-wrap gap-3">
        {b.paid && <Link to={`/account/bookings/${b.id}/receipt`}><Button variant="secondary"><Receipt className="h-4 w-4" aria-hidden />View receipt</Button></Link>}
        {cancellable && b.status === 'CONFIRMED' && <Button variant="secondary" className="text-red-600" onClick={() => setCancelOpen(true)}>Cancel booking</Button>}
      </div>

      <Modal open={cancelOpen} onClose={() => setCancelOpen(false)} title="Cancel this booking?">
        {preview.isPending ? <PageSpinner /> : preview.data && (
          <div className="space-y-4">
            <div className="rounded-xl bg-slate-50 p-4 text-sm">
              <p>Your pickup is in <strong>{preview.data.hoursBeforePickup} hours</strong>.</p>
              <p className="mt-2 text-lg font-extrabold">You would get back {formatRupees(preview.data.refundAmount)}</p>
              <p className="mt-1 text-slate-600">{preview.data.note}</p>
              {b.paymentMode === 'DEV_SIMULATED' && <p className="mt-2 text-xs text-amber-800">Simulated payment: no real money moves.</p>}
            </div>
            <div><label htmlFor="cr" className="mb-1.5 block text-sm font-medium">Reason (optional)</label><input id="cr" value={reason} onChange={(e) => setReason(e.target.value)} maxLength={300} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" /></div>
            <div className="flex gap-3"><Button variant="danger" loading={cancel.isPending} onClick={() => cancel.mutate()}>Yes, cancel booking</Button><Button variant="ghost" onClick={() => setCancelOpen(false)}>Keep it</Button></div>
          </div>
        )}
      </Modal>
    </div>
  )
}

export function ReceiptPage() {
  const { id = '' } = useParams()
  const q = useQuery({ queryKey: ['receipt', id], queryFn: () => bookingsApi.receipt(id) })
  if (q.isPending) return <PageSpinner />
  if (q.isError) return <Alert kind="error">{errorMessage(q.error)}</Alert>
  const r = q.data
  return (
    <div className="max-w-2xl">
      <div className="flex items-center justify-between print:hidden"><Link to={`/account/bookings/${id}`} className="inline-flex items-center gap-1.5 text-sm font-semibold text-accent hover:underline"><ArrowLeft className="h-4 w-4" aria-hidden />Back</Link>
        <Button variant="secondary" onClick={() => window.print()}><Printer className="h-4 w-4" aria-hidden />Print or save as PDF</Button></div>
      <article className="mt-4 rounded-2xl border border-slate-200 bg-white p-8 shadow-card print:border-0 print:shadow-none" aria-label="Receipt">
        <div className="flex items-start justify-between"><div><h1 className="text-2xl font-extrabold">Receipt</h1><p className="text-sm text-slate-500">{r.receiptNo}</p></div><p className="text-xl font-extrabold text-accent">AutoHive</p></div>
        {r.paymentMode === 'DEV_SIMULATED' && <p className="mt-4 rounded-lg border-2 border-dashed border-amber-400 bg-amber-50 p-3 text-sm font-semibold text-amber-900">{r.notice}</p>}
        <dl className="mt-6 grid grid-cols-2 gap-4 text-sm"><div><dt className="text-slate-500">Booking</dt><dd className="font-semibold">{r.bookingRef}</dd></div><div><dt className="text-slate-500">Paid on</dt><dd className="font-semibold">{new Date(r.paidAt).toLocaleString('en-IN')}</dd></div>
          <div><dt className="text-slate-500">Renter</dt><dd className="font-semibold">{r.renterName}</dd></div><div><dt className="text-slate-500">Host</dt><dd className="font-semibold">{r.partnerName}</dd></div>
          <div className="col-span-2"><dt className="text-slate-500">Car and dates</dt><dd className="font-semibold">{r.rentalTitle}, {formatRange(r.startAt, r.endAt)}</dd></div></dl>
        <div className="mt-6 border-t border-slate-200 pt-4"><PriceBreakdown quote={r.quote} totalLabel="Total paid" /></div>
        <p className="mt-4 text-sm"><strong>Amount paid:</strong> {formatRupees(r.amountPaid)} {r.refundAmount != null && <span className="text-slate-600">· Refunded: {formatRupees(r.refundAmount)}</span>}</p>
      </article>
    </div>
  )
}

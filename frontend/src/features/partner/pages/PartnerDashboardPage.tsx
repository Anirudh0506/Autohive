import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarClock, CarFront, Pencil, Plus, Wallet } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { Modal } from '@/components/ui/Modal'
import { PageSpinner } from '@/components/ui/Spinner'
import { StatusPill } from '@/features/engagement/pages/ActivityPage'
import { BookingStatusPill } from '@/features/bookings/pages/BookingsPage'
import { partnerApi } from '@/features/rentals/api'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { Booking, PartnerRental } from '@/types/rental'
import { formatRange } from '@/utils/dates'
import { formatPhone, formatRupees } from '@/utils/format'

const STATUS: Record<PartnerRental['status'], { label: string; cls: string }> = {
  DRAFT: { label: 'Draft', cls: 'bg-slate-100 text-slate-700' },
  PENDING_VERIFICATION: { label: 'Verification in progress', cls: 'bg-amber-50 text-amber-800' },
  ACTIVE: { label: 'Live', cls: 'bg-emerald-50 text-emerald-700' },
  PAUSED: { label: 'Paused', cls: 'bg-slate-100 text-slate-600' },
  REJECTED: { label: 'Needs changes', cls: 'bg-red-50 text-red-700' },
}

function RentalRow({ r }: { r: PartnerRental }) {
  const qc = useQueryClient()
  const act = useMutation({
    mutationFn: ({ fn }: { fn: (id: string) => Promise<unknown>; done: string }) => fn(r.summary.id),
    onSuccess: (_d, v) => { toast.success(v.done); void qc.invalidateQueries({ queryKey: ['partner-rentals'] }); void qc.invalidateQueries({ queryKey: ['partner-dashboard'] }) },
    onError: (e) => toast.error(errorMessage(e)),
  })
  const s = STATUS[r.status]
  const run = (fn: (id: string) => Promise<unknown>, done: string) => act.mutate({ fn, done })
  return (
    <li className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-card sm:flex-row">
      <div className="h-28 w-full shrink-0 overflow-hidden rounded-xl bg-slate-200 sm:w-44">{r.images[0] ? <img src={r.images[0].thumbUrl} alt="" className="h-full w-full object-cover" /> : <div className="flex h-full items-center justify-center text-xs text-slate-500">No photos</div>}</div>
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap gap-2"><StatusPill text={s.label} cls={s.cls} />{r.demo && <StatusPill text="Demo" cls="bg-navy-900/10 text-navy-800" />}<StatusPill text={r.summary.bookingMode === 'INSTANT' ? 'Instant booking' : 'Approval needed'} cls="bg-slate-100 text-slate-600" /></div>
        <h3 className="mt-1.5 truncate text-lg font-bold">{r.summary.title}</h3>
        <p className="text-sm text-slate-600">{formatRupees(r.summary.dailyPrice)}/day · deposit {formatRupees(r.summary.securityDeposit)} · {r.summary.city}</p>
        {r.status === 'REJECTED' && r.rejectReason && <p className="mt-2 rounded-lg bg-red-50 p-2.5 text-sm text-red-800"><strong>Reviewer note: </strong>{r.rejectReason}</p>}
        {r.status === 'DRAFT' && <p className="mt-2 text-sm text-slate-500">Photos: {r.images.length}/3 minimum · RC: {r.documents.some((d) => d.type === 'RC') ? 'uploaded' : 'missing'}</p>}
        <div className="mt-3 flex flex-wrap gap-2">
          {r.status !== 'PENDING_VERIFICATION' && <Link to={`/partner/rentals/${r.summary.id}`}><Button size="sm" variant="secondary"><Pencil className="h-3.5 w-3.5" aria-hidden />Manage</Button></Link>}
          {(r.status === 'DRAFT' || r.status === 'REJECTED') && <Button size="sm" loading={act.isPending} onClick={() => run(partnerApi.submit, 'Submitted for verification')}>Submit for verification</Button>}
          {r.status === 'ACTIVE' && <><Link to={`/rent/${r.summary.id}`}><Button size="sm" variant="secondary">View</Button></Link><Button size="sm" variant="secondary" onClick={() => run(partnerApi.pause, 'Listing paused')}>Pause</Button></>}
          {r.status === 'PAUSED' && <Button size="sm" onClick={() => run(partnerApi.resume, 'Listing is live again')}>Resume</Button>}
        </div>
      </div>
    </li>
  )
}

function BookingRow({ b }: { b: Booking }) {
  const qc = useQueryClient()
  const [modal, setModal] = useState<null | 'handover' | 'return' | 'licence' | 'cancel'>(null)
  const [odo, setOdo] = useState('')
  const [reason, setReason] = useState('')
  const done = () => { setModal(null); void qc.invalidateQueries({ queryKey: ['partner-bookings'] }); void qc.invalidateQueries({ queryKey: ['partner-dashboard'] }) }
  const fail = (e: unknown) => toast.error(errorMessage(e))
  const approve = useMutation({ mutationFn: () => partnerApi.approve(b.id), onSuccess: () => { toast.success('Approved. The renter has been asked to pay.'); done() }, onError: (e) => { fail(e); done() } })
  const reject = useMutation({ mutationFn: () => partnerApi.reject(b.id, reason || undefined), onSuccess: () => { toast.info('Request declined'); done() }, onError: fail })
  const handover = useMutation({ mutationFn: () => partnerApi.handover(b.id, Number(odo)), onSuccess: () => { toast.success('Car handed over'); done() }, onError: fail })
  const ret = useMutation({ mutationFn: () => partnerApi.returnCar(b.id, Number(odo)), onSuccess: () => { toast.success('Rental completed'); done() }, onError: fail })
  const cancel = useMutation({ mutationFn: () => partnerApi.cancel(b.id, reason || undefined), onSuccess: () => { toast.info('Booking cancelled and refunded'); done() }, onError: fail })
  const licence = useQuery({ queryKey: ['licence', b.id], queryFn: () => partnerApi.licence(b.id), enabled: modal === 'licence' })

  return (
    <li className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div><div className="flex items-center gap-2"><BookingStatusPill status={b.status} /><span className="text-xs text-slate-500">{b.ref}</span></div>
          <h3 className="mt-1 text-lg font-bold">{b.rental.title}</h3><p className="text-sm text-slate-600">{formatRange(b.startAt, b.endAt)}</p></div>
        <p className="text-right"><span className="text-lg font-extrabold">{formatRupees(b.quote.rentalCharge)}</span><span className="block text-xs text-slate-500">rental charge</span></p>
      </div>
      <p className="mt-2 text-sm text-slate-600"><strong>Renter:</strong> {b.renter?.name}{b.renter?.phone ? ` · ${formatPhone(b.renter.phone)}` : ' (phone shared once confirmed)'}</p>
      <div className="mt-3 flex flex-wrap gap-2">
        {b.status === 'PENDING' && <><Button size="sm" loading={approve.isPending} onClick={() => approve.mutate()}>Approve</Button><Button size="sm" variant="secondary" onClick={() => setModal('cancel')}>Decline</Button></>}
        {b.status === 'CONFIRMED' && <><Button size="sm" variant="secondary" onClick={() => setModal('licence')}>View licence</Button><Button size="sm" onClick={() => setModal('handover')}>Hand over car</Button><Button size="sm" variant="ghost" className="text-red-600" onClick={() => setModal('cancel')}>Cancel</Button></>}
        {b.status === 'ACTIVE' && <Button size="sm" onClick={() => setModal('return')}>Mark returned</Button>}
      </div>

      <Modal open={modal === 'handover' || modal === 'return'} onClose={() => setModal(null)} title={modal === 'handover' ? 'Hand over the car' : 'Record the return'}>
        <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); if (odo) (modal === 'handover' ? handover : ret).mutate() }}>
          <div><label htmlFor={`odo-${b.id}`} className="mb-1.5 block text-sm font-medium">Odometer reading (km)</label>
            <input id={`odo-${b.id}`} type="number" min={0} value={odo} onChange={(e) => setOdo(e.target.value)} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" /></div>
          {modal === 'return' && b.odometerStart != null && <p className="text-sm text-slate-600">Reading at pickup: {b.odometerStart.toLocaleString('en-IN')} km. Allowance: {b.quote.kmAllowance.toLocaleString('en-IN')} km.</p>}
          <Button type="submit" className="w-full" disabled={!odo} loading={handover.isPending || ret.isPending}>{modal === 'handover' ? 'Confirm handover' : 'Complete rental'}</Button>
        </form>
      </Modal>
      <Modal open={modal === 'licence'} onClose={() => setModal(null)} title="Driver's licence">
        {licence.isPending ? <PageSpinner /> : licence.isError ? <Alert kind="error">{errorMessage(licence.error)}</Alert> : licence.data && (
          <div className="space-y-3 text-sm"><p><strong>Driver:</strong> {licence.data.driverName}</p><p><strong>Licence number:</strong> <span className="font-mono">{licence.data.licenceNumber}</span></p>
            {licence.data.documentUrl && <a href={licence.data.documentUrl} target="_blank" rel="noopener noreferrer" className="font-semibold text-accent underline">Open licence photo (link expires in 2 minutes)</a>}
            <p className="text-xs text-slate-500">This view is logged. Use it only to check the driver at handover.</p></div>
        )}
      </Modal>
      <Modal open={modal === 'cancel'} onClose={() => setModal(null)} title={b.status === 'PENDING' ? 'Decline this request' : 'Cancel this booking'}>
        <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); (b.status === 'PENDING' ? reject : cancel).mutate() }}>
          {b.status === 'CONFIRMED' && <Alert kind="warning">The renter is refunded in full when a host cancels.</Alert>}
          <div><label htmlFor={`rs-${b.id}`} className="mb-1.5 block text-sm font-medium">Reason (shown to the renter)</label>
            <input id={`rs-${b.id}`} value={reason} onChange={(e) => setReason(e.target.value)} maxLength={300} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" /></div>
          <Button type="submit" variant="danger" className="w-full" loading={reject.isPending || cancel.isPending}>{b.status === 'PENDING' ? 'Decline request' : 'Cancel booking'}</Button>
        </form>
      </Modal>
    </li>
  )
}

export default function PartnerDashboardPage() {
  const [tab, setTab] = useState<'bookings' | 'cars'>('bookings')
  const dash = useQuery({ queryKey: ['partner-dashboard'], queryFn: partnerApi.dashboard })
  const rentals = useQuery({ queryKey: ['partner-rentals'], queryFn: partnerApi.list })
  const bookings = useQuery({ queryKey: ['partner-bookings'], queryFn: () => partnerApi.bookings(), refetchInterval: 30_000 })
  const d = dash.data
  const needsAction = (bookings.data ?? []).filter((b) => b.status === 'PENDING')
  const rest = (bookings.data ?? []).filter((b) => b.status !== 'PENDING')

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div><h1 className="text-3xl font-extrabold tracking-tight">Rental partner dashboard</h1><p className="mt-1 text-slate-600">Your cars, booking requests and earnings.</p></div>
        <Link to="/partner/rentals/new"><Button><Plus className="h-4 w-4" aria-hidden />Add a car</Button></Link>
      </div>
      {dash.isError && <div className="mt-4"><Alert kind="error">{errorMessage(dash.error)}</Alert></div>}
      <div className="mt-6 grid grid-cols-2 gap-4 lg:grid-cols-4">
        {[[CarFront, 'Live cars', d?.active ?? 0, false], [CalendarClock, 'Requests to answer', d?.pendingRequests ?? 0, true], [CalendarClock, 'Upcoming rentals', d?.upcoming ?? 0, false]].map(([I, label, v, hl]) => {
          const Icon = I as typeof Wallet
          return <div key={label as string} className={`rounded-2xl border p-5 shadow-card ${hl && (v as number) > 0 ? 'border-accent bg-accent/5' : 'border-slate-200 bg-white'}`}><Icon className="h-5 w-5 text-accent" aria-hidden /><p className="mt-3 text-3xl font-extrabold">{v as number}</p><p className="text-sm text-slate-600">{label as string}</p></div>
        })}
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card"><Wallet className="h-5 w-5 text-accent" aria-hidden /><p className="mt-3 text-3xl font-extrabold">{formatRupees(d?.earningsCompleted ?? 0)}</p><p className="text-sm text-slate-600">Earned (completed)</p><p className="mt-1 text-xs text-slate-500">+ {formatRupees(d?.earningsUpcoming ?? 0)} upcoming</p></div>
      </div>
      <p className="mt-3 text-xs text-slate-500">Earnings are the rental charge minus the platform fee. GST and refundable deposits are not included. Payouts are not part of this version.</p>

      <div role="tablist" className="mt-8 inline-flex rounded-xl bg-slate-100 p-1 text-sm font-semibold">
        {([['bookings', `Bookings (${bookings.data?.length ?? 0})`], ['cars', `My cars (${rentals.data?.length ?? 0})`]] as const).map(([k, label]) => (
          <button key={k} role="tab" aria-selected={tab === k} onClick={() => setTab(k)} className={`rounded-lg px-4 py-2 ${tab === k ? 'bg-white shadow-sm' : 'text-slate-600'}`}>{label}</button>
        ))}
      </div>
      <div className="mt-6">
        {tab === 'bookings' && (bookings.isPending ? <PageSpinner /> : bookings.data?.length ? (
          <div className="space-y-6">
            {needsAction.length > 0 && <section aria-label="Requests waiting for you"><h2 className="mb-3 font-bold">Waiting for your answer</h2><ul className="space-y-4">{needsAction.map((b) => <BookingRow key={b.id} b={b} />)}</ul></section>}
            {rest.length > 0 && <section aria-label="Other bookings"><h2 className="mb-3 font-bold">All bookings</h2><ul className="space-y-4">{rest.map((b) => <BookingRow key={b.id} b={b} />)}</ul></section>}
          </div>
        ) : <EmptyState icon={CalendarClock} title="No bookings yet">Bookings on your cars show up here.</EmptyState>)}
        {tab === 'cars' && (rentals.isPending ? <PageSpinner /> : rentals.data?.length ? <ul className="space-y-4">{rentals.data.map((r) => <RentalRow key={r.summary.id} r={r} />)}</ul>
          : <EmptyState icon={CarFront} title="You have not added a car" action={<Link to="/partner/rentals/new"><Button>Add your first car</Button></Link>}>You set the price, deposit, kilometre limit and pickup points.</EmptyState>)}
      </div>
    </div>
  )
}

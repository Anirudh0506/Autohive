import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Check, CircleDot, Clock, FileText, Lock, ShieldAlert, Upload } from 'lucide-react'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { useForm } from 'react-hook-form'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { z } from 'zod'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { PageSpinner } from '@/components/ui/Spinner'
import { PriceBreakdown } from '@/features/rentals/components/PriceBreakdown'
import { bookingsApi, paymentsApi } from '@/features/rentals/api'
import { applyServerError } from '@/hooks/useFormError'
import { errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { toast } from '@/store/toastStore'
import { countdown, formatRange } from '@/utils/dates'
import { formatRupees } from '@/utils/format'
import { phoneSchema } from '@/utils/validation'

const driverSchema = z.object({
  driverName: z.string().trim().min(2, 'Enter the driver\'s full name').max(100),
  driverPhone: phoneSchema,
  licenceNumber: z.string().trim().regex(/^[A-Za-z0-9 /-]{8,20}$/, 'Enter your driving licence number'),
})
type DriverForm = z.infer<typeof driverSchema>

function Step({ n, title, done, children }: { n: number; title: string; done: boolean; children: ReactNode }) {
  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card" aria-labelledby={`step-${n}`}>
      <h2 id={`step-${n}`} className="flex items-center gap-3 text-lg font-bold">
        <span className={`flex h-7 w-7 items-center justify-center rounded-full text-sm ${done ? 'bg-emerald-600 text-white' : 'bg-navy-900 text-white'}`}>{done ? <Check className="h-4 w-4" aria-hidden /> : n}</span>
        {title}
      </h2>
      <div className="mt-4">{children}</div>
    </section>
  )
}

function HoldTimer({ expiresAt, onExpire }: { expiresAt: string; onExpire: () => void }) {
  const [left, setLeft] = useState(() => new Date(expiresAt).getTime() - Date.now())
  useEffect(() => {
    const t = setInterval(() => {
      const l = new Date(expiresAt).getTime() - Date.now()
      setLeft(l)
      if (l <= 0) { clearInterval(t); onExpire() }
    }, 1000)
    return () => clearInterval(t)
  }, [expiresAt, onExpire])
  return (
    <p role="timer" aria-live="off" className={`inline-flex items-center gap-2 rounded-full px-4 py-2 text-sm font-bold ${left < 120_000 ? 'bg-red-50 text-red-700' : 'bg-amber-50 text-amber-800'}`}>
      <Clock className="h-4 w-4" aria-hidden />Car held for you: {countdown(left)}
    </p>
  )
}

export default function CheckoutPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const qc = useQueryClient()
  const user = useAuthStore((s) => s.user)
  const fileInput = useRef<HTMLInputElement>(null)
  const [termsChecked, setTermsChecked] = useState(false)
  const [payError, setPayError] = useState<string | null>(null)
  const [formError, setFormError] = useState<string | null>(null)

  const q = useQuery({
    queryKey: ['booking', id], queryFn: () => bookingsApi.get(id), retry: false,
    refetchInterval: (query) => (query.state.data?.status === 'PENDING' ? 15_000 : false), // host decisions can arrive while this page is open
  })
  const config = useQuery({ queryKey: ['payments-config'], queryFn: paymentsApi.config, staleTime: 5 * 60_000 })
  const b = q.data
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['booking', id] }); void qc.invalidateQueries({ queryKey: ['bookings'] }) }

  const { register, handleSubmit, setError, reset, formState: { errors } } = useForm<DriverForm>({ resolver: zodResolver(driverSchema) })
  useEffect(() => { if (b) reset({ driverName: b.driverName ?? user?.fullName ?? '', driverPhone: b.driverPhone?.replace('+91', '') ?? user?.phone.replace('+91', '') ?? '', licenceNumber: '' }) }, [b?.id]) // eslint-disable-line react-hooks/exhaustive-deps

  const saveDriver = useMutation({ mutationFn: (v: DriverForm) => bookingsApi.setDriver(id, v), onSuccess: () => { toast.success('Driver details saved'); setFormError(null); refresh() }, onError: (e) => setFormError(applyServerError(e, setError)) })
  const uploadLicence = useMutation({ mutationFn: (f: File) => bookingsApi.uploadLicence(id, f), onSuccess: () => { toast.success('Licence photo uploaded'); refresh() }, onError: (e) => toast.error(errorMessage(e)) })
  const accept = useMutation({ mutationFn: () => bookingsApi.acceptTerms(id), onSuccess: refresh, onError: (e) => toast.error(errorMessage(e)) })
  const cancel = useMutation({ mutationFn: () => bookingsApi.cancel(id), onSuccess: () => { toast.info('Booking cancelled'); navigate('/account/bookings') }, onError: (e) => toast.error(errorMessage(e)) })
  const pay = useMutation({
    mutationFn: async () => {
      const p = await paymentsApi.initiate(id)
      // The backend verifies the (simulated) gateway signature itself. Nothing here can confirm a booking by assertion.
      return paymentsApi.simulate(p.id)
    },
    onSuccess: () => { refresh(); toast.success('Payment verified. Your booking is confirmed.'); navigate(`/account/bookings/${id}?confirmed=1`, { replace: true }) },
    onError: (e) => { setPayError(errorMessage(e)); refresh() },
  })

  if (q.isPending) return <PageSpinner label="Loading your booking" />
  if (q.isError) return <div className="mx-auto max-w-2xl px-4 py-16"><Alert kind="error">{errorMessage(q.error)}</Alert></div>
  if (!b) return null
  if (['CONFIRMED', 'ACTIVE', 'COMPLETED'].includes(b.status)) return <Navigate to={`/account/bookings/${b.id}`} replace />

  const driverDone = !!b.driverName && !!b.driverPhone && b.licenceProvided !== undefined && !!b.driverName
  const licenceDone = b.licenceProvided
  const termsDone = b.termsAccepted
  const ready = driverDone && licenceDone && termsDone && b.status === 'PAYMENT_PENDING'
  const simulated = config.data?.simulated ?? true
  const onLicence = (f?: File) => {
    if (!f) return
    if (!['image/jpeg', 'image/png', 'image/webp', 'application/pdf'].includes(f.type) || f.size > 10 * 1024 * 1024) return toast.error('Use a JPEG, PNG, WebP or PDF up to 10 MB.')
    uploadLicence.mutate(f)
  }

  if (b.status === 'EXPIRED' || b.status === 'CANCELLED') {
    return (
      <div className="mx-auto max-w-xl px-4 py-20 text-center">
        <ShieldAlert className="mx-auto h-10 w-10 text-amber-600" aria-hidden />
        <h1 className="mt-4 text-2xl font-extrabold">{b.status === 'EXPIRED' ? 'Your hold on this car expired' : 'This booking was cancelled'}</h1>
        <p className="mt-2 text-slate-600">{b.cancelReason ?? 'Nothing was charged. You can search again and reserve it if it is still free.'}</p>
        <Link to={`/rent/${b.rental.id}`} className="mt-6 inline-block"><Button>View this car again</Button></Link>
      </div>
    )
  }

  const awaiting = b.status === 'PENDING'

  return (
    <div className="mx-auto max-w-6xl px-4 py-10">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div><h1 className="text-3xl font-extrabold tracking-tight">{awaiting ? 'Request sent' : 'Complete your booking'}</h1><p className="mt-1 text-slate-600">Booking {b.ref}</p></div>
        {b.status === 'PAYMENT_PENDING' && b.holdExpiresAt && <HoldTimer expiresAt={b.holdExpiresAt} onExpire={refresh} />}
      </div>

      {awaiting && <div className="mt-6"><Alert kind="info"><strong>Waiting for {b.rental.partnerName} to approve.</strong> The car is not reserved until they do. This page updates by itself, and you only pay after approval. You can fill in your details now to save time.</Alert></div>}

      <div className="mt-8 grid gap-8 lg:grid-cols-[1fr_24rem]">
        <div className="space-y-6">
          <Step n={1} title="Driver details" done={driverDone}>
            <form onSubmit={handleSubmit((v) => { setFormError(null); saveDriver.mutate(v) })} noValidate className="grid gap-4 sm:grid-cols-2">
              {formError && <div className="sm:col-span-2"><Alert kind="error">{formError}</Alert></div>}
              <Input label="Driver's full name" autoComplete="name" error={errors.driverName?.message} {...register('driverName')} />
              <Input label="Driver's mobile number" inputMode="tel" error={errors.driverPhone?.message} {...register('driverPhone')} />
              <Input label="Driving licence number" className="sm:col-span-2" autoComplete="off" hint="Stored encrypted. Only the host can see it, and only after your booking is confirmed." error={errors.licenceNumber?.message} {...register('licenceNumber')} />
              <div className="sm:col-span-2"><Button type="submit" variant={driverDone ? 'secondary' : 'primary'} loading={saveDriver.isPending}>{driverDone ? 'Update details' : 'Save driver details'}</Button></div>
            </form>
          </Step>

          <Step n={2} title="Driving licence photo" done={licenceDone}>
            <input ref={fileInput} type="file" accept="image/jpeg,image/png,image/webp,application/pdf" className="sr-only" aria-label="Upload driving licence photo" onChange={(e) => onLicence(e.target.files?.[0])} />
            <div className="flex flex-wrap items-center gap-4">
              <Button variant={licenceDone ? 'secondary' : 'primary'} loading={uploadLicence.isPending} onClick={() => fileInput.current?.click()}><Upload className="h-4 w-4" aria-hidden />{licenceDone ? 'Replace photo' : 'Upload licence photo'}</Button>
              {licenceDone && <span className="inline-flex items-center gap-1.5 text-sm font-semibold text-emerald-700"><Check className="h-4 w-4" aria-hidden />Received</span>}
            </div>
            <p className="mt-3 flex items-start gap-2 text-xs text-slate-500"><Lock className="mt-0.5 h-3.5 w-3.5 shrink-0" aria-hidden />Stored privately. Never shown publicly. Shared with the host only after confirmation.</p>
          </Step>

          <Step n={3} title="Rental terms" done={termsDone}>
            <ul className="list-disc space-y-1.5 pl-5 text-sm text-slate-700">
              <li>You must be the driver named above and hold a valid driving licence.</li>
              <li>Return the car at the agreed time and place with the same fuel level.</li>
              <li>Kilometres beyond the allowance are charged at {formatRupees(b.quote.excessKmRate)} per km.</li>
              <li>The security deposit is refunded after the rental, less any damage or fines.</li>
              <li>Cancellations follow the refund tiers shown on the car's page.</li>
            </ul>
            <label className="mt-4 flex cursor-pointer items-start gap-3 text-sm">
              <input type="checkbox" className="mt-0.5 h-4 w-4 rounded border-slate-300 text-accent focus:ring-accent" checked={termsDone || termsChecked} disabled={termsDone || accept.isPending} onChange={(e) => { setTermsChecked(e.target.checked); if (e.target.checked) accept.mutate() }} />
              <span>I have read and accept the rental terms. <span className="text-slate-500">(Placeholder text. Legal terms need review before launch.)</span></span>
            </label>
          </Step>

          {!awaiting && (
            <Step n={4} title="Payment" done={false}>
              {simulated && (
                <div className="mb-4 rounded-xl border-2 border-dashed border-amber-400 bg-amber-50 p-4 text-sm text-amber-900">
                  <p className="flex items-center gap-2 font-bold"><CircleDot className="h-4 w-4" aria-hidden />Simulated payment (development)</p>
                  <p className="mt-1">No real money is charged. This uses a development adapter, and the server still verifies the payment signature before confirming your booking.</p>
                </div>
              )}
              {payError && <div className="mb-4"><Alert kind="error">{payError}</Alert></div>}
              {!ready && <p className="mb-3 text-sm text-slate-600">Complete steps 1 to 3 to enable payment.</p>}
              <Button className="h-12 w-full text-base" disabled={!ready} loading={pay.isPending} onClick={() => { setPayError(null); pay.mutate() }}>
                <FileText className="h-4 w-4" aria-hidden />{simulated ? `Pay ${formatRupees(b.quote.totalAmount)} (simulated)` : `Pay ${formatRupees(b.quote.totalAmount)}`}
              </Button>
              {config.data && !config.data.simulated && <p className="mt-3 text-sm text-red-700">A live payment gateway is not connected in this build.</p>}
            </Step>
          )}
        </div>

        <aside className="lg:sticky lg:top-24 lg:self-start" aria-label="Booking summary">
          <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-card">
            {b.rental.cover && <img src={b.rental.cover.thumbUrl} alt="" className="aspect-[16/9] w-full object-cover" />}
            <div className="p-5">
              <h2 className="text-lg font-bold">{b.rental.title}</h2>
              <p className="text-sm text-slate-600">{b.rental.partnerName} · {b.rental.city}</p>
              <p className="mt-3 text-sm"><strong>{formatRange(b.startAt, b.endAt)}</strong></p>
              <p className="mt-1 text-xs text-slate-500">Pickup: {b.pickup.name}. Drop-off: {b.dropoff.name}.</p>
              <div className="mt-4 border-t border-slate-100 pt-3"><PriceBreakdown quote={b.quote} /></div>
              <Button variant="ghost" className="mt-3 w-full text-red-600" loading={cancel.isPending} onClick={() => { if (window.confirm('Cancel this booking? Nothing has been charged.')) cancel.mutate() }}>{awaiting ? 'Withdraw request' : 'Cancel and release the car'}</Button>
            </div>
          </div>
        </aside>
      </div>
    </div>
  )
}

import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, CalendarX, FileCheck2, ImagePlus, Plus, Trash2 } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useFieldArray, useForm, useWatch } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { z } from 'zod'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { DateTimeField } from '@/components/ui/DateTimeField'
import { Input } from '@/components/ui/Input'
import { PageSpinner } from '@/components/ui/Spinner'
import { Select } from '@/components/ui/Select'
import { listingsApi } from '@/features/listings/api'
import { partnerApi } from '@/features/rentals/api'
import { applyServerError } from '@/hooks/useFormError'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { PartnerRental, RentalRequestBody } from '@/types/rental'
import { formatRange } from '@/utils/dates'

const THIS_YEAR = new Date().getFullYear()
const CITIES = ['Hyderabad', 'Bengaluru', 'Mumbai', 'Delhi', 'Pune', 'Chennai', 'Kolkata', 'Kochi', 'Goa', 'Jaipur', 'Chandigarh', 'Ahmedabad']
const REG = /^[A-Za-z]{2}[ -]?[0-9]{1,2}[ -]?[A-Za-z]{0,3}[ -]?[0-9]{4}$/
const num = (label: string) => z.coerce.number({ invalid_type_error: `Enter ${label}` })
const optNum = (min: number, max: number, label: string) =>
  z.string().optional().refine((v) => !v || (!Number.isNaN(Number(v)) && Number(v) >= min && Number(v) <= max), `${label} must be between ${min} and ${max}`)

const schema = z.object({
  brandSlug: z.string().min(1, 'Choose a brand'),
  modelId: z.string().min(1, 'Choose a model'),
  variantId: z.string().min(1, 'Choose a variant'),
  registrationNumber: z.string().trim().regex(REG, 'Enter a valid registration number, e.g. TS09AB1234'),
  manufactureYear: num('the year').int().min(1990).max(THIS_YEAR, 'Year cannot be in the future'),
  kmDriven: num('the kilometres').int().min(0).max(1_000_000),
  colour: z.string().trim().max(40).optional(),
  city: z.string().min(1, 'Choose the city'),
  dailyPrice: num('a daily price').min(100, 'At least ₹100').max(100000),
  hourlyPrice: optNum(20, 20000, 'Hourly price'),
  weeklyDiscountPct: optNum(0, 60, 'Discount'),
  securityDeposit: num('a deposit').min(0).max(500000),
  kmAllowancePerDay: num('the daily kilometres').int().min(20).max(2000),
  excessKmRate: num('the excess rate').min(1).max(500),
  minDurationHours: num('hours').int().min(1).max(72),
  maxDurationDays: num('days').int().min(1).max(90),
  minNoticeHours: num('hours').int().min(0).max(72),
  bookingMode: z.enum(['INSTANT', 'APPROVAL']),
  fuelPolicy: z.string().trim().max(200).optional(),
  insuranceInfo: z.string().trim().max(300).optional(),
  pickupInstructions: z.string().trim().max(1000).optional(),
  description: z.string().trim().max(2000).optional(),
  locations: z.array(z.object({ name: z.string().trim().min(2, 'Name the place').max(120), address: z.string().trim().min(3, 'Add an address').max(250), pickup: z.boolean(), dropoff: z.boolean() })).min(1, 'Add at least one location').max(8),
}).refine((v) => !v.hourlyPrice || Number(v.hourlyPrice) < v.dailyPrice, { path: ['hourlyPrice'], message: 'Should be lower than the daily price' })
  .refine((v) => v.locations.some((l) => l.pickup), { path: ['locations'], message: 'At least one pickup point is needed' })
  .refine((v) => v.locations.some((l) => l.dropoff), { path: ['locations'], message: 'At least one drop-off point is needed' })
type Form = z.infer<typeof schema>
type FormInput = z.input<typeof schema>

const area = 'block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm shadow-sm placeholder:text-slate-400 focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30'

function toBody(v: Form): RentalRequestBody {
  return { ...v, colour: v.colour || undefined, fuelPolicy: v.fuelPolicy || undefined, insuranceInfo: v.insuranceInfo || undefined, pickupInstructions: v.pickupInstructions || undefined, description: v.description || undefined,
    variantId: v.variantId, hourlyPrice: v.hourlyPrice ? Number(v.hourlyPrice) : undefined, weeklyDiscountPct: v.weeklyDiscountPct ? Number(v.weeklyDiscountPct) : 0 }
}

function Section({ title, hint, children }: { title: string; hint?: string; children: React.ReactNode }) {
  return <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card"><h2 className="text-lg font-bold">{title}</h2>{hint && <p className="mt-1 text-sm text-slate-600">{hint}</p>}<div className="mt-5">{children}</div></section>
}

function Assets({ rental, onChange }: { rental: PartnerRental; onChange: (r: PartnerRental) => void }) {
  const photoInput = useRef<HTMLInputElement>(null)
  const docInput = useRef<HTMLInputElement>(null)
  const [kind, setKind] = useState<'EXTERIOR' | 'INTERIOR'>('EXTERIOR')
  const [bo, setBo] = useState<{ from?: string; to?: string; reason: string }>({ reason: 'BLACKOUT' })
  const id = rental.summary.id
  const fail = (e: unknown) => toast.error(errorMessage(e))
  const photos = useMutation({ mutationFn: (f: File[]) => partnerApi.uploadPhotos(id, f, kind), onSuccess: (r) => { onChange(r); toast.success('Photos added') }, onError: fail })
  const delPhoto = useMutation({ mutationFn: (imageId: string) => partnerApi.deletePhoto(id, imageId), onSuccess: onChange, onError: fail })
  const doc = useMutation({ mutationFn: (f: File) => partnerApi.uploadDocument(id, 'RC', f), onSuccess: (r) => { onChange(r); toast.success('Document uploaded') }, onError: fail })
  const addBo = useMutation({ mutationFn: () => partnerApi.addBlackout(id, { from: bo.from!, to: bo.to!, reason: bo.reason }), onSuccess: (r) => { onChange(r); setBo({ reason: 'BLACKOUT' }); toast.success('Dates blocked') }, onError: fail })
  const delBo = useMutation({ mutationFn: (b: string) => partnerApi.removeBlackout(id, b), onSuccess: onChange, onError: fail })

  const pickPhotos = (l: FileList | null) => {
    const files = Array.from(l ?? [])
    const bad = files.find((f) => !['image/jpeg', 'image/png', 'image/webp'].includes(f.type) || f.size > 8 * 1024 * 1024)
    if (bad) return toast.error(`"${bad.name}" must be a JPEG, PNG or WebP image up to 8 MB.`)
    if (files.length) photos.mutate(files)
    if (photoInput.current) photoInput.current.value = ''
  }
  const pickDoc = (f?: File) => {
    if (!f) return
    if (!['image/jpeg', 'image/png', 'image/webp', 'application/pdf'].includes(f.type) || f.size > 10 * 1024 * 1024) return toast.error('Use a JPEG, PNG, WebP or PDF up to 10 MB.')
    doc.mutate(f)
  }

  return (
    <>
      <Section title="Photos" hint="At least 3, including the exterior. The first is the cover.">
        <input ref={photoInput} type="file" multiple accept="image/jpeg,image/png,image/webp" className="sr-only" aria-label="Choose photos" onChange={(e) => pickPhotos(e.target.files)} />
        <div className="flex flex-wrap items-center gap-3">
          <fieldset className="inline-flex rounded-xl bg-slate-100 p-1 text-sm font-semibold"><legend className="sr-only">Photo type</legend>
            {(['EXTERIOR', 'INTERIOR'] as const).map((k) => <label key={k} className={`cursor-pointer rounded-lg px-4 py-2 ${kind === k ? 'bg-white shadow-sm' : 'text-slate-600'}`}><input type="radio" className="sr-only" name="pk" checked={kind === k} onChange={() => setKind(k)} />{k === 'EXTERIOR' ? 'Exterior' : 'Interior'}</label>)}</fieldset>
          <Button onClick={() => photoInput.current?.click()} loading={photos.isPending}><ImagePlus className="h-4 w-4" aria-hidden />Add photos</Button><span className="text-sm text-slate-500">{rental.images.length} / 12</span>
        </div>
        {rental.images.length > 0 && <ul className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4">{rental.images.map((im, i) => (
          <li key={im.id} className="relative overflow-hidden rounded-xl border border-slate-200"><img src={im.thumbUrl} alt={`Photo ${i + 1}`} className="aspect-[4/3] w-full object-cover" />
            {i === 0 && <span className="absolute left-2 top-2 rounded-full bg-warm px-2 py-0.5 text-xs font-bold text-white">Cover</span>}
            <button type="button" onClick={() => delPhoto.mutate(im.id)} aria-label={`Delete photo ${i + 1}`} className="absolute right-2 top-2 rounded-full bg-white p-1.5 text-red-600 shadow"><Trash2 className="h-4 w-4" /></button></li>))}</ul>}
      </Section>

      <Section title="Ownership document" hint="Upload the registration certificate (RC). Stored privately and seen only by our verification team.">
        <input ref={docInput} type="file" accept="image/jpeg,image/png,image/webp,application/pdf" className="sr-only" aria-label="Upload registration certificate" onChange={(e) => pickDoc(e.target.files?.[0])} />
        <Button variant="secondary" loading={doc.isPending} onClick={() => docInput.current?.click()}><FileCheck2 className="h-4 w-4" aria-hidden />{rental.documents.some((d) => d.type === 'RC') ? 'Replace RC' : 'Upload RC'}</Button>
        {rental.documents.length > 0 && <ul className="mt-3 space-y-1 text-sm">{rental.documents.map((d) => <li key={d.id} className="flex items-center gap-2"><span className="font-semibold">{d.type}</span><span className={d.status === 'VERIFIED' ? 'text-emerald-700' : 'text-slate-500'}>{d.status.toLowerCase()}</span></li>)}</ul>}
      </Section>

      <Section title="Availability" hint="Block dates when the car is not available. Existing bookings cannot be overlapped.">
        <div className="grid gap-3 sm:grid-cols-[1fr_1fr_auto_auto] sm:items-end">
          <DateTimeField label="From" value={bo.from} onChange={(from) => setBo((b) => ({ ...b, from }))} />
          <DateTimeField label="To" value={bo.to} onChange={(to) => setBo((b) => ({ ...b, to }))} />
          <Select label="Reason" value={bo.reason} onChange={(e) => setBo((b) => ({ ...b, reason: e.target.value }))}><option value="BLACKOUT">Not available</option><option value="MAINTENANCE">Maintenance</option><option value="OWNER_USE">Own use</option></Select>
          <Button disabled={!bo.from || !bo.to} loading={addBo.isPending} onClick={() => addBo.mutate()}><CalendarX className="h-4 w-4" aria-hidden />Block</Button>
        </div>
        {rental.blackouts.length > 0 && <ul className="mt-4 space-y-2">{rental.blackouts.map((b) => <li key={b.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 text-sm"><span>{formatRange(b.from, b.to)} <span className="text-slate-500">· {b.reason.toLowerCase().replace('_', ' ')}</span></span><button type="button" onClick={() => delBo.mutate(b.id)} aria-label="Remove blocked period" className="text-red-600"><Trash2 className="h-4 w-4" /></button></li>)}</ul>}
      </Section>
    </>
  )
}

export default function RentalFormPage() {
  const { id: routeId } = useParams()
  const navigate = useNavigate()
  const qc = useQueryClient()
  const [rental, setRental] = useState<PartnerRental | null>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const loaded = useRef(false)

  const form = useForm<FormInput, unknown, Form>({
    resolver: zodResolver(schema), mode: 'onTouched',
    defaultValues: { bookingMode: 'INSTANT', kmAllowancePerDay: 250, excessKmRate: 10, minDurationHours: 4, maxDurationDays: 30, minNoticeHours: 2, weeklyDiscountPct: '0', securityDeposit: 0, locations: [{ name: '', address: '', pickup: true, dropoff: true }] },
  })
  const { register, control, setValue, getValues, handleSubmit, reset, setError, formState: { errors } } = form
  const { fields, append, remove } = useFieldArray({ control, name: 'locations' })
  const brandSlug = useWatch({ control, name: 'brandSlug' })
  const modelId = useWatch({ control, name: 'modelId' })

  const brands = useQuery({ queryKey: ['brands'], queryFn: listingsApi.brands, staleTime: 5 * 60_000 })
  const models = useQuery({ queryKey: ['models', brandSlug], queryFn: () => listingsApi.models(brandSlug!), enabled: !!brandSlug })
  const variants = useQuery({ queryKey: ['variants', modelId], queryFn: () => listingsApi.variants(modelId!), enabled: !!modelId })
  const existing = useQuery({ queryKey: ['partner-rental', routeId], queryFn: () => partnerApi.get(routeId!), enabled: !!routeId })

  useEffect(() => {
    const r = existing.data
    if (r && !loaded.current) {
      loaded.current = true
      setRental(r)
      reset({
        brandSlug: r.summary.brand ? '' : '', modelId: '', variantId: r.variantId, registrationNumber: r.registrationNumber, manufactureYear: r.manufactureYear, kmDriven: r.kmDriven, colour: r.colour ?? '', city: r.summary.city,
        dailyPrice: r.summary.dailyPrice, hourlyPrice: r.summary.hourlyPrice ? String(r.summary.hourlyPrice) : '', weeklyDiscountPct: String(r.weeklyDiscountPct), securityDeposit: r.summary.securityDeposit, kmAllowancePerDay: r.summary.kmAllowancePerDay,
        excessKmRate: r.excessKmRate, minDurationHours: r.minDurationHours, maxDurationDays: r.maxDurationDays, minNoticeHours: r.minNoticeHours, bookingMode: r.summary.bookingMode, fuelPolicy: r.fuelPolicy,
        insuranceInfo: r.insuranceInfo ?? '', pickupInstructions: r.pickupInstructions ?? '', description: r.description ?? '', locations: r.locations.map((l) => ({ name: l.name, address: l.address, pickup: l.pickup, dropoff: l.dropoff })),
      })
      const b = brands.data?.find((x) => r.summary.brand === x.name)
      if (b) setValue('brandSlug', b.slug)
    }
  }, [existing.data, brands.data, reset, setValue])
  useEffect(() => {
    if (rental && models.data && !getValues('modelId')) {
      const m = models.data.find((x) => x.slug === rental.modelSlug)
      if (m) setValue('modelId', m.id)
    }
  }, [rental, models.data, getValues, setValue])
  useEffect(() => { if (rental && brands.data && !getValues('brandSlug')) { const b = brands.data.find((x) => x.name === rental.summary.brand); if (b) setValue('brandSlug', b.slug) } }, [rental, brands.data, getValues, setValue])

  const save = useMutation({
    mutationFn: async (v: Form) => (rental ? partnerApi.update(rental.summary.id, toBody(v)) : partnerApi.create(toBody(v))),
    onSuccess: (r) => { setRental(r); setFormError(null); toast.success(routeId ? 'Changes saved' : 'Saved as a draft. Now add photos and your RC.'); void qc.invalidateQueries({ queryKey: ['partner-rentals'] }); if (!routeId) navigate(`/partner/rentals/${r.summary.id}`, { replace: true }) },
    onError: (e) => setFormError(applyServerError(e, setError)),
  })
  const submit = useMutation({
    mutationFn: () => partnerApi.submit(rental!.summary.id),
    onSuccess: () => { toast.success('Submitted. Our team will verify your car.'); void qc.invalidateQueries({ queryKey: ['partner-rentals'] }); navigate('/partner') },
    onError: (e) => setFormError(errorMessage(e)),
  })

  if (routeId && existing.isPending) return <PageSpinner />
  if (routeId && existing.isError) return <Alert kind="error">{errorMessage(existing.error)}</Alert>

  const locked = rental?.status === 'PENDING_VERIFICATION'
  const e = errors

  return (
    <div className="max-w-3xl space-y-6">
      <Link to="/partner" className="inline-flex items-center gap-1.5 text-sm font-semibold text-accent hover:underline"><ArrowLeft className="h-4 w-4" aria-hidden />Dashboard</Link>
      <h1 className="text-3xl font-extrabold tracking-tight">{rental ? rental.summary.title : 'Add a car to rent'}</h1>
      {locked && <Alert kind="info">This listing is being verified and cannot be edited right now.</Alert>}
      {rental?.status === 'REJECTED' && rental.rejectReason && <Alert kind="warning"><strong>Needs changes:</strong> {rental.rejectReason}</Alert>}
      {formError && <Alert kind="error">{formError}</Alert>}

      <form onSubmit={handleSubmit((v) => { setFormError(null); save.mutate(v) })} noValidate className="space-y-6">
        <fieldset disabled={locked} className="space-y-6">
          <Section title="Vehicle">
            <div className="grid gap-4 sm:grid-cols-2">
              <Select label="Brand" error={e.brandSlug?.message} {...register('brandSlug', { onChange: () => { setValue('modelId', ''); setValue('variantId', '') } })}><option value="">Select brand</option>{brands.data?.map((b) => <option key={b.slug} value={b.slug}>{b.name}</option>)}</Select>
              <Select label="Model" disabled={!brandSlug} error={e.modelId?.message} {...register('modelId', { onChange: () => setValue('variantId', '') })}><option value="">Select model</option>{models.data?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}</Select>
              <Select label="Variant" disabled={!modelId} error={e.variantId?.message} {...register('variantId')}><option value="">Select variant</option>{variants.data?.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}</Select>
              <Input label="Registration number" placeholder="TS09AB1234" error={e.registrationNumber?.message} {...register('registrationNumber')} />
              <Input label="Manufacturing year" type="number" error={e.manufactureYear?.message} {...register('manufactureYear')} />
              <Input label="Kilometres driven" type="number" error={e.kmDriven?.message} {...register('kmDriven')} />
              <Input label="Colour (optional)" error={e.colour?.message} {...register('colour')} />
              <Select label="City" error={e.city?.message} {...register('city')}><option value="">Select city</option>{CITIES.map((c) => <option key={c}>{c}</option>)}</Select>
            </div>
          </Section>

          <Section title="Pricing and limits" hint="Renters see the full price, including GST and the platform fee, before they pay.">
            <div className="grid gap-4 sm:grid-cols-2">
              <Input label="Daily price (₹)" type="number" error={e.dailyPrice?.message} {...register('dailyPrice')} />
              <Input label="Hourly price (₹, optional)" type="number" hint="Used for trips under 24 hours when cheaper than a day" error={e.hourlyPrice?.message} {...register('hourlyPrice')} />
              <Input label="Security deposit (₹)" type="number" hint="Refundable. Held separately from the rental charge." error={e.securityDeposit?.message} {...register('securityDeposit')} />
              <Input label="Weekly discount (%)" type="number" hint="Applied from 7 days" error={e.weeklyDiscountPct?.message} {...register('weeklyDiscountPct')} />
              <Input label="Kilometres included per day" type="number" error={e.kmAllowancePerDay?.message} {...register('kmAllowancePerDay')} />
              <Input label="Charge per extra km (₹)" type="number" error={e.excessKmRate?.message} {...register('excessKmRate')} />
              <Input label="Minimum rental (hours)" type="number" error={e.minDurationHours?.message} {...register('minDurationHours')} />
              <Input label="Maximum rental (days)" type="number" error={e.maxDurationDays?.message} {...register('maxDurationDays')} />
              <Input label="Booking notice needed (hours)" type="number" error={e.minNoticeHours?.message} {...register('minNoticeHours')} />
              <Select label="How bookings are accepted" error={e.bookingMode?.message} {...register('bookingMode')}><option value="INSTANT">Instantly (renter pays right away)</option><option value="APPROVAL">I approve each request first</option></Select>
            </div>
          </Section>

          <Section title="Pickup and drop-off points" hint="Add at least one point where renters can collect the car.">
            <ul className="space-y-4">{fields.map((f, i) => (
              <li key={f.id} className="rounded-xl border border-slate-200 p-4"><div className="grid gap-3 sm:grid-cols-2">
                <Input label="Place name" error={e.locations?.[i]?.name?.message} {...register(`locations.${i}.name`)} /><Input label="Address" error={e.locations?.[i]?.address?.message} {...register(`locations.${i}.address`)} /></div>
                <div className="mt-3 flex flex-wrap items-center gap-5 text-sm"><label className="flex items-center gap-2"><input type="checkbox" className="rounded border-slate-300 text-accent" {...register(`locations.${i}.pickup`)} />Pickup</label>
                  <label className="flex items-center gap-2"><input type="checkbox" className="rounded border-slate-300 text-accent" {...register(`locations.${i}.dropoff`)} />Drop-off</label>
                  {fields.length > 1 && <button type="button" onClick={() => remove(i)} className="ml-auto text-red-600" aria-label={`Remove location ${i + 1}`}><Trash2 className="h-4 w-4" /></button>}</div></li>))}</ul>
            {typeof e.locations?.message === 'string' && <p role="alert" className="mt-2 text-sm text-red-600">{e.locations.message}</p>}
            {e.locations?.root?.message && <p role="alert" className="mt-2 text-sm text-red-600">{e.locations.root.message}</p>}
            <Button variant="secondary" size="sm" className="mt-4" onClick={() => append({ name: '', address: '', pickup: true, dropoff: true })}><Plus className="h-4 w-4" aria-hidden />Add a point</Button>
          </Section>

          <Section title="Details for renters">
            <div className="space-y-4">
              <Input label="Fuel policy" placeholder="Return with the same fuel level as at pickup" error={e.fuelPolicy?.message} {...register('fuelPolicy')} />
              <Input label="Insurance" placeholder="Comprehensive insurance included" error={e.insuranceInfo?.message} {...register('insuranceInfo')} />
              <div><label htmlFor="pi" className="mb-1.5 block text-sm font-medium">Pickup instructions</label><textarea id="pi" rows={3} className={area} {...register('pickupInstructions')} /></div>
              <div><label htmlFor="ds" className="mb-1.5 block text-sm font-medium">Description</label><textarea id="ds" rows={3} className={area} {...register('description')} /></div>
            </div>
          </Section>
        </fieldset>
        {!locked && <div className="flex gap-3"><Button type="submit" loading={save.isPending}>{rental ? 'Save changes' : 'Save and continue'}</Button></div>}
      </form>

      {rental && !locked && <Assets rental={rental} onChange={setRental} />}
      {rental && (rental.status === 'DRAFT' || rental.status === 'REJECTED') && (
        <Section title="Submit for verification" hint="We check the RC and photos before the car goes live. Renters cannot see it until then.">
          <Button onClick={() => submit.mutate()} loading={submit.isPending} disabled={rental.images.length < 3 || !rental.documents.some((d) => d.type === 'RC')}>Submit for verification</Button>
          {(rental.images.length < 3 || !rental.documents.some((d) => d.type === 'RC')) && <p className="mt-2 text-sm text-slate-500">Needs at least 3 photos and the RC.</p>}
        </Section>
      )}
    </div>
  )
}

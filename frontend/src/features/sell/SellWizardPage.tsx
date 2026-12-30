import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery } from '@tanstack/react-query'
import { Check } from 'lucide-react'
import { useEffect, useMemo, useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { useNavigate, useParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { PageSpinner } from '@/components/ui/Spinner'
import { Select } from '@/components/ui/Select'
import { listingsApi } from '@/features/listings/api'
import { engagementApi as _unused, sellApi } from '@/features/engagement/api'
import { PriceHintCard } from '@/features/insights/PriceHintCard'
import { applyServerError } from '@/hooks/useFormError'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { SellerListing } from '@/types/sell'
import { FUEL_LABEL, formatPrice, formatRupees, TRANSMISSION_LABEL } from '@/utils/format'
import { PhotoStep } from './PhotoStep'
import { fromListing, sellSchema, STEP_FIELDS, STEP_TITLES, toRequest, type SellForm, type SellFormInput } from './schema'

void _unused

const THIS_YEAR = new Date().getFullYear()
const YEARS = Array.from({ length: 30 }, (_, i) => THIS_YEAR - i)
const CITIES = ['Hyderabad', 'Bengaluru', 'Mumbai', 'Delhi', 'Pune', 'Chennai', 'Kolkata', 'Ahmedabad', 'Jaipur', 'Kochi', 'Chandigarh', 'Lucknow']
const textarea = 'block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm shadow-sm placeholder:text-slate-400 focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30'

function Stepper({ step, onJump, max }: { step: number; onJump: (i: number) => void; max: number }) {
  return (
    <ol className="flex gap-1 overflow-x-auto pb-2" aria-label="Progress">
      {STEP_TITLES.map((t, i) => {
        const done = i < step
        const reachable = i <= max
        return (
          <li key={t} className="min-w-0 flex-1">
            <button type="button" disabled={!reachable} onClick={() => onJump(i)} aria-current={i === step ? 'step' : undefined} className="group w-full text-left disabled:cursor-not-allowed">
              <div className={`h-1.5 rounded-full ${i === step ? 'bg-accent' : done ? 'bg-navy-900' : 'bg-slate-200'}`} />
              <div className="mt-2 flex items-center gap-1.5 text-xs font-semibold">
                <span className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[10px] ${i === step ? 'bg-accent text-white' : done ? 'bg-navy-900 text-white' : 'bg-slate-200 text-slate-600'}`}>{done ? <Check className="h-3 w-3" /> : i + 1}</span>
                <span className={`hidden truncate lg:inline ${i === step ? 'text-navy-900' : 'text-slate-500'}`}>{t}</span>
              </div>
            </button>
          </li>
        )
      })}
    </ol>
  )
}

export default function SellWizardPage() {
  const { id: routeId } = useParams()
  const navigate = useNavigate()
  const [step, setStep] = useState(0)
  const [maxStep, setMaxStep] = useState(0)
  const [listing, setListing] = useState<SellerListing | null>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const prefilled = useRef(false)

  const form = useForm<SellFormInput, unknown, SellForm>({
    resolver: zodResolver(sellSchema),
    mode: 'onTouched',
    defaultValues: { ownersCount: 1, accident: 'UNKNOWN', manufactureYear: undefined, registrationYear: undefined },
  })
  const { register, control, setValue, trigger, getValues, handleSubmit, setError, reset, formState: { errors } } = form
  const brandSlug = useWatch({ control, name: 'brandSlug' })
  const modelId = useWatch({ control, name: 'modelId' })
  const variantId = useWatch({ control, name: 'variantId' })
  const accident = useWatch({ control, name: 'accident' })

  const brands = useQuery({ queryKey: ['brands'], queryFn: listingsApi.brands, staleTime: 5 * 60_000 })
  const models = useQuery({ queryKey: ['models', brandSlug], queryFn: () => listingsApi.models(brandSlug!), enabled: !!brandSlug })
  const variants = useQuery({ queryKey: ['variants', modelId], queryFn: () => listingsApi.variants(modelId!), enabled: !!modelId })
  const variant = variants.data?.find((v) => v.id === variantId)

  const existing = useQuery({ queryKey: ['seller-listing', routeId], queryFn: () => sellApi.get(routeId!), enabled: !!routeId })

  // Prefill from a saved draft once, and resolve its model id after the brand's models load.
  useEffect(() => {
    if (existing.data && !prefilled.current) {
      prefilled.current = true
      setListing(existing.data)
      reset({ ...fromListing(existing.data), modelId: '' })
      setMaxStep(7)
    }
  }, [existing.data, reset])
  useEffect(() => {
    if (listing && models.data && !getValues('modelId')) {
      const m = models.data.find((x) => x.slug === listing.modelSlug)
      if (m) setValue('modelId', m.id)
    }
  }, [listing, models.data, getValues, setValue])

  const save = useMutation({
    mutationFn: async (v: SellForm) => (listing ? sellApi.update(listing.summary.id, toRequest(v)) : sellApi.create(toRequest(v))),
    onSuccess: (l) => {
      setListing(l)
      setFormError(null)
      if (!routeId) navigate(`/sell/${l.summary.id}/edit`, { replace: true })
    },
    onError: (e) => setFormError(applyServerError(e, setError)),
  })
  const submit = useMutation({
    mutationFn: () => sellApi.submit(listing!.summary.id),
    onSuccess: () => { toast.success('Submitted for review. We will let you know when it is live.'); navigate('/seller') },
    onError: (e) => setFormError(errorMessage(e)),
  })

  const go = (i: number) => { setFormError(null); setStep(i); setMaxStep((m) => Math.max(m, i)); window.scrollTo({ top: 0, behavior: 'smooth' }) }

  const next = async () => {
    const ok = await trigger(STEP_FIELDS[step])
    if (!ok) return
    // Step 5 is where a draft first exists on the server, so photos can be attached.
    if (step === 4 || (step === 6 && listing)) {
      const full = await trigger()
      if (!full) return
      await handleSubmit((v) => save.mutateAsync(v).then(() => go(step + 1)))()
      return
    }
    go(step + 1)
  }

  const review = useWatch({ control }) as SellFormInput
  const photoCount = listing?.images.length ?? 0
  const canSubmit = !!listing && photoCount >= 3

  // Hooks must run on every render, so this sits above the early returns below.
  const priceHint = useMemo(() => {
    const p = Number(review.askingPrice)
    return p >= 10_000 ? `${formatPrice(p)} (${formatRupees(p)})` : undefined
  }, [review.askingPrice])
  if (routeId && existing.isPending) return <PageSpinner label="Loading your draft" />
  if (routeId && existing.isError) return <div className="mx-auto max-w-2xl px-4 py-16"><Alert kind="error">{errorMessage(existing.error)}</Alert></div>


  return (
    <div className="mx-auto max-w-3xl px-4 py-10">
      <h1 className="text-3xl font-extrabold tracking-tight">{routeId ? 'Edit your listing' : 'Sell your car'}</h1>
      <p className="mt-1 text-slate-600">Step {step + 1} of {STEP_TITLES.length}: {STEP_TITLES[step]}</p>
      <div className="mt-6"><Stepper step={step} onJump={go} max={maxStep} /></div>

      <form onSubmit={(e) => e.preventDefault()} noValidate className="mt-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-card md:p-8">
        {formError && <div className="mb-5"><Alert kind="error">{formError}</Alert></div>}

        {step === 0 && (
          <div className="space-y-4">
            <h2 className="text-xl font-bold">What is the registration number?</h2>
            <Input label="Registration number" placeholder="TS09AB1234" autoCapitalize="characters" hint="Used to stop duplicate listings. It is never shown to buyers." error={errors.registrationNumber?.message} {...register('registrationNumber')} />
          </div>
        )}

        {step === 1 && (
          <div className="space-y-4">
            <h2 className="text-xl font-bold">Which car is it?</h2>
            <div className="grid gap-4 sm:grid-cols-2">
              <Select label="Brand" error={errors.brandSlug?.message} {...register('brandSlug', { onChange: () => { setValue('modelId', ''); setValue('variantId', '') } })}>
                <option value="">Select brand</option>{brands.data?.map((b) => <option key={b.slug} value={b.slug}>{b.name}</option>)}
              </Select>
              <Select label="Model" disabled={!brandSlug} error={errors.modelId?.message} {...register('modelId', { onChange: () => setValue('variantId', '') })}>
                <option value="">Select model</option>{models.data?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
              </Select>
              <Select label="Variant" disabled={!modelId} error={errors.variantId?.message} {...register('variantId')}>
                <option value="">Select variant</option>{variants.data?.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
              </Select>
              <Select label="Manufacturing year" error={errors.manufactureYear?.message} {...register('manufactureYear')}>
                <option value="">Select year</option>{YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
              </Select>
            </div>
            {variant && <p className="rounded-xl bg-slate-50 p-3 text-sm text-slate-600">{FUEL_LABEL[variant.fuel]} · {TRANSMISSION_LABEL[variant.transmission]}{variant.engineCc ? ` · ${variant.engineCc} cc` : ''} · {variant.seats} seats. Fuel and transmission come from the variant you chose.</p>}
          </div>
        )}

        {step === 2 && (
          <div className="space-y-4">
            <h2 className="text-xl font-bold">How has it been used?</h2>
            <div className="grid gap-4 sm:grid-cols-2">
              <Input label="Kilometres driven" type="number" inputMode="numeric" min={0} placeholder="45000" error={errors.kmDriven?.message} {...register('kmDriven')} />
              <Input label="Colour (optional)" placeholder="Pearl white" error={errors.colour?.message} {...register('colour')} />
            </div>
            <p className="text-sm text-slate-500">Use the odometer reading. Buyers compare mileage closely, so accuracy builds trust.</p>
          </div>
        )}

        {step === 3 && (
          <div className="space-y-5">
            <h2 className="text-xl font-bold">Ownership and papers</h2>
            <Alert kind="info">Whatever you enter here is shown to buyers as <strong>Seller-provided</strong>. AutoHive only shows <strong>Verified</strong> after checking documents.</Alert>
            <div className="grid gap-4 sm:grid-cols-2">
              <Select label="Previous owners" error={errors.ownersCount?.message} {...register('ownersCount')}>
                {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n === 1 ? '1 (first owner)' : n}</option>)}
              </Select>
              <Select label="Registration year" error={errors.registrationYear?.message} {...register('registrationYear')}>
                <option value="">Select year</option>{YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
              </Select>
              <Select label="Accident history" className="sm:col-span-2" error={errors.accident?.message} {...register('accident')}>
                <option value="UNKNOWN">I would rather not say</option><option value="NONE">No accident</option><option value="MINOR">Minor accident or repair</option><option value="MAJOR">Major accident</option>
              </Select>
              {(accident === 'MINOR' || accident === 'MAJOR') && <Input label="What happened?" className="sm:col-span-2" placeholder="Front bumper repainted after a minor scrape" error={errors.accidentNotes?.message} {...register('accidentNotes')} />}
              <Input label="Insurance (optional)" placeholder="Comprehensive, valid until March 2026" className="sm:col-span-2" error={errors.insurance?.message} {...register('insurance')} />
              <Input label="Pollution certificate (optional)" placeholder="Valid until August 2025" error={errors.puc?.message} {...register('puc')} />
              <Input label="Service history (optional)" placeholder="Serviced at authorised centre" error={errors.service?.message} {...register('service')} />
            </div>
          </div>
        )}

        {step === 4 && (
          <div className="space-y-4">
            <h2 className="text-xl font-bold">Price and location</h2>
            <PriceHintCard modelId={review.modelId || undefined} year={Number(review.manufactureYear) || undefined} onUse={(p) => setValue('askingPrice', p as never, { shouldDirty: true, shouldValidate: true })} />
            <div className="grid gap-4 sm:grid-cols-2">
              <Input label="Expected selling price (₹)" type="number" inputMode="numeric" min={10000} placeholder="650000" hint={priceHint} error={errors.askingPrice?.message} {...register('askingPrice')} />
              <Select label="City" error={errors.city?.message} {...register('city')}><option value="">Select city</option>{CITIES.map((c) => <option key={c}>{c}</option>)}</Select>
              <Input label="Locality (optional)" className="sm:col-span-2" placeholder="Gachibowli" error={errors.locality?.message} {...register('locality')} />
            </div>
            <p className="text-sm text-slate-500">Your draft is saved when you continue, so you can add photos and come back later.</p>
          </div>
        )}

        {step === 5 && (
          <div>
            <h2 className="mb-4 text-xl font-bold">Add photos</h2>
            {listing ? <PhotoStep listing={listing} onChange={setListing} /> : <Alert kind="info">Save the earlier steps first.</Alert>}
          </div>
        )}

        {step === 6 && (
          <div className="space-y-4">
            <h2 className="text-xl font-bold">Describe your car</h2>
            <div>
              <label htmlFor="desc" className="mb-1.5 block text-sm font-medium text-navy-800">Description (optional)</label>
              <textarea id="desc" rows={5} className={textarea} placeholder="Why you are selling, how it has been maintained, any extras included." {...register('description')} />
              {errors.description && <p role="alert" className="mt-1.5 text-sm text-red-600">{errors.description.message}</p>}
            </div>
            <div>
              <label htmlFor="cond" className="mb-1.5 block text-sm font-medium text-navy-800">Condition notes (optional)</label>
              <textarea id="cond" rows={3} className={textarea} placeholder="Tyres replaced last year. Small scratch on the rear bumper." {...register('conditionNotes')} />
              {errors.conditionNotes && <p role="alert" className="mt-1.5 text-sm text-red-600">{errors.conditionNotes.message}</p>}
            </div>
          </div>
        )}

        {step === 7 && (
          <div className="space-y-5">
            <h2 className="text-xl font-bold">Review and submit</h2>
            {listing && (
              <div className="overflow-hidden rounded-2xl border border-slate-200">
                {listing.images[0] && <img src={listing.images[0].thumbUrl} alt="Cover" className="aspect-[16/7] w-full object-cover" />}
                <div className="p-5">
                  <p className="text-lg font-bold">{listing.summary.title}</p>
                  <p className="mt-1 text-2xl font-extrabold">{formatPrice(listing.summary.price)}</p>
                  <p className="mt-1 text-sm text-slate-600">{listing.summary.city} · {listing.summary.km.toLocaleString('en-IN')} km · {photoCount} photos</p>
                </div>
              </div>
            )}
            {!canSubmit && <Alert kind="warning">{photoCount < 3 ? 'Add at least 3 photos before submitting.' : 'Save your details first.'}</Alert>}
            <p className="text-sm text-slate-600">Our team reviews every listing before buyers can see it. You can keep editing until you submit, and you will see the status on your seller dashboard.</p>
          </div>
        )}

        <div className="mt-8 flex items-center justify-between gap-3 border-t border-slate-100 pt-6">
          <Button variant="ghost" onClick={() => (step === 0 ? navigate(-1) : go(step - 1))}>{step === 0 ? 'Cancel' : 'Back'}</Button>
          {step < 7 ? (
            <Button onClick={next} loading={save.isPending}>{step === 4 && !listing ? 'Save and continue' : 'Continue'}</Button>
          ) : (
            <div className="flex gap-3">
              <Button variant="secondary" onClick={() => navigate('/seller')}>Save for later</Button>
              <Button onClick={() => submit.mutate()} loading={submit.isPending} disabled={!canSubmit}>Submit for review</Button>
            </div>
          )}
        </div>
      </form>
    </div>
  )
}

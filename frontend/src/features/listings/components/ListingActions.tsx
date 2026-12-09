import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { CalendarClock, GitCompareArrows, Heart, MessageSquare, PhoneCall } from 'lucide-react'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { Modal } from '@/components/ui/Modal'
import { engagementApi } from '@/features/engagement/api'
import { useFavourites } from '@/features/engagement/useFavourites'
import { applyServerError } from '@/hooks/useFormError'
import { MAX_COMPARE, useCompareStore } from '@/store/compareStore'
import { useAuthStore } from '@/store/authStore'
import { toast } from '@/store/toastStore'
import type { ListingDetail } from '@/types/listing'
import { formatPhone } from '@/utils/format'
import { ShareButton } from './ContactPanel'

type Dialog = 'enquiry' | 'callback' | 'drive' | null

const enquirySchema = z.object({ message: z.string().trim().min(5, 'Write a short message for the seller').max(1000) })
const driveSchema = z.object({
  preferredAt: z.string().min(1, 'Choose a date and time').refine((v) => new Date(v).getTime() > Date.now() + 2 * 3600_000, 'Choose a time at least 2 hours from now'),
  note: z.string().max(500).optional(),
})

function pad(n: number) { return String(n).padStart(2, '0') }
function localMin(hours: number) {
  const d = new Date(Date.now() + hours * 3600_000)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function EnquiryForm({ listingId, kind, onDone }: { listingId: string; kind: 'ENQUIRY' | 'CALLBACK'; onDone: () => void }) {
  const user = useAuthStore((s) => s.user)
  const [formError, setFormError] = useState<string | null>(null)
  const { register, handleSubmit, setError, formState: { errors } } = useForm<{ message: string }>({ resolver: zodResolver(kind === 'ENQUIRY' ? enquirySchema : z.object({ message: z.string().max(1000).optional() })) })
  const send = useMutation({
    mutationFn: (v: { message?: string }) => engagementApi.enquire(listingId, { kind, message: v.message?.trim() || undefined }),
    onSuccess: () => { toast.success(kind === 'ENQUIRY' ? 'Message sent to the seller' : 'Callback requested'); onDone() },
    onError: (e) => setFormError(applyServerError(e, setError)),
  })
  return (
    <form onSubmit={handleSubmit((v) => { setFormError(null); send.mutate(v) })} noValidate className="space-y-4">
      {formError && <Alert kind="error">{formError}</Alert>}
      <p className="text-sm text-slate-600">
        {kind === 'CALLBACK' ? 'The seller will call you back on ' : 'The seller will see your name and reply to your message. They can call you on '}
        <strong>{user ? formatPhone(user.phone) : 'your registered number'}</strong>.
      </p>
      <div>
        <label htmlFor="enq-msg" className="mb-1.5 block text-sm font-medium text-navy-800">{kind === 'CALLBACK' ? 'Message (optional)' : 'Message'}</label>
        <textarea id="enq-msg" rows={4} aria-invalid={!!errors.message} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm shadow-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" placeholder={kind === 'ENQUIRY' ? 'Is this car still available? Can I see the service records?' : 'Best time to call, anything you want to ask'} {...register('message')} />
        {errors.message && <p role="alert" className="mt-1.5 text-sm text-red-600">{errors.message.message}</p>}
      </div>
      <Button type="submit" loading={send.isPending} className="w-full">{kind === 'ENQUIRY' ? 'Send message' : 'Request callback'}</Button>
    </form>
  )
}

function DriveForm({ listingId, onDone }: { listingId: string; onDone: () => void }) {
  const [formError, setFormError] = useState<string | null>(null)
  const { register, handleSubmit, setError, formState: { errors } } = useForm<{ preferredAt: string; note?: string }>({ resolver: zodResolver(driveSchema) })
  const send = useMutation({
    mutationFn: (v: { preferredAt: string; note?: string }) => engagementApi.requestTestDrive(listingId, { preferredAt: new Date(v.preferredAt).toISOString(), note: v.note?.trim() || undefined }),
    onSuccess: () => { toast.success('Test drive requested. The seller will confirm.'); onDone() },
    onError: (e) => setFormError(applyServerError(e, setError)),
  })
  return (
    <form onSubmit={handleSubmit((v) => { setFormError(null); send.mutate(v) })} noValidate className="space-y-4">
      {formError && <Alert kind="error">{formError}</Alert>}
      <Input label="Preferred date and time" type="datetime-local" min={localMin(2)} error={errors.preferredAt?.message} {...register('preferredAt')} />
      <Input label="Note for the seller (optional)" placeholder="Evenings after 6 pm work best" error={errors.note?.message} {...register('note')} />
      <Button type="submit" loading={send.isPending} className="w-full">Request test drive</Button>
      <p className="text-xs text-slate-500">The seller confirms the slot. You can cancel from your activity page.</p>
    </form>
  )
}

/** Primary actions on the car detail page. */
export function ListingActions({ detail }: { detail: ListingDetail }) {
  const l = detail.summary
  const authed = useAuthStore((s) => s.status === 'authenticated')
  const myId = useAuthStore((s) => s.user?.id)
  const navigate = useNavigate()
  const location = useLocation()
  const [dialog, setDialog] = useState<Dialog>(null)
  const { isFavourite, toggle } = useFavourites()
  const compare = useCompareStore()
  const inCompare = compare.items.some((i) => i.id === l.id)
  const isOwn = myId !== undefined && l.seller.id === myId

  const gate = (d: Dialog) => {
    if (!authed) return navigate('/login', { state: { from: location.pathname } })
    setDialog(d)
  }
  const onCompare = () => {
    if (inCompare) return compare.remove(l.id)
    if (!compare.add({ id: l.id, title: `${l.brand} ${l.model}`, thumbUrl: l.cover?.thumbUrl ?? null })) toast.info(`You can compare up to ${MAX_COMPARE} cars.`)
  }

  return (
    <>
      {isOwn ? (
        <p className="rounded-xl bg-slate-50 p-3 text-sm text-slate-600">This is your listing. <Link to="/seller" className="font-semibold text-accent underline">Manage it</Link></p>
      ) : (
        <>
          <Button className="w-full" onClick={() => gate('enquiry')}><MessageSquare className="h-4 w-4" aria-hidden /> Contact seller</Button>
          <div className="grid grid-cols-2 gap-3">
            <Button variant="secondary" onClick={() => gate('callback')}><PhoneCall className="h-4 w-4" aria-hidden /> Callback</Button>
            <Button variant="secondary" onClick={() => gate('drive')}><CalendarClock className="h-4 w-4" aria-hidden /> Test drive</Button>
          </div>
        </>
      )}
      <div className="grid grid-cols-3 gap-3">
        <Button variant="secondary" onClick={() => toggle(l.id)} aria-pressed={isFavourite(l.id)} aria-label={isFavourite(l.id) ? 'Remove from wishlist' : 'Save to wishlist'}>
          <Heart className={`h-4 w-4 ${isFavourite(l.id) ? 'fill-red-500 text-red-500' : ''}`} aria-hidden /> Save
        </Button>
        <Button variant="secondary" onClick={onCompare} aria-pressed={inCompare}><GitCompareArrows className="h-4 w-4" aria-hidden /> {inCompare ? 'Added' : 'Compare'}</Button>
        <ShareButton title={l.title} />
      </div>

      <Modal open={dialog === 'enquiry'} onClose={() => setDialog(null)} title="Message the seller"><EnquiryForm listingId={l.id} kind="ENQUIRY" onDone={() => setDialog(null)} /></Modal>
      <Modal open={dialog === 'callback'} onClose={() => setDialog(null)} title="Request a callback"><EnquiryForm listingId={l.id} kind="CALLBACK" onDone={() => setDialog(null)} /></Modal>
      <Modal open={dialog === 'drive'} onClose={() => setDialog(null)} title="Schedule a test drive"><DriveForm listingId={l.id} onDone={() => setDialog(null)} /></Modal>
    </>
  )
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { PageSpinner } from '@/components/ui/Spinner'
import { ImageGallery } from '@/components/domain/ImageGallery'
import { adminListingsApi } from '@/features/engagement/api'
import { TrustProfile } from '@/features/listings/components/TrustProfile'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import { FUEL_LABEL, formatKm, formatPrice, ownersLabel, TRANSMISSION_LABEL } from '@/utils/format'

export default function AdminListingDetailPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const qc = useQueryClient()
  const q = useQuery({ queryKey: ['admin-listing', id], queryFn: () => adminListingsApi.detail(id) })
  const [reason, setReason] = useState('')
  const finish = (msg: string) => { toast.success(msg); void qc.invalidateQueries({ queryKey: ['admin-queue'] }); navigate('/admin/listings') }
  const approve = useMutation({ mutationFn: () => adminListingsApi.approve(id), onSuccess: () => finish('Listing approved and live'), onError: (e) => toast.error(errorMessage(e)) })
  const reject = useMutation({ mutationFn: () => adminListingsApi.reject(id, reason), onSuccess: () => finish('Listing rejected with feedback'), onError: (e) => toast.error(errorMessage(e)) })

  if (q.isPending) return <PageSpinner />
  if (q.isError) return <div className="mx-auto max-w-3xl px-4 py-16"><Alert kind="error">{errorMessage(q.error)}</Alert></div>
  const d = q.data
  const l = d.summary

  return (
    <div className="mx-auto max-w-6xl px-4 py-8">
      <Link to="/admin/listings" className="inline-flex items-center gap-1.5 text-sm font-semibold text-accent hover:underline"><ArrowLeft className="h-4 w-4" aria-hidden />Back to queue</Link>
      <h1 className="mt-3 text-3xl font-extrabold tracking-tight">{l.title}</h1>
      <p className="mt-1 text-slate-600">{formatPrice(l.price)} · {formatKm(l.km)} · {FUEL_LABEL[l.fuel]} · {TRANSMISSION_LABEL[l.transmission]} · {ownersLabel(l.owners)} · {l.city}</p>
      <div className="mt-6 grid gap-8 lg:grid-cols-[1fr_22rem]">
        <div className="min-w-0 space-y-6">
          <ImageGallery images={d.images} alt={l.title} />
          {d.description && <p className="leading-relaxed text-slate-700">{d.description}</p>}
          <TrustProfile detail={d} />
        </div>
        <aside className="space-y-4 lg:sticky lg:top-24 lg:self-start">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
            <h2 className="font-bold">Review checklist</h2>
            <ul className="mt-3 list-disc space-y-1.5 pl-5 text-sm text-slate-600">
              <li>At least 3 clear photos that match the described car</li>
              <li>Price is plausible for the model, year and kilometres</li>
              <li>No contact details in the description</li>
              <li>Seller-provided facts are not presented as verified</li>
            </ul>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
            <Button className="w-full" loading={approve.isPending} onClick={() => approve.mutate()}>Approve and publish</Button>
            <div className="my-4 border-t border-slate-100" />
            <label htmlFor="rej" className="mb-1.5 block text-sm font-medium">Rejection reason</label>
            <textarea id="rej" rows={3} value={reason} onChange={(e) => setReason(e.target.value)} className="block w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" placeholder="What should the seller fix?" />
            <Button variant="danger" className="mt-3 w-full" loading={reject.isPending} disabled={reason.trim().length < 5} onClick={() => reject.mutate()}>Reject with feedback</Button>
          </div>
        </aside>
      </div>
    </div>
  )
}

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { Modal } from '@/components/ui/Modal'
import { PageSpinner } from '@/components/ui/Spinner'
import { adminListingsApi } from '@/features/engagement/api'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { ListingSummary } from '@/types/listing'
import { formatKm, formatPrice, timeAgo } from '@/utils/format'

export default function AdminListingsPage() {
  const qc = useQueryClient()
  const q = useQuery({ queryKey: ['admin-queue'], queryFn: () => adminListingsApi.queue() })
  const [rejecting, setRejecting] = useState<ListingSummary | null>(null)
  const [reason, setReason] = useState('')

  const done = () => { void qc.invalidateQueries({ queryKey: ['admin-queue'] }) }
  const approve = useMutation({ mutationFn: adminListingsApi.approve, onSuccess: () => { toast.success('Listing approved and live'); done() }, onError: (e) => toast.error(errorMessage(e)) })
  const reject = useMutation({
    mutationFn: () => adminListingsApi.reject(rejecting!.id, reason),
    onSuccess: () => { toast.success('Listing rejected with feedback'); setRejecting(null); setReason(''); done() },
    onError: (e) => toast.error(errorMessage(e)),
  })

  return (
    <div className="mx-auto max-w-5xl px-4 py-10">
      <p className="text-sm font-bold uppercase tracking-widest text-accent">Admin</p>
      <h1 className="mt-1 text-3xl font-extrabold tracking-tight">Listing review queue</h1>
      <p className="mt-1 text-slate-600">Approve listings that are accurate and well photographed. A rejection needs a reason the seller can act on.</p>
      <div className="mt-8">
        {q.isPending && <PageSpinner />}
        {q.isError && <Alert kind="error">{errorMessage(q.error)}</Alert>}
        {q.data?.length === 0 && <EmptyState icon={ShieldCheck} title="Queue is clear">No listings are waiting for review.</EmptyState>}
        <ul className="space-y-4">
          {q.data?.map((l) => (
            <li key={l.id} className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-card sm:flex-row">
              <div className="h-32 w-full shrink-0 overflow-hidden rounded-xl bg-slate-200 sm:w-52">{l.cover && <img src={l.cover.thumbUrl} alt="" className="h-full w-full object-cover" />}</div>
              <div className="min-w-0 flex-1">
                <h2 className="text-lg font-bold">{l.title}</h2>
                <p className="text-sm text-slate-600">{formatPrice(l.price)} · {formatKm(l.km)} · {l.city} · submitted {timeAgo(l.publishedAt)}</p>
                <p className="mt-1 text-sm text-slate-500">Seller: {l.seller.name} ({l.seller.type === 'DEALER' ? 'dealer' : 'individual'})</p>
                <div className="mt-3 flex flex-wrap gap-2">
                  <Link to={`/admin/listings/${l.id}`}><Button size="sm" variant="secondary">Review details</Button></Link>
                  <Button size="sm" loading={approve.isPending && approve.variables === l.id} onClick={() => approve.mutate(l.id)}>Approve</Button>
                  <Button size="sm" variant="danger" onClick={() => setRejecting(l)}>Reject</Button>
                </div>
              </div>
            </li>
          ))}
        </ul>
      </div>
      <Modal open={!!rejecting} onClose={() => setRejecting(null)} title="Reject listing">
        <form onSubmit={(e) => { e.preventDefault(); if (reason.trim().length >= 5) reject.mutate() }} className="space-y-4">
          <p className="text-sm text-slate-600">{rejecting?.title}</p>
          <div>
            <label htmlFor="reason" className="mb-1.5 block text-sm font-medium">Reason for the seller (min. 5 characters)</label>
            <textarea id="reason" rows={4} value={reason} onChange={(e) => setReason(e.target.value)} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" placeholder="Photos are too dark to judge the condition." />
          </div>
          <Button type="submit" variant="danger" className="w-full" loading={reject.isPending} disabled={reason.trim().length < 5}>Reject with feedback</Button>
        </form>
      </Modal>
    </div>
  )
}

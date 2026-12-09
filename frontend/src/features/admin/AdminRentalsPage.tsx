import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { FileText, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { Modal } from '@/components/ui/Modal'
import { PageSpinner } from '@/components/ui/Spinner'
import { adminRentalsApi } from '@/features/rentals/api'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { RentalSummary } from '@/types/rental'
import { formatRupees } from '@/utils/format'

function Card({ r, onReject }: { r: RentalSummary; onReject: (r: RentalSummary) => void }) {
  const qc = useQueryClient()
  const detail = useQuery({ queryKey: ['admin-rental', r.id], queryFn: () => adminRentalsApi.detail(r.id) })
  const refresh = () => void qc.invalidateQueries({ queryKey: ['admin-rental-queue'] })
  const approve = useMutation({ mutationFn: () => adminRentalsApi.approve(r.id), onSuccess: () => { toast.success('Rental approved and live'); refresh() }, onError: (e) => toast.error(errorMessage(e)) })
  const openDoc = useMutation({ mutationFn: (docId: string) => adminRentalsApi.documentUrl(r.id, docId), onSuccess: (d) => window.open(d.url, '_blank', 'noopener,noreferrer'), onError: (e) => toast.error(errorMessage(e)) })
  const d = detail.data
  return (
    <li className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
      <div className="flex flex-col gap-4 sm:flex-row">
        <div className="h-32 w-full shrink-0 overflow-hidden rounded-xl bg-slate-200 sm:w-52">{(d?.images[0] ?? r.cover) && <img src={(d?.images[0] ?? r.cover)!.thumbUrl} alt="" className="h-full w-full object-cover" />}</div>
        <div className="min-w-0 flex-1">
          <h2 className="text-lg font-bold">{r.title}</h2>
          <p className="text-sm text-slate-600">{r.partner.name} · {r.city} · {formatRupees(r.dailyPrice)}/day · deposit {formatRupees(r.securityDeposit)}</p>
          {d && <p className="mt-1 text-sm text-slate-500">Registration {d.registrationNumber} · {d.images.length} photos · {d.locations.length} pickup point(s)</p>}
          <div className="mt-3"><p className="text-sm font-semibold">Ownership documents</p>
            {d?.documents.length ? <ul className="mt-1 flex flex-wrap gap-2">{d.documents.map((doc) => <li key={doc.id}><Button size="sm" variant="secondary" onClick={() => openDoc.mutate(doc.id)}><FileText className="h-3.5 w-3.5" aria-hidden />{doc.type}</Button></li>)}</ul> : <p className="text-sm text-red-600">No documents uploaded.</p>}
            <p className="mt-1 text-xs text-slate-500">Opening a document creates a short-lived link and is recorded in the audit log.</p></div>
          <div className="mt-4 flex gap-2"><Button size="sm" loading={approve.isPending} onClick={() => approve.mutate()}>Approve</Button><Button size="sm" variant="danger" onClick={() => onReject(r)}>Reject</Button></div>
        </div>
      </div>
    </li>
  )
}

export default function AdminRentalsPage() {
  const qc = useQueryClient()
  const q = useQuery({ queryKey: ['admin-rental-queue'], queryFn: adminRentalsApi.queue })
  const [rejecting, setRejecting] = useState<RentalSummary | null>(null)
  const [reason, setReason] = useState('')
  const reject = useMutation({
    mutationFn: () => adminRentalsApi.reject(rejecting!.id, reason),
    onSuccess: () => { toast.success('Rejected with feedback'); setRejecting(null); setReason(''); void qc.invalidateQueries({ queryKey: ['admin-rental-queue'] }) },
    onError: (e) => toast.error(errorMessage(e)),
  })
  return (
    <div className="mx-auto max-w-5xl px-4 py-10">
      <p className="text-sm font-bold uppercase tracking-widest text-accent">Admin</p>
      <h1 className="mt-1 text-3xl font-extrabold tracking-tight">Rental verification queue</h1>
      <p className="mt-1 text-slate-600">Check the registration certificate and photos match the car before approving.</p>
      <div className="mt-8">
        {q.isPending && <PageSpinner />}
        {q.isError && <Alert kind="error">{errorMessage(q.error)}</Alert>}
        {q.data?.length === 0 && <EmptyState icon={ShieldCheck} title="Queue is clear">No rental listings are waiting for verification.</EmptyState>}
        <ul className="space-y-4">{q.data?.map((r) => <Card key={r.id} r={r} onReject={setRejecting} />)}</ul>
      </div>
      <Modal open={!!rejecting} onClose={() => setRejecting(null)} title="Reject rental listing">
        <form onSubmit={(e) => { e.preventDefault(); if (reason.trim().length >= 5) reject.mutate() }} className="space-y-4">
          <label htmlFor="rr" className="block text-sm font-medium">Reason for the host (min. 5 characters)</label>
          <textarea id="rr" rows={4} value={reason} onChange={(e) => setReason(e.target.value)} className="block w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30" />
          <Button type="submit" variant="danger" className="w-full" loading={reject.isPending} disabled={reason.trim().length < 5}>Reject with feedback</Button>
        </form>
      </Modal>
    </div>
  )
}

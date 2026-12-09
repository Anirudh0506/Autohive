import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarClock, MessageSquare } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { EmptyState } from '@/components/ui/EmptyState'
import { PageSpinner } from '@/components/ui/Spinner'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { TestDriveStatus } from '@/types/sell'
import { formatDate, timeAgo } from '@/utils/format'
import { engagementApi } from '../api'

export const DRIVE_STYLE: Record<TestDriveStatus, string> = {
  REQUESTED: 'bg-amber-50 text-amber-800', ACCEPTED: 'bg-emerald-50 text-emerald-700', DECLINED: 'bg-red-50 text-red-700',
  COMPLETED: 'bg-slate-100 text-slate-700', CANCELLED: 'bg-slate-100 text-slate-500',
}

export function StatusPill({ text, cls }: { text: string; cls: string }) {
  return <span className={`rounded-full px-2.5 py-1 text-xs font-bold ${cls}`}>{text}</span>
}

export default function ActivityPage() {
  const [tab, setTab] = useState<'enquiries' | 'drives'>('enquiries')
  const qc = useQueryClient()
  const enq = useQuery({ queryKey: ['my-enquiries'], queryFn: engagementApi.myEnquiries })
  const drives = useQuery({ queryKey: ['my-drives'], queryFn: engagementApi.myTestDrives })
  const cancel = useMutation({
    mutationFn: engagementApi.cancelTestDrive,
    onSuccess: () => { toast.success('Test drive cancelled'); void qc.invalidateQueries({ queryKey: ['my-drives'] }) },
    onError: (e) => toast.error(errorMessage(e)),
  })

  return (
    <div>
      <h1 className="text-3xl font-extrabold tracking-tight">My enquiries</h1>
      <p className="mt-1 text-slate-600">Messages, callback requests and test drives you have sent to sellers.</p>
      <div role="tablist" className="mt-6 inline-flex rounded-xl bg-slate-100 p-1 text-sm font-semibold">
        {(['enquiries', 'drives'] as const).map((t) => (
          <button key={t} role="tab" aria-selected={tab === t} onClick={() => setTab(t)} className={`rounded-lg px-4 py-2 ${tab === t ? 'bg-white shadow-sm' : 'text-slate-600'}`}>
            {t === 'enquiries' ? `Messages (${enq.data?.length ?? 0})` : `Test drives (${drives.data?.length ?? 0})`}
          </button>
        ))}
      </div>

      <div className="mt-6 space-y-4">
        {tab === 'enquiries' && (
          <>
            {enq.isPending && <PageSpinner />}
            {enq.isError && <Alert kind="error">{errorMessage(enq.error)}</Alert>}
            {enq.data?.length === 0 && <EmptyState icon={MessageSquare} title="No messages yet" action={<Link to="/buy"><Button>Find a car</Button></Link>}>Use "Contact seller" on a car you like.</EmptyState>}
            {enq.data?.map((e) => (
              <article key={e.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
                <div className="flex items-start justify-between gap-3">
                  <Link to={`/cars/${e.listing.id}`} className="font-bold hover:underline">{e.listing.title}</Link>
                  <StatusPill text={e.status === 'RESPONDED' ? 'Seller replied' : e.kind === 'CALLBACK' ? 'Callback requested' : 'Sent'} cls={e.status === 'RESPONDED' ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-600'} />
                </div>
                <p className="mt-0.5 text-xs text-slate-500">{timeAgo(e.createdAt)}</p>
                {e.message && <p className="mt-3 rounded-xl bg-slate-50 p-3 text-sm">{e.message}</p>}
                {e.reply && <p className="mt-2 rounded-xl bg-accent/5 p-3 text-sm"><strong className="text-accent-600">Seller: </strong>{e.reply}</p>}
              </article>
            ))}
          </>
        )}
        {tab === 'drives' && (
          <>
            {drives.isPending && <PageSpinner />}
            {drives.isError && <Alert kind="error">{errorMessage(drives.error)}</Alert>}
            {drives.data?.length === 0 && <EmptyState icon={CalendarClock} title="No test drives yet" action={<Link to="/buy"><Button>Find a car</Button></Link>}>Request a test drive from any car page.</EmptyState>}
            {drives.data?.map((t) => (
              <article key={t.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-card">
                <div className="flex items-start justify-between gap-3">
                  <Link to={`/cars/${t.listing.id}`} className="font-bold hover:underline">{t.listing.title}</Link>
                  <StatusPill text={t.status[0] + t.status.slice(1).toLowerCase()} cls={DRIVE_STYLE[t.status]} />
                </div>
                <p className="mt-1 flex items-center gap-1.5 text-sm text-slate-600"><CalendarClock className="h-4 w-4" aria-hidden />{formatDate(t.preferredAt, true)}</p>
                {t.sellerNote && <p className="mt-2 text-sm text-slate-600">Seller note: {t.sellerNote}</p>}
                {(t.status === 'REQUESTED' || t.status === 'ACCEPTED') && (
                  <Button variant="secondary" size="sm" className="mt-3" loading={cancel.isPending && cancel.variables === t.id} onClick={() => cancel.mutate(t.id)}>Cancel request</Button>
                )}
              </article>
            ))}
          </>
        )}
      </div>
    </div>
  )
}

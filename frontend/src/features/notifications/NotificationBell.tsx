import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Bell } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { notificationsApi } from './api'
function ago(iso: string): string {
  const m = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 60000))
  if (m < 1) return 'just now'
  if (m < 60) return `${m} min ago`
  if (m < 1440) return `${Math.round(m / 60)} h ago`
  return `${Math.round(m / 1440)} d ago`
}
export function NotificationBell() {
  const qc = useQueryClient()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  const count = useQuery({ queryKey: ['notif-count'], queryFn: notificationsApi.unread, refetchInterval: 30_000, refetchIntervalInBackground: false })
  const inbox = useQuery({ queryKey: ['notif-inbox'], queryFn: notificationsApi.inbox, enabled: open })
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['notif-count'] }); void qc.invalidateQueries({ queryKey: ['notif-inbox'] }) }
  const readOne = useMutation({ mutationFn: notificationsApi.read, onSuccess: refresh })
  const readAll = useMutation({ mutationFn: notificationsApi.readAll, onSuccess: refresh })
  useEffect(() => {
    if (!open) return
    const onDoc = (e: MouseEvent) => { if (box.current && !box.current.contains(e.target as Node)) setOpen(false) }
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') setOpen(false) }
    document.addEventListener('mousedown', onDoc)
    document.addEventListener('keydown', onKey)
    return () => { document.removeEventListener('mousedown', onDoc); document.removeEventListener('keydown', onKey) }
  }, [open])
  const unread = count.data?.unread ?? 0
  return (
    <div className="relative" ref={box}>
      <button type="button" onClick={() => setOpen((o) => !o)} aria-haspopup="true" aria-expanded={open} aria-label={unread > 0 ? `Notifications, ${unread} unread` : 'Notifications'} className="relative rounded-xl p-2 hover:bg-slate-100">
        <Bell className="h-5 w-5" aria-hidden />
        {unread > 0 && <span className="absolute right-0.5 top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-red-600 px-1 text-[10px] font-bold text-white">{unread > 9 ? '9+' : unread}</span>}
      </button>
      {open && (
        <div role="dialog" aria-label="Notifications" className="absolute right-0 z-50 mt-2 w-96 max-w-[90vw] overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-xl">
          <div className="flex items-center justify-between border-b border-slate-100 px-4 py-3">
            <p className="font-bold">Notifications</p>
            <button type="button" disabled={unread === 0} onClick={() => readAll.mutate()} className="text-sm font-semibold text-accent disabled:text-slate-400">Mark all read</button>
          </div>
          <ul className="max-h-96 divide-y divide-slate-100 overflow-y-auto">
            {inbox.isPending && <li className="px-4 py-6 text-center text-sm text-slate-500">Loading</li>}
            {inbox.data?.items.length === 0 && <li className="px-4 py-8 text-center text-sm text-slate-500">Nothing yet. Booking updates and reviews show up here.</li>}
            {inbox.data?.items.map((n) => (
              <li key={n.id}>
                <button type="button" onClick={() => { if (!n.read) readOne.mutate(n.id); setOpen(false); if (n.link) navigate(n.link) }} className={`block w-full px-4 py-3 text-left hover:bg-slate-50 ${n.read ? '' : 'bg-blue-50/50'}`}>
                  <span className="flex items-start justify-between gap-3"><span className={`text-sm ${n.read ? 'font-medium' : 'font-bold'}`}>{n.title}</span><span className="shrink-0 text-xs text-slate-500">{ago(n.createdAt)}</span></span>
                  <span className="mt-0.5 block text-sm text-slate-600">{n.body}</span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}

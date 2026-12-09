import { AnimatePresence, motion } from 'framer-motion'
import { X } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { MAX_COMPARE, useCompareStore } from '@/store/compareStore'

/** Floating tray listing the cars picked for comparison. Hidden on the compare page itself. */
export function CompareTray() {
  const { items, remove, clear } = useCompareStore()
  const { pathname } = useLocation()
  if (pathname.startsWith('/compare')) return null
  return (
    <AnimatePresence>
      {items.length > 0 && (
        <motion.aside initial={{ y: 80, opacity: 0 }} animate={{ y: 0, opacity: 1 }} exit={{ y: 80, opacity: 0 }} aria-label="Cars selected for comparison"
          className="fixed inset-x-3 bottom-3 z-40 mx-auto flex max-w-2xl items-center gap-3 rounded-2xl bg-navy-900 p-3 text-white shadow-2xl sm:bottom-5">
          <ul className="flex flex-1 gap-2 overflow-x-auto">
            {items.map((i) => (
              <li key={i.id} className="relative shrink-0">
                {i.thumbUrl ? <img src={i.thumbUrl} alt={i.title} className="h-12 w-16 rounded-lg object-cover" /> : <div className="h-12 w-16 rounded-lg bg-white/10" />}
                <button type="button" onClick={() => remove(i.id)} aria-label={`Remove ${i.title}`} className="absolute -right-1.5 -top-1.5 rounded-full bg-white p-0.5 text-navy-900"><X className="h-3 w-3" /></button>
              </li>
            ))}
            {Array.from({ length: MAX_COMPARE - items.length }, (_, i) => <li key={`e${i}`} aria-hidden className="h-12 w-16 shrink-0 rounded-lg border border-dashed border-white/30" />)}
          </ul>
          <button type="button" onClick={clear} className="text-xs text-slate-300 underline">Clear</button>
          {items.length >= 2 ? (
            <Link to={`/compare?ids=${items.map((i) => i.id).join(',')}`} className="rounded-xl bg-accent px-4 py-2.5 text-sm font-bold hover:bg-accent-600">Compare ({items.length})</Link>
          ) : (
            <span className="text-xs text-slate-300">Pick 1 more</span>
          )}
        </motion.aside>
      )}
    </AnimatePresence>
  )
}

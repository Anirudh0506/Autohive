import { ChevronLeft, ChevronRight } from 'lucide-react'

export function Pagination({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (page: number) => void }) {
  if (totalPages <= 1) return null
  const pages = windowed(page, totalPages)
  const btn = 'inline-flex h-10 min-w-10 items-center justify-center rounded-xl px-3 text-sm font-semibold transition-colors'
  return (
    <nav aria-label="Pagination" className="mt-8 flex flex-wrap items-center justify-center gap-1.5">
      <button type="button" aria-label="Previous page" disabled={page === 0} onClick={() => onChange(page - 1)} className={`${btn} border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-40`}>
        <ChevronLeft className="h-4 w-4" />
      </button>
      {pages.map((p, i) =>
        p === null ? (
          <span key={`gap${i}`} className="px-1 text-slate-400" aria-hidden>…</span>
        ) : (
          <button key={p} type="button" aria-current={p === page ? 'page' : undefined} onClick={() => onChange(p)} className={`${btn} ${p === page ? 'bg-navy-900 text-white' : 'border border-slate-300 bg-white hover:bg-slate-50'}`}>
            {p + 1}
          </button>
        ),
      )}
      <button type="button" aria-label="Next page" disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)} className={`${btn} border border-slate-300 bg-white hover:bg-slate-50 disabled:opacity-40`}>
        <ChevronRight className="h-4 w-4" />
      </button>
    </nav>
  )
}

/** 0-based page numbers with gaps shown as null. */
export function windowed(page: number, total: number): (number | null)[] {
  if (total <= 7) return Array.from({ length: total }, (_, i) => i)
  const set = new Set([0, total - 1, page - 1, page, page + 1].filter((p) => p >= 0 && p < total))
  const sorted = [...set].sort((a, b) => a - b)
  const out: (number | null)[] = []
  sorted.forEach((p, i) => {
    if (i > 0 && p - sorted[i - 1] > 1) out.push(null)
    out.push(p)
  })
  return out
}

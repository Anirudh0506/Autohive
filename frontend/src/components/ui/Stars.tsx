import { Star } from 'lucide-react'
import { useState } from 'react'
/** Read-only rating. `value` may be fractional (an average); it is rounded to the nearest half for display. */
export function Stars({ value, className = 'h-4 w-4' }: { value: number; className?: string }) {
  const rounded = Math.round(value * 2) / 2
  return (
    <span className="inline-flex items-center gap-0.5" role="img" aria-label={`${value.toFixed(1)} out of 5 stars`}>
      {[1, 2, 3, 4, 5].map((i) => (
        <span key={i} className="relative inline-block">
          <Star className={`${className} text-slate-300`} aria-hidden />
          {rounded >= i - 0.5 && (
            <span className="absolute inset-0 overflow-hidden" style={{ width: rounded >= i ? '100%' : '50%' }}>
              <Star className={`${className} fill-amber-400 text-amber-400`} aria-hidden />
            </span>
          )}
        </span>
      ))}
    </span>
  )
}
/** Accessible 1 to 5 picker (radio group, so it works with keyboard and screen readers). */
export function StarInput({ value, onChange, label }: { value: number; onChange: (v: number) => void; label: string }) {
  const [hover, setHover] = useState(0)
  const shown = hover || value
  return (
    <div role="radiogroup" aria-label={label} className="inline-flex gap-1" onMouseLeave={() => setHover(0)}>
      {[1, 2, 3, 4, 5].map((i) => (
        <button key={i} type="button" role="radio" aria-checked={value === i} aria-label={`${i} star${i > 1 ? 's' : ''}`} onClick={() => onChange(i)} onMouseEnter={() => setHover(i)} className="rounded p-0.5 focus-visible:outline focus-visible:outline-2 focus-visible:outline-accent">
          <Star className={`h-7 w-7 transition-colors ${i <= shown ? 'fill-amber-400 text-amber-400' : 'text-slate-300'}`} aria-hidden />
        </button>
      ))}
    </div>
  )
}

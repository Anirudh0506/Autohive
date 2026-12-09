import { X } from 'lucide-react'
import type { ButtonHTMLAttributes, ReactNode } from 'react'

/** Toggle chip used for multi-select filters. */
export function ToggleChip({ active, children, ...rest }: { active: boolean; children: ReactNode } & ButtonHTMLAttributes<HTMLButtonElement>) {
  return (
    <button
      type="button"
      aria-pressed={active}
      className={`rounded-full border px-3.5 py-1.5 text-sm font-medium transition-colors ${active ? 'border-navy-900 bg-navy-900 text-white' : 'border-slate-300 bg-white text-navy-800 hover:border-slate-400'}`}
      {...rest}
    >
      {children}
    </button>
  )
}

export function RemovableChip({ children, onRemove }: { children: ReactNode; onRemove: () => void }) {
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full bg-accent/10 py-1 pl-3 pr-1.5 text-sm font-medium text-accent-600">
      {children}
      <button type="button" onClick={onRemove} aria-label={`Remove filter ${typeof children === 'string' ? children : ''}`} className="rounded-full p-0.5 hover:bg-accent/20">
        <X className="h-3.5 w-3.5" />
      </button>
    </span>
  )
}

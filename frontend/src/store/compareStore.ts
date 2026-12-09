import { create } from 'zustand'

export const MAX_COMPARE = 3
const KEY = 'autohive.compare'

export interface CompareItem { id: string; title: string; thumbUrl: string | null }

function load(): CompareItem[] {
  try {
    const raw = typeof localStorage !== 'undefined' ? localStorage.getItem(KEY) : null
    const parsed = raw ? (JSON.parse(raw) as CompareItem[]) : []
    return Array.isArray(parsed) ? parsed.slice(0, MAX_COMPARE) : []
  } catch {
    return []
  }
}

function save(items: CompareItem[]) {
  try {
    localStorage.setItem(KEY, JSON.stringify(items))
  } catch {
    /* storage unavailable: the selection simply will not survive a reload */
  }
}

interface CompareState {
  items: CompareItem[]
  /** Returns false when the list is already full. */
  add: (item: CompareItem) => boolean
  remove: (id: string) => void
  clear: () => void
  has: (id: string) => boolean
}

/** Comparison picks are not sensitive, so they are kept in localStorage (public listing ids and titles only). */
export const useCompareStore = create<CompareState>((set, get) => ({
  items: load(),
  add: (item) => {
    const cur = get().items
    if (cur.some((i) => i.id === item.id)) return true
    if (cur.length >= MAX_COMPARE) return false
    const next = [...cur, item]
    save(next)
    set({ items: next })
    return true
  },
  remove: (id) => {
    const next = get().items.filter((i) => i.id !== id)
    save(next)
    set({ items: next })
  },
  clear: () => {
    save([])
    set({ items: [] })
  },
  has: (id) => get().items.some((i) => i.id === id),
}))

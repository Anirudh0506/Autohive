import { AnimatePresence, motion } from 'framer-motion'
import { ChevronLeft, ChevronRight, Expand, X } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import type { ImageDto } from '@/types/listing'
import { PhotoCredit } from './PhotoCredit'

/** Main photo + thumbnails + full-screen viewer with keyboard navigation. */
export function ImageGallery({ images, alt }: { images: ImageDto[]; alt: string }) {
  const [index, setIndex] = useState(0)
  const [open, setOpen] = useState(false)
  const count = images.length
  const go = useCallback((d: number) => setIndex((i) => (i + d + count) % count), [count])

  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false)
      if (e.key === 'ArrowRight') go(1)
      if (e.key === 'ArrowLeft') go(-1)
    }
    document.addEventListener('keydown', onKey)
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = ''
    }
  }, [open, go])

  if (count === 0) {
    return <div className="flex aspect-[16/10] items-center justify-center rounded-2xl bg-slate-200 text-slate-500">No photos yet</div>
  }
  const current = images[index]

  return (
    <div>
      <div className="group relative overflow-hidden rounded-2xl bg-slate-200">
        <button type="button" onClick={() => setOpen(true)} className="block aspect-[16/10] w-full" aria-label="Open photo viewer">
          <img src={current.url} alt={`${alt}, photo ${index + 1} of ${count}`} className="h-full w-full object-cover" fetchPriority="high" />
        </button>
        <span className="pointer-events-none absolute right-3 top-3 flex items-center gap-1.5 rounded-full bg-black/55 px-3 py-1.5 text-xs font-semibold text-white opacity-0 backdrop-blur transition group-hover:opacity-100">
          <Expand className="h-3.5 w-3.5" aria-hidden /> View larger
        </span>
        {count > 1 && (
          <>
            <button type="button" aria-label="Previous photo" onClick={() => go(-1)} className="absolute left-3 top-1/2 -translate-y-1/2 rounded-full bg-white/90 p-2.5 shadow transition hover:bg-white">
              <ChevronLeft className="h-5 w-5" />
            </button>
            <button type="button" aria-label="Next photo" onClick={() => go(1)} className="absolute right-3 top-1/2 -translate-y-1/2 rounded-full bg-white/90 p-2.5 shadow transition hover:bg-white">
              <ChevronRight className="h-5 w-5" />
            </button>
            <span className="absolute bottom-3 right-3 rounded-full bg-black/55 px-3 py-1 text-xs font-semibold text-white backdrop-blur">{index + 1} / {count}</span>
          </>
        )}
      </div>
      {count > 1 && (
        <ul className="mt-3 flex gap-2.5 overflow-x-auto pb-1" aria-label="Photo thumbnails">
          {images.map((im, i) => (
            <li key={im.id} className="shrink-0">
              <button type="button" onClick={() => setIndex(i)} aria-label={`Show photo ${i + 1}`} aria-current={i === index} className={`block h-16 w-24 overflow-hidden rounded-xl ring-2 transition ${i === index ? 'ring-accent' : 'ring-transparent opacity-70 hover:opacity-100'}`}>
                <img src={im.thumbUrl} alt="" loading="lazy" className="h-full w-full object-cover" />
              </button>
            </li>
          ))}
        </ul>
      )}
      <PhotoCredit image={current} className="mt-2" />

      <AnimatePresence>
        {open && (
          <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} role="dialog" aria-modal="true" aria-label="Photo viewer" className="fixed inset-0 z-50 flex flex-col bg-black/95">
            <div className="flex items-center justify-between p-4 text-white">
              <span className="text-sm">{index + 1} / {count}</span>
              <button type="button" onClick={() => setOpen(false)} aria-label="Close viewer" className="rounded-full p-2 hover:bg-white/10"><X className="h-6 w-6" /></button>
            </div>
            <div className="relative flex min-h-0 flex-1 items-center justify-center px-4">
              <img src={current.url} alt={`${alt}, photo ${index + 1}`} className="max-h-full max-w-full rounded-lg object-contain" />
              {count > 1 && (
                <>
                  <button type="button" aria-label="Previous photo" onClick={() => go(-1)} className="absolute left-4 rounded-full bg-white/15 p-3 text-white hover:bg-white/25"><ChevronLeft className="h-6 w-6" /></button>
                  <button type="button" aria-label="Next photo" onClick={() => go(1)} className="absolute right-4 rounded-full bg-white/15 p-3 text-white hover:bg-white/25"><ChevronRight className="h-6 w-6" /></button>
                </>
              )}
            </div>
            <div className="p-4 text-center text-white/70 [&_a]:underline [&_p]:text-white/70"><PhotoCredit image={current} /></div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}

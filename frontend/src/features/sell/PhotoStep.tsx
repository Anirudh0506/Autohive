import { useMutation } from '@tanstack/react-query'
import { ArrowLeft, ArrowRight, ImagePlus, Star, Trash2 } from 'lucide-react'
import { useRef, useState } from 'react'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import type { SellerListing } from '@/types/sell'
import { sellApi } from '../engagement/api'

const TYPES = ['image/jpeg', 'image/png', 'image/webp']
const MAX = 8 * 1024 * 1024

export function PhotoStep({ listing, onChange }: { listing: SellerListing; onChange: (l: SellerListing) => void }) {
  const input = useRef<HTMLInputElement>(null)
  const [kind, setKind] = useState<'EXTERIOR' | 'INTERIOR'>('EXTERIOR')
  const [progress, setProgress] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const imgs = listing.images

  const upload = useMutation({
    mutationFn: (files: File[]) => sellApi.uploadPhotos(listing.summary.id, files, kind, setProgress),
    onSuccess: (l) => { onChange(l); toast.success('Photos added') },
    onError: (e) => setError(errorMessage(e)),
    onSettled: () => setProgress(null),
  })
  const remove = useMutation({ mutationFn: (id: string) => sellApi.deletePhoto(listing.summary.id, id), onSuccess: onChange, onError: (e) => setError(errorMessage(e)) })
  const reorder = useMutation({ mutationFn: (ids: string[]) => sellApi.reorderPhotos(listing.summary.id, ids), onSuccess: onChange, onError: (e) => setError(errorMessage(e)) })

  const pick = (list: FileList | null) => {
    setError(null)
    if (!list || list.length === 0) return
    const files = Array.from(list)
    if (imgs.length + files.length > 12) return setError('A listing can have at most 12 photos.')
    const bad = files.find((f) => !TYPES.includes(f.type) || f.size > MAX)
    if (bad) return setError(`"${bad.name}" must be a JPEG, PNG or WebP image up to 8 MB.`)
    upload.mutate(files)
    if (input.current) input.current.value = ''
  }

  const move = (i: number, d: number) => {
    const ids = imgs.map((x) => x.id)
    const j = i + d
    if (j < 0 || j >= ids.length) return
    ;[ids[i], ids[j]] = [ids[j], ids[i]]
    reorder.mutate(ids)
  }

  return (
    <div>
      <p className="text-sm text-slate-600">Add at least 3 clear photos, including at least one exterior shot. The first photo is the cover. Photos are checked before your listing goes live.</p>
      {error && <div className="mt-4"><Alert kind="error">{error}</Alert></div>}

      <div className="mt-5 flex flex-wrap items-center gap-3">
        <fieldset className="inline-flex rounded-xl bg-slate-100 p-1 text-sm font-semibold">
          <legend className="sr-only">Photo type for the next upload</legend>
          {(['EXTERIOR', 'INTERIOR'] as const).map((k) => (
            <label key={k} className={`cursor-pointer rounded-lg px-4 py-2 ${kind === k ? 'bg-white shadow-sm' : 'text-slate-600'}`}>
              <input type="radio" name="kind" value={k} checked={kind === k} onChange={() => setKind(k)} className="sr-only" />{k === 'EXTERIOR' ? 'Exterior' : 'Interior'}
            </label>
          ))}
        </fieldset>
        <input ref={input} type="file" multiple accept={TYPES.join(',')} className="sr-only" aria-label="Choose photos to upload" onChange={(e) => pick(e.target.files)} />
        <Button onClick={() => input.current?.click()} loading={upload.isPending} disabled={imgs.length >= 12}><ImagePlus className="h-4 w-4" aria-hidden /> {imgs.length ? 'Add more photos' : 'Choose photos'}</Button>
        <span className="text-sm text-slate-500">{imgs.length} / 12</span>
      </div>
      {progress !== null && (
        <div className="mt-3 h-2 overflow-hidden rounded-full bg-slate-200" role="progressbar" aria-valuenow={Math.round(progress * 100)} aria-valuemin={0} aria-valuemax={100} aria-label="Upload progress">
          <div className="h-full bg-accent transition-all" style={{ width: `${progress * 100}%` }} />
        </div>
      )}

      {imgs.length === 0 ? (
        <button type="button" onClick={() => input.current?.click()} className="mt-5 flex w-full flex-col items-center rounded-2xl border-2 border-dashed border-slate-300 bg-slate-50 py-14 text-slate-500 hover:border-accent hover:text-accent">
          <ImagePlus className="h-9 w-9" aria-hidden /><span className="mt-3 font-semibold">Click to add photos</span><span className="text-sm">JPEG, PNG or WebP, up to 8 MB each</span>
        </button>
      ) : (
        <ul className="mt-5 grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4">
          {imgs.map((im, i) => (
            <li key={im.id} className="group relative overflow-hidden rounded-xl border border-slate-200 bg-white">
              <img src={im.thumbUrl} alt={`Photo ${i + 1}`} className="aspect-[4/3] w-full object-cover" />
              {i === 0 && <span className="absolute left-2 top-2 inline-flex items-center gap-1 rounded-full bg-warm px-2 py-0.5 text-xs font-bold text-white"><Star className="h-3 w-3" aria-hidden />Cover</span>}
              <span className="absolute bottom-10 left-2 rounded bg-black/55 px-1.5 py-0.5 text-[10px] font-semibold uppercase text-white">{im.kind.toLowerCase()}</span>
              <div className="flex items-center justify-between p-1.5">
                <div className="flex gap-0.5">
                  <button type="button" onClick={() => move(i, -1)} disabled={i === 0 || reorder.isPending} aria-label={`Move photo ${i + 1} earlier`} className="rounded p-1.5 hover:bg-slate-100 disabled:opacity-30"><ArrowLeft className="h-4 w-4" /></button>
                  <button type="button" onClick={() => move(i, 1)} disabled={i === imgs.length - 1 || reorder.isPending} aria-label={`Move photo ${i + 1} later`} className="rounded p-1.5 hover:bg-slate-100 disabled:opacity-30"><ArrowRight className="h-4 w-4" /></button>
                </div>
                <button type="button" onClick={() => remove.mutate(im.id)} aria-label={`Delete photo ${i + 1}`} className="rounded p-1.5 text-red-600 hover:bg-red-50"><Trash2 className="h-4 w-4" /></button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

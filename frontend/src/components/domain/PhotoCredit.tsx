import type { ImageDto } from '@/types/listing'

/** Shows the photographer and licence, plus an honest note when the photo is representative of the model only. */
export function PhotoCredit({ image, className = '' }: { image: ImageDto | null | undefined; className?: string }) {
  if (!image) return null
  const a = image.attribution
  return (
    <p className={`text-xs text-slate-500 ${className}`}>
      {image.representative && <span className="font-medium text-slate-600">Representative photo of this model, not the exact car. </span>}
      {a?.author && (
        <>
          Photo:{' '}
          {a.sourceUrl ? (
            <a href={a.sourceUrl} target="_blank" rel="noopener noreferrer" className="underline hover:text-slate-700">{a.author}</a>
          ) : (
            a.author
          )}
          {a.license && (
            <>
              {', '}
              {a.licenseUrl ? <a href={a.licenseUrl} target="_blank" rel="noopener noreferrer" className="underline hover:text-slate-700">{a.license}</a> : a.license}
            </>
          )}
        </>
      )}
    </p>
  )
}

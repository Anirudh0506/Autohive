import { useMutation } from '@tanstack/react-query'
import { Camera, ClipboardCheck, Handshake, ShieldCheck } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/Button'
import { useAuth } from '@/features/authentication/useAuth'
import { profileApi } from '@/features/profile/api'
import { errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { toast } from '@/store/toastStore'

const STEPS = [
  { Icon: ClipboardCheck, t: 'Tell us about the car', p: 'Registration, variant, kilometres, ownership and price. Takes about five minutes.' },
  { Icon: Camera, t: 'Add clear photos', p: 'At least three, including the exterior. Reorder them and choose the cover.' },
  { Icon: ShieldCheck, t: 'We review it', p: 'Every listing is checked before it goes live, so buyers see quality listings only.' },
  { Icon: Handshake, t: 'Talk to buyers', p: 'Enquiries, callback requests and test-drive slots arrive in your dashboard.' },
]

export default function SellLandingPage() {
  const { isAuthenticated, user } = useAuth()
  const navigate = useNavigate()
  const isSeller = !!user && (user.roles.includes('SELLER') || user.roles.includes('DEALER'))

  const enable = useMutation({
    mutationFn: profileApi.becomeSeller,
    onSuccess: async (u) => {
      useAuthStore.getState().setUser(u)
      // The access token carries roles, so refresh it before calling seller APIs.
      const { refreshSession } = await import('@/services/apiClient')
      await refreshSession()
      toast.success('Seller tools enabled')
      navigate('/sell/new')
    },
    onError: (e) => toast.error(errorMessage(e)),
  })

  const cta = !isAuthenticated ? (
    <Link to="/register" state={{ from: '/sell' }}><Button className="h-12 px-8 text-base">Create an account to start</Button></Link>
  ) : isSeller ? (
    <div className="flex flex-wrap gap-3"><Link to="/sell/new"><Button className="h-12 px-8 text-base">List your car</Button></Link><Link to="/seller"><Button variant="secondary" className="h-12 px-8 text-base">Seller dashboard</Button></Link></div>
  ) : (
    <Button className="h-12 px-8 text-base" loading={enable.isPending} onClick={() => enable.mutate()}>Enable seller tools and start</Button>
  )

  return (
    <>
      <section className="bg-navy-900 text-white">
        <div className="mx-auto max-w-7xl px-4 py-20">
          <p className="text-sm font-bold uppercase tracking-[0.2em] text-blue-300">Sell</p>
          <h1 className="mt-4 max-w-3xl text-4xl font-extrabold leading-tight tracking-tight md:text-5xl">Sell your car to buyers who can see exactly what they are getting.</h1>
          <p className="mt-5 max-w-2xl text-lg text-slate-300">Free to list. You set the price. Details you provide are shown to buyers as seller-provided, and we never invent a clean history.</p>
          <div className="mt-8">{cta}</div>
        </div>
      </section>
      <section className="mx-auto max-w-7xl px-4 py-16">
        <h2 className="text-2xl font-extrabold tracking-tight md:text-3xl">How selling works</h2>
        <ol className="mt-8 grid gap-5 md:grid-cols-2 lg:grid-cols-4">
          {STEPS.map(({ Icon, t, p }, i) => (
            <li key={t} className="rounded-2xl border border-slate-200 bg-white p-6 shadow-card">
              <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-accent/10 text-accent"><Icon className="h-5 w-5" aria-hidden /></span>
              <p className="mt-4 text-xs font-bold uppercase tracking-wide text-slate-400">Step {i + 1}</p>
              <h3 className="mt-1 text-lg font-bold">{t}</h3><p className="mt-1.5 text-sm text-slate-600">{p}</p>
            </li>
          ))}
        </ol>
        <p className="mt-8 text-sm text-slate-500">Buying and selling happen between you and the buyer. AutoHive does not take payment for the vehicle in this version.</p>
      </section>
    </>
  )
}

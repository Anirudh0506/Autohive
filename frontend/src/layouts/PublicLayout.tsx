import { LogOut, Menu, User as UserIcon, X } from 'lucide-react'
import { useState } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/Button'
import { useAuth } from '@/features/authentication/useAuth'
import { NotificationBell } from '@/features/notifications/NotificationBell'
import { CompareTray } from '@/features/listings/components/CompareTray'

const NAV = [
  { to: '/buy', label: 'Buy' },
  { to: '/sell', label: 'Sell' },
  { to: '/rent', label: 'Rent' },
]

function Logo() {
  return (
    <Link to="/" className="flex items-center gap-2 text-lg font-extrabold tracking-tight" aria-label="AutoHive home">
      <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-navy-900">
        <svg viewBox="0 0 32 32" className="h-5 w-5" aria-hidden><path d="M8 22 16 8l8 14h-4l-4-7-4 7z" fill="#3b82f6" /></svg>
      </span>
      AutoHive
    </Link>
  )
}

export default function PublicLayout() {
  const { status, user, isAuthenticated, logout } = useAuth()
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()

  const signOut = async () => {
    setOpen(false)
    await logout()
    navigate('/')
  }

  const link = ({ isActive }: { isActive: boolean }) =>
    `rounded-lg px-3 py-2 text-sm font-semibold transition-colors ${isActive ? 'bg-navy-900 text-white' : 'text-navy-800 hover:bg-slate-100'}`

  return (
    <div className="flex min-h-screen flex-col">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-white focus:px-4 focus:py-2">
        Skip to content
      </a>
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/90 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4">
          <div className="flex items-center gap-8">
            <Logo />
            <nav aria-label="Primary" className="hidden items-center gap-1 md:flex">
              {NAV.map((n) => (
                <NavLink key={n.to} to={n.to} className={link}>{n.label}</NavLink>
              ))}
            </nav>
          </div>
          <div className="hidden items-center gap-3 md:flex">
            {status === 'loading' ? null : isAuthenticated && user ? (
              <>
                <NotificationBell />
                <Link to="/account" className="flex items-center gap-2 rounded-xl px-3 py-2 text-sm font-semibold hover:bg-slate-100">
                  <UserIcon className="h-4 w-4" aria-hidden /> {user.fullName.split(' ')[0]}
                </Link>
                <Button variant="secondary" size="sm" onClick={signOut}><LogOut className="h-4 w-4" aria-hidden /> Sign out</Button>
              </>
            ) : (
              <>
                <Link to="/login" className="px-3 py-2 text-sm font-semibold hover:underline">Sign in</Link>
                <Link to="/register"><Button size="sm">Get started</Button></Link>
              </>
            )}
          </div>
          <button type="button" className="rounded-lg p-2 md:hidden" aria-label={open ? 'Close menu' : 'Open menu'} aria-expanded={open} onClick={() => setOpen((o) => !o)}>
            {open ? <X className="h-6 w-6" /> : <Menu className="h-6 w-6" />}
          </button>
        </div>
        {open && (
          <div className="border-t border-slate-200 bg-white px-4 py-3 md:hidden">
            <nav aria-label="Mobile" className="flex flex-col gap-1">
              {NAV.map((n) => (
                <NavLink key={n.to} to={n.to} className={link} onClick={() => setOpen(false)}>{n.label}</NavLink>
              ))}
              {isAuthenticated ? (
                <>
                  <NavLink to="/account" className={link} onClick={() => setOpen(false)}>My account</NavLink>
                  <button type="button" onClick={signOut} className="rounded-lg px-3 py-2 text-left text-sm font-semibold text-red-600 hover:bg-red-50">Sign out</button>
                </>
              ) : (
                <>
                  <NavLink to="/login" className={link} onClick={() => setOpen(false)}>Sign in</NavLink>
                  <NavLink to="/register" className={link} onClick={() => setOpen(false)}>Get started</NavLink>
                </>
              )}
            </nav>
          </div>
        )}
      </header>
      <main id="main" className="flex-1">
        <Outlet />
      </main>
      <CompareTray />
      <footer className="border-t border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-6 text-sm text-slate-600">
          <p>© {new Date().getFullYear()} AutoHive. Development build.</p>
          <nav aria-label="Legal" className="flex gap-5">
            <Link to="/terms" className="hover:underline">Terms</Link>
            <Link to="/privacy" className="hover:underline">Privacy</Link>
            <Link to="/support" className="hover:underline">Support</Link>
            <Link to="/credits" className="hover:underline">Photo credits</Link>
          </nav>
        </div>
      </footer>
    </div>
  )
}

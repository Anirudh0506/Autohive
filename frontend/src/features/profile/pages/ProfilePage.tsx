import { useQuery } from '@tanstack/react-query'
import { useEffect } from 'react'
import { Alert } from '@/components/ui/Alert'
import { Card } from '@/components/ui/Card'
import { PageSpinner } from '@/components/ui/Spinner'
import { errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { formatPhone } from '@/utils/format'
import { profileApi } from '../api'
import { AvatarUploader, CapabilitiesSection, DangerSection, PersonalDetailsForm, SecuritySection, VerificationSection } from '../components'

export default function ProfilePage() {
  const user = useAuthStore((s) => s.user)
  const me = useQuery({ queryKey: ['me'], queryFn: profileApi.me, staleTime: 30_000 })

  // Keep the store (used by the header) in sync with the latest server copy.
  useEffect(() => {
    if (me.data) useAuthStore.getState().setUser(me.data)
  }, [me.data])

  if (!user) return <PageSpinner />

  return (
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-10">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Your account</h1>
        <p className="mt-1 text-slate-600">Manage your profile, verification and security.</p>
      </div>
      {me.isError && <Alert kind="error">{errorMessage(me.error)} Showing the last known details.</Alert>}
      <Card>
        <div className="flex flex-wrap items-center justify-between gap-4">
          <AvatarUploader user={user} />
          <div className="text-sm text-slate-600">
            <p className="font-semibold text-navy-900">{user.fullName}</p>
            <p>{user.email}</p>
            <p>{formatPhone(user.phone)}</p>
            <p className="mt-1 text-xs uppercase tracking-wide text-slate-500">{user.roles.join(' · ').replaceAll("_", " ")}</p>
          </div>
        </div>
      </Card>
      <VerificationSection user={user} />
      <PersonalDetailsForm key={user.id + (me.dataUpdatedAt ?? '')} user={user} />
      <CapabilitiesSection user={user} />
      <SecuritySection />
      <DangerSection />
    </div>
  )
}

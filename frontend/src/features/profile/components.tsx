import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { BadgeCheck, Camera, ShieldAlert } from 'lucide-react'
import { useRef, useState, type ReactNode } from 'react'
import { useForm } from 'react-hook-form'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { Input } from '@/components/ui/Input'
import { applyServerError } from '@/hooks/useFormError'
import { useAuth } from '@/features/authentication/useAuth'
import { authApi } from '@/features/authentication/api'
import { errorMessage } from '@/services/errors'
import { useAuthStore } from '@/store/authStore'
import { toast } from '@/store/toastStore'
import type { ApprovalStatus, User } from '@/types/api'
import { otpSchema } from '@/utils/validation'
import { MAX_PHOTO_BYTES, PHOTO_TYPES, profileApi } from './api'
import { businessSchema, changePasswordSchema, profileSchema, type BusinessForm, type ProfileForm } from './schemas'

const setUser = (u: User) => useAuthStore.getState().setUser(u)

export function Section({ title, description, children }: { title: string; description?: string; children: ReactNode }) {
  return (
    <Card>
      <h2 className="text-lg font-semibold">{title}</h2>
      {description && <p className="mt-1 text-sm text-slate-600">{description}</p>}
      <div className="mt-5">{children}</div>
    </Card>
  )
}

export function AvatarUploader({ user }: { user: User }) {
  const input = useRef<HTMLInputElement>(null)
  const [error, setError] = useState<string | null>(null)
  const upload = useMutation({ mutationFn: profileApi.uploadPhoto, onSuccess: (u) => { setUser(u); toast.success('Profile photo updated') } })

  const onFile = (file: File | undefined) => {
    setError(null)
    if (!file) return
    if (!PHOTO_TYPES.includes(file.type)) return setError('Use a JPEG, PNG or WebP image.')
    if (file.size > MAX_PHOTO_BYTES) return setError('Image must be 5 MB or smaller.')
    upload.mutate(file)
  }

  return (
    <div className="flex items-center gap-5">
      <div className="relative h-20 w-20 shrink-0 overflow-hidden rounded-full bg-navy-800 text-2xl font-bold text-white">
        {user.photoUrl ? (
          <img src={user.photoUrl} alt={`${user.fullName} profile`} className="h-full w-full object-cover" />
        ) : (
          <span className="flex h-full w-full items-center justify-center" aria-hidden>{user.fullName.charAt(0).toUpperCase()}</span>
        )}
      </div>
      <div>
        <input ref={input} type="file" accept={PHOTO_TYPES.join(',')} className="sr-only" aria-label="Upload profile photo" onChange={(e) => onFile(e.target.files?.[0])} />
        <Button variant="secondary" size="sm" loading={upload.isPending} onClick={() => input.current?.click()}>
          <Camera className="h-4 w-4" aria-hidden /> Change photo
        </Button>
        <p className="mt-1.5 text-xs text-slate-500">JPEG, PNG or WebP, up to 5 MB.</p>
        {(error || upload.error) && <p role="alert" className="mt-1 text-sm text-red-600">{error ?? errorMessage(upload.error)}</p>}
      </div>
    </div>
  )
}

function StatusRow({ label, value, verified, action }: { label: string; value: string; verified: boolean; action?: ReactNode }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 py-3">
      <div>
        <p className="text-sm font-medium">{label}</p>
        <p className="text-sm text-slate-600">{value}</p>
      </div>
      {verified ? (
        <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700">
          <BadgeCheck className="h-4 w-4" aria-hidden /> Verified
        </span>
      ) : (
        <div className="flex items-center gap-3">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-50 px-3 py-1 text-xs font-semibold text-amber-800">
            <ShieldAlert className="h-4 w-4" aria-hidden /> Not verified
          </span>
          {action}
        </div>
      )}
    </div>
  )
}

export function VerificationSection({ user }: { user: User }) {
  const [otpSent, setOtpSent] = useState(false)
  const [otp, setOtp] = useState('')
  const [otpError, setOtpError] = useState<string | null>(null)

  const resend = useMutation({ mutationFn: authApi.resendVerification, onSuccess: () => toast.success('Verification email sent') , onError: (e) => toast.error(errorMessage(e)) })
  const sendOtp = useMutation({ mutationFn: authApi.requestPhoneOtp, onSuccess: () => { setOtpSent(true); toast.info('A code has been sent to your mobile number') }, onError: (e) => toast.error(errorMessage(e)) })
  const verifyOtp = useMutation({
    mutationFn: authApi.verifyPhoneOtp,
    onSuccess: () => { setUser({ ...user, phoneVerified: true }); setOtpSent(false); setOtp(''); toast.success('Mobile number verified') },
    onError: (e) => setOtpError(errorMessage(e)),
  })

  const submitOtp = () => {
    const parsed = otpSchema.safeParse(otp)
    if (!parsed.success) return setOtpError(parsed.error.issues[0].message)
    setOtpError(null)
    verifyOtp.mutate(parsed.data)
  }

  return (
    <Section title="Verification" description="Verified contact details build trust with buyers, sellers and rental partners.">
      <div className="divide-y divide-slate-100">
        <StatusRow
          label="Email"
          value={user.email}
          verified={user.emailVerified}
          action={<Button size="sm" variant="secondary" loading={resend.isPending} onClick={() => resend.mutate()}>Resend link</Button>}
        />
        <div>
          <StatusRow
            label="Mobile"
            value={user.phone}
            verified={user.phoneVerified}
            action={!otpSent && <Button size="sm" variant="secondary" loading={sendOtp.isPending} onClick={() => sendOtp.mutate()}>Send code</Button>}
          />
          {!user.phoneVerified && otpSent && (
            <div className="flex items-end gap-3 pb-3">
              <Input label="6-digit code" inputMode="numeric" maxLength={6} value={otp} onChange={(e) => setOtp(e.target.value)} error={otpError ?? undefined} className="w-44" />
              <Button size="sm" loading={verifyOtp.isPending} onClick={submitOtp}>Verify</Button>
            </div>
          )}
        </div>
      </div>
    </Section>
  )
}

export function PersonalDetailsForm({ user }: { user: User }) {
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isDirty },
  } = useForm<ProfileForm>({
    resolver: zodResolver(profileSchema),
    defaultValues: { fullName: user.fullName, city: user.city ?? '', dateOfBirth: '' },
  })
  const save = useMutation({
    mutationFn: (v: ProfileForm) => profileApi.update({ fullName: v.fullName, city: v.city || undefined, dateOfBirth: v.dateOfBirth || undefined }),
    onSuccess: (u) => { setUser(u); toast.success('Profile saved') },
    onError: (e) => setFormError(applyServerError(e, setError)),
  })
  return (
    <Section title="Personal details">
      <form onSubmit={handleSubmit((v) => { setFormError(null); save.mutate(v) })} noValidate className="grid gap-4 sm:grid-cols-2">
        {formError && <div className="sm:col-span-2"><Alert kind="error">{formError}</Alert></div>}
        <Input label="Full name" error={errors.fullName?.message} className="sm:col-span-2" {...register('fullName')} />
        <Input label="City" error={errors.city?.message} {...register('city')} />
        <Input label="Date of birth" type="date" error={errors.dateOfBirth?.message} {...register('dateOfBirth')} />
        <div className="sm:col-span-2">
          <Button type="submit" loading={save.isPending} disabled={!isDirty}>Save changes</Button>
        </div>
      </form>
    </Section>
  )
}

const STATUS_TEXT: Record<ApprovalStatus, string> = {
  NONE: '',
  PENDING: 'Application under review',
  VERIFIED: 'Approved',
  REJECTED: 'Application rejected. You can apply again.',
}

function BusinessApplication({ title, description, status, onSubmit, pending }: { title: string; description: string; status: ApprovalStatus; onSubmit: (v: BusinessForm) => void; pending: boolean }) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<BusinessForm>({ resolver: zodResolver(businessSchema) })

  if (status === 'PENDING' || status === 'VERIFIED') {
    return (
      <div className="rounded-xl border border-slate-200 p-4">
        <p className="font-medium">{title}</p>
        <p className={`mt-1 text-sm ${status === 'VERIFIED' ? 'text-emerald-700' : 'text-amber-800'}`}>{STATUS_TEXT[status]}</p>
      </div>
    )
  }
  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-3 rounded-xl border border-slate-200 p-4">
      <div>
        <p className="font-medium">{title}</p>
        <p className="text-sm text-slate-600">{description}</p>
        {status === 'REJECTED' && <p className="mt-1 text-sm text-red-600">{STATUS_TEXT.REJECTED}</p>}
      </div>
      <Input label="Business name" error={errors.businessName?.message} {...register('businessName')} />
      <Input label="GSTIN (optional)" error={errors.gstin?.message} {...register('gstin')} />
      <Button type="submit" size="sm" loading={pending}>Submit application</Button>
    </form>
  )
}

export function CapabilitiesSection({ user }: { user: User }) {
  const isSeller = user.roles.includes('SELLER')
  const becomeSeller = useMutation({ mutationFn: profileApi.becomeSeller, onSuccess: (u) => { setUser(u); toast.success('Seller tools enabled') }, onError: (e) => toast.error(errorMessage(e)) })
  const dealer = useMutation({ mutationFn: profileApi.applyDealer, onSuccess: (u) => { setUser(u); toast.success('Dealer application submitted') }, onError: (e) => toast.error(errorMessage(e)) })
  const partner = useMutation({ mutationFn: profileApi.applyPartner, onSuccess: (u) => { setUser(u); toast.success('Rental partner application submitted') }, onError: (e) => toast.error(errorMessage(e)) })
  const clean = (v: BusinessForm) => ({ businessName: v.businessName, gstin: v.gstin || undefined })

  return (
    <Section title="Selling and renting" description="Use one account for every part of AutoHive.">
      <div className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-4">
          <div>
            <p className="font-medium">Individual seller</p>
            <p className="text-sm text-slate-600">List your own car for sale.</p>
          </div>
          {isSeller ? <span className="text-sm font-semibold text-emerald-700">Enabled</span> : <Button size="sm" loading={becomeSeller.isPending} onClick={() => becomeSeller.mutate()}>Enable seller tools</Button>}
        </div>
        <BusinessApplication title="Dealer" description="List dealership inventory. Reviewed by our team." status={user.dealerStatus} pending={dealer.isPending} onSubmit={(v) => dealer.mutate(clean(v))} />
        <BusinessApplication title="Rental partner" description="Rent out vehicles. Reviewed by our team." status={user.partnerStatus} pending={partner.isPending} onSubmit={(v) => partner.mutate(clean(v))} />
      </div>
    </Section>
  )
}

export function SecuritySection() {
  const [formError, setFormError] = useState<string | null>(null)
  const { logout } = useAuth()
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<{ currentPassword: string; newPassword: string; confirmPassword: string }>({ resolver: zodResolver(changePasswordSchema) })
  const change = useMutation({
    mutationFn: (v: { currentPassword: string; newPassword: string }) => profileApi.changePassword(v),
    onSuccess: async () => { toast.success('Password changed. Please sign in again.'); reset(); await logout() },
    onError: (e) => setFormError(applyServerError(e, setError)),
  })
  return (
    <Section title="Password" description="Changing your password signs you out on all devices.">
      <form onSubmit={handleSubmit(({ currentPassword, newPassword }) => { setFormError(null); change.mutate({ currentPassword, newPassword }) })} noValidate className="max-w-md space-y-4">
        {formError && <Alert kind="error">{formError}</Alert>}
        <Input label="Current password" type="password" autoComplete="current-password" error={errors.currentPassword?.message} {...register('currentPassword')} />
        <Input label="New password" type="password" autoComplete="new-password" error={errors.newPassword?.message} {...register('newPassword')} />
        <Input label="Confirm new password" type="password" autoComplete="new-password" error={errors.confirmPassword?.message} {...register('confirmPassword')} />
        <Button type="submit" loading={change.isPending}>Change password</Button>
      </form>
    </Section>
  )
}

export function DangerSection() {
  const [open, setOpen] = useState(false)
  const [password, setPassword] = useState('')
  const { logout } = useAuth()
  const deactivate = useMutation({
    mutationFn: () => profileApi.deactivate(password),
    onSuccess: async () => { toast.info('Your account has been deactivated.'); await logout() },
  })
  return (
    <Card className="border-red-200">
      <h2 className="text-lg font-semibold text-red-700">Deactivate account</h2>
      <p className="mt-1 text-sm text-slate-600">Your listings will be hidden and you will be signed out. Accounts with active bookings cannot be deactivated.</p>
      {!open ? (
        <Button variant="danger" className="mt-4" onClick={() => setOpen(true)}>Deactivate my account</Button>
      ) : (
        <form className="mt-4 max-w-md space-y-3" onSubmit={(e) => { e.preventDefault(); deactivate.mutate() }}>
          {deactivate.error && <Alert kind="error">{errorMessage(deactivate.error)}</Alert>}
          <Input label="Confirm with your password" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
          <div className="flex gap-3">
            <Button type="submit" variant="danger" loading={deactivate.isPending} disabled={!password}>Confirm deactivation</Button>
            <Button variant="ghost" onClick={() => { setOpen(false); setPassword('') }}>Cancel</Button>
          </div>
        </form>
      )}
    </Card>
  )
}

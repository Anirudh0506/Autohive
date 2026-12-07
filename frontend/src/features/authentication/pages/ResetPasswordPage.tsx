import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { errorMessage } from '@/services/errors'
import { toast } from '@/store/toastStore'
import { authApi } from '../api'
import { AuthLayout } from '../AuthLayout'
import { resetSchema } from '../schemas'

export default function ResetPasswordPage() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const navigate = useNavigate()
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<{ newPassword: string; confirmPassword: string }>({ resolver: zodResolver(resetSchema) })

  const reset = useMutation({
    mutationFn: (v: { newPassword: string }) => authApi.resetPassword(token ?? '', v.newPassword),
    onSuccess: () => {
      toast.success('Password updated. Please sign in.')
      navigate('/login', { replace: true })
    },
  })

  if (!token) {
    return (
      <AuthLayout title="Choose a new password">
        <Alert kind="error">This reset link is incomplete.</Alert>
        <Link to="/forgot-password" className="mt-4 block text-sm font-semibold text-accent hover:underline">
          Request a new link
        </Link>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout title="Choose a new password" subtitle="Signing in on other devices will end.">
      <form onSubmit={handleSubmit((v) => reset.mutate(v))} noValidate className="space-y-4">
        {reset.error && <Alert kind="error">{errorMessage(reset.error)}</Alert>}
        <Input label="New password" type="password" autoComplete="new-password" error={errors.newPassword?.message} {...register('newPassword')} />
        <Input label="Confirm new password" type="password" autoComplete="new-password" error={errors.confirmPassword?.message} {...register('confirmPassword')} />
        <Button type="submit" loading={reset.isPending} className="w-full">
          Update password
        </Button>
      </form>
    </AuthLayout>
  )
}

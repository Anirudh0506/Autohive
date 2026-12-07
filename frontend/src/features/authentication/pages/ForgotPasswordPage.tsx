import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { Alert } from '@/components/ui/Alert'
import { Button } from '@/components/ui/Button'
import { Input } from '@/components/ui/Input'
import { errorMessage } from '@/services/errors'
import { authApi } from '../api'
import { AuthLayout, AuthLink } from '../AuthLayout'
import { forgotSchema } from '../schemas'

export default function ForgotPasswordPage() {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<{ email: string }>({ resolver: zodResolver(forgotSchema) })
  const forgot = useMutation({ mutationFn: (v: { email: string }) => authApi.forgotPassword(v.email) })

  return (
    <AuthLayout title="Reset your password" subtitle="We will email you a link if an account exists." footer={<AuthLink to="/login">Back to sign in</AuthLink>}>
      {forgot.isSuccess ? (
        <Alert kind="success">If an account exists for that email, a reset link is on its way. The link expires in 1 hour.</Alert>
      ) : (
        <form onSubmit={handleSubmit((v) => forgot.mutate(v))} noValidate className="space-y-4">
          {forgot.error && <Alert kind="error">{errorMessage(forgot.error)}</Alert>}
          <Input label="Email" type="email" autoComplete="email" error={errors.email?.message} {...register('email')} />
          <Button type="submit" loading={forgot.isPending} className="w-full">
            Send reset link
          </Button>
        </form>
      )}
    </AuthLayout>
  )
}

import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { resetPassword } from '../api/auth'
import AuthLayout from '../components/AuthLayout'

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const token = searchParams.get('token') || ''

  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [error, setError] = useState('')
  const [done, setDone] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')

    if (newPassword.length < 12 || newPassword.length > 128) {
      setError('Password must be between 12 and 128 characters.')
      return
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.')
      return
    }

    setSubmitting(true)

    try {
      await resetPassword({ token, newPassword })
      setDone(true)
      setTimeout(() => navigate('/login', { replace: true }), 2500)
    } catch (requestError) {
      const messages = {
        INVALID_RESET_TOKEN: 'This reset link is invalid or has expired. Request a new one.',
        RATE_LIMITED: 'Too many attempts. Please wait a few minutes and try again.',
        VALIDATION_FAILED: 'Password must be between 12 and 128 characters.',
      }
      setError(messages[requestError.code] || requestError.message || 'Unable to reset password.')
    } finally {
      setSubmitting(false)
    }
  }

  if (!token) {
    return (
      <AuthLayout subtitle="Choose a new password">
        <div className="alert error" role="alert">
          This reset link is incomplete. Request a new one.
        </div>
        <Link className="button primary full" to="/forgot-password">
          Request a new link
        </Link>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout subtitle="Choose a new password">
      {done ? (
        <>
          <div className="alert success" role="status">
            Your password has been reset. Redirecting you to log in...
          </div>
          <Link className="button primary full" to="/login">
            Log in now
          </Link>
        </>
      ) : (
        <>
          {error && <div className="alert error" role="alert">{error}</div>}

          <form onSubmit={handleSubmit} noValidate>
            <div className="field">
              <label htmlFor="new-password">New password</label>
              <input
                id="new-password"
                type="password"
                autoComplete="new-password"
                value={newPassword}
                onChange={(event) => setNewPassword(event.target.value)}
              />
              <span className="field-hint">Minimum 12 characters.</span>
            </div>

            <div className="field">
              <label htmlFor="confirm-password">Confirm new password</label>
              <input
                id="confirm-password"
                type="password"
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
              />
            </div>

            <button type="submit" className="button primary full" disabled={submitting}>
              {submitting ? 'Saving...' : 'Reset password'}
            </button>
          </form>

          <p className="login-note">
            <Link to="/login">Back to log in</Link>
          </p>
        </>
      )}
    </AuthLayout>
  )
}

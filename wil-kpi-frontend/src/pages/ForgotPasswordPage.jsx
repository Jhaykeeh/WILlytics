import { useState } from 'react'
import { Link } from 'react-router-dom'
import { forgotPassword } from '../api/auth'
import AuthLayout from '../components/AuthLayout'

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [error, setError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [sent, setSent] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setFieldErrors({})
    setSubmitting(true)

    try {
      await forgotPassword(email.trim())
      setSent(true)
    } catch (requestError) {
      if (requestError.code === 'VALIDATION_FAILED') {
        setFieldErrors({ email: 'Enter a valid email address.' })
      } else if (requestError.code === 'RATE_LIMITED') {
        setError('Too many requests. Please wait a few minutes and try again.')
      } else {
        setError(requestError.message || 'Unable to send the reset link. Please try again.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout subtitle="Reset your password">
      {sent ? (
        <>
          <div className="alert success" role="status">
            If an account exists for that email, we sent a password reset link. It expires in 30 minutes.
          </div>
          <Link className="button primary full" to="/login">
            Back to log in
          </Link>
        </>
      ) : (
        <>
          <p className="login-note">Enter the email address on your account and we will send you a reset link.</p>

          {error && <div className="alert error" role="alert">{error}</div>}

          <form onSubmit={handleSubmit} noValidate>
            <div className="field">
              <label htmlFor="email">Email</label>
              <input
                id="email"
                name="email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                aria-invalid={Boolean(fieldErrors.email)}
              />
              {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
            </div>

            <button type="submit" className="button primary full" disabled={submitting || !email.trim()}>
              {submitting ? 'Sending...' : 'Send reset link'}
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

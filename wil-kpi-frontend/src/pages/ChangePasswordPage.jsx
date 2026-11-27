import { KeyRound } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { changePassword } from '../api/auth'
import useAuth from '../auth/useAuth'
import PageHeader from '../components/PageHeader'

export default function ChangePasswordPage() {
  const { refresh } = useAuth()
  const navigate = useNavigate()

  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')

    if (newPassword !== confirmPassword) {
      setError('New passwords do not match.')
      return
    }

    setSubmitting(true)

    try {
      await changePassword({ currentPassword, newPassword })
      await refresh()
      navigate('/app', { replace: true })
    } catch (requestError) {
      const messages = {
        INVALID_CURRENT_PASSWORD: 'Current password is incorrect.',
        VALIDATION_FAILED: 'New password must be between 12 and 128 characters.',
      }
      setError(messages[requestError.code] || requestError.message || 'Unable to change password.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="page">
      <PageHeader
        eyebrow="Account security"
        title="Change Password"
        description="Choose a new password for your account."
        actions={<KeyRound size={20} color="#0B3D2E" />}
      />

      <div className="card settings-card">
        {error && <div className="alert error" role="alert">{error}</div>}

        <form onSubmit={handleSubmit} noValidate>
          <div className="field">
            <label htmlFor="current-password">Current password</label>
            <input
              id="current-password"
              type="password"
              autoComplete="current-password"
              value={currentPassword}
              onChange={(event) => setCurrentPassword(event.target.value)}
            />
          </div>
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
          <div className="form-actions">
            <button type="button" className="button secondary" onClick={() => navigate('/app')}>
              Cancel
            </button>
            <button type="submit" className="button primary" disabled={submitting}>
              {submitting ? 'Saving...' : 'Change password'}
            </button>
          </div>
        </form>
      </div>
    </section>
  )
}

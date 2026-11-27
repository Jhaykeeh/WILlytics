import { useState } from 'react'

const ROLES = ['ADMINISTRATOR', 'KPI_OWNER', 'LEADERSHIP']

export default function UserForm({ mode, initialUser, submitting, error, fieldErrors, onSubmit, onCancel }) {
  const isCreate = mode === 'create'

  const [username, setUsername] = useState(initialUser?.username || '')
  const [name, setName] = useState(initialUser?.name || '')
  const [email, setEmail] = useState(initialUser?.email || '')
  const [role, setRole] = useState(initialUser?.role || 'KPI_OWNER')
  const [password, setPassword] = useState('')

  function handleSubmit(event) {
    event.preventDefault()

    const payload = isCreate
      ? { username: username.trim(), name: name.trim(), email: email.trim(), role, password }
      : { name: name.trim(), email: email.trim(), role }

    onSubmit(payload)
  }

  return (
    <form onSubmit={handleSubmit} noValidate>
      {error && <div className="alert error" role="alert">{error}</div>}

      <div className="form-grid">
        {isCreate && (
          <div className="field">
            <label htmlFor="user-username">Username</label>
            <input
              id="user-username"
              value={username}
              autoComplete="off"
              onChange={(event) => setUsername(event.target.value)}
              aria-invalid={Boolean(fieldErrors.username)}
            />
            {fieldErrors.username && <span className="field-error">{fieldErrors.username}</span>}
          </div>
        )}

        <div className="field">
          <label htmlFor="user-name">Full name</label>
          <input
            id="user-name"
            value={name}
            autoComplete="name"
            onChange={(event) => setName(event.target.value)}
            aria-invalid={Boolean(fieldErrors.name)}
          />
          {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
        </div>

        <div className="field">
          <label htmlFor="user-email">Email</label>
          <input
            id="user-email"
            type="email"
            value={email}
            autoComplete="email"
            onChange={(event) => setEmail(event.target.value)}
            aria-invalid={Boolean(fieldErrors.email)}
          />
          {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
        </div>

        <div className="field">
          <label htmlFor="user-role">Role</label>
          <select
            id="user-role"
            value={role}
            onChange={(event) => setRole(event.target.value)}
            aria-invalid={Boolean(fieldErrors.role)}
          >
            {ROLES.map((option) => <option key={option} value={option}>{option}</option>)}
          </select>
          {fieldErrors.role && <span className="field-error">{fieldErrors.role}</span>}
        </div>

        {isCreate && (
          <div className="field">
            <label htmlFor="user-password">Temporary password</label>
            <input
              id="user-password"
              type="password"
              value={password}
              autoComplete="new-password"
              onChange={(event) => setPassword(event.target.value)}
              aria-invalid={Boolean(fieldErrors.password)}
            />
            {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
            <span className="field-hint">Minimum 12 characters. The user must change it at first login.</span>
          </div>
        )}
      </div>

      <div className="form-actions">
        <button type="button" className="button secondary" onClick={onCancel} disabled={submitting}>
          Cancel
        </button>
        <button type="submit" className="button primary" disabled={submitting}>
          {submitting ? 'Saving...' : isCreate ? 'Create user' : 'Save changes'}
        </button>
      </div>
    </form>
  )
}

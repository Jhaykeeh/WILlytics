import { X } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { activateUser, createUser, deactivateUser, listUsers, updateUser } from '../api/users'
import useAuth from '../auth/useAuth'
import PageHeader from '../components/PageHeader'
import UserForm from '../components/UserForm'
import UserTable from '../components/UserTable'

const PAGE_SIZE = 10
const ROLES = ['ADMINISTRATOR', 'KPI_OWNER', 'LEADERSHIP']

function describeError(error) {
  const messages = {
    VALIDATION_FAILED: 'Please correct the highlighted fields.',
    LAST_ADMINISTRATOR: 'At least one active administrator must remain.',
    SELF_DEACTIVATE: 'You cannot deactivate your own account.',
    SELF_DEMOTION: 'You cannot remove your own administrator role.',
    USER_NOT_FOUND: 'That user no longer exists.',
  }
  return messages[error.code] || error.message || 'The request could not be completed.'
}

export default function UserManagementPage() {
  const { user: currentUser } = useAuth()

  const [query, setQuery] = useState('')
  const [role, setRole] = useState('')
  const [active, setActive] = useState('')
  const [page, setPage] = useState(0)
  const [users, setUsers] = useState([])
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const [modal, setModal] = useState(null)
  const [formError, setFormError] = useState('')
  const [fieldErrors, setFieldErrors] = useState({})
  const [saving, setSaving] = useState(false)
  const [confirmUser, setConfirmUser] = useState(null)
  const [confirming, setConfirming] = useState(false)

  const loadUsers = useCallback(async () => {
    setLoading(true)
    setError('')

    try {
      const result = await listUsers({ q: query, role, active, page, size: PAGE_SIZE })
      setUsers(result.content || [])
      setTotalPages(result.totalPages || 0)
      setTotalElements(result.totalElements || 0)
    } catch (requestError) {
      setError(describeError(requestError))
    } finally {
      setLoading(false)
    }
  }, [query, role, active, page])

  useEffect(() => {
    loadUsers()
  }, [loadUsers])

  function openCreate() {
    setNotice('')
    setFormError('')
    setFieldErrors({})
    setModal({ mode: 'create' })
  }

  function openEdit(user) {
    setNotice('')
    setFormError('')
    setFieldErrors({})
    setModal({ mode: 'edit', user })
  }

  function closeModal() {
    if (!saving) {
      setModal(null)
    }
  }

  async function handleSave(payload) {
    setSaving(true)
    setFormError('')
    setFieldErrors({})

    try {
      if (modal.mode === 'create') {
        await createUser(payload)
        setNotice('User created.')
      } else {
        await updateUser(modal.user.id, payload)
        setNotice('User updated.')
      }
      setModal(null)
      await loadUsers()
    } catch (requestError) {
      setFormError(describeError(requestError))
      setFieldErrors(requestError.fieldErrors || {})
    } finally {
      setSaving(false)
    }
  }

  async function handleActivate(user) {
    setNotice('')
    setError('')
    try {
      await activateUser(user.id)
      setNotice('User activated.')
      await loadUsers()
    } catch (requestError) {
      setError(describeError(requestError))
    }
  }

  async function handleDeactivate() {
    setConfirming(true)
    setError('')
    try {
      await deactivateUser(confirmUser.id)
      setConfirmUser(null)
      setNotice('User deactivated and sessions revoked.')
      await loadUsers()
    } catch (requestError) {
      setError(describeError(requestError))
    } finally {
      setConfirming(false)
    }
  }

  return (
    <section className="page">
      <PageHeader
        eyebrow="Access control"
        title="User Management"
        description="Create accounts, assign roles and manage access."
        actions={
          <button type="button" className="button primary" onClick={openCreate}>
            Add user
          </button>
        }
      />

      {notice && <div className="alert success" role="status">{notice}</div>}
      {error && <div className="alert error" role="alert">{error}</div>}

      <div className="card">
        <div className="toolbar">
          <div className="field compact">
            <label htmlFor="user-search">Search</label>
            <input
              id="user-search"
              placeholder="Username, name, or email"
              value={query}
              onChange={(event) => {
                setQuery(event.target.value)
                setPage(0)
              }}
            />
          </div>
          <div className="field compact">
            <label htmlFor="role-filter">Role</label>
            <select
              id="role-filter"
              value={role}
              onChange={(event) => {
                setRole(event.target.value)
                setPage(0)
              }}
            >
              <option value="">All roles</option>
              {ROLES.map((option) => <option key={option} value={option}>{option}</option>)}
            </select>
          </div>
          <div className="field compact">
            <label htmlFor="status-filter">Status</label>
            <select
              id="status-filter"
              value={active}
              onChange={(event) => {
                setActive(event.target.value)
                setPage(0)
              }}
            >
              <option value="">All statuses</option>
              <option value="true">Active</option>
              <option value="false">Inactive</option>
            </select>
          </div>
        </div>

        {loading ? (
          <div className="empty-state">Loading users...</div>
        ) : (
          <UserTable
            users={users}
            currentUserId={currentUser?.id}
            onEdit={openEdit}
            onDeactivate={setConfirmUser}
            onActivate={handleActivate}
          />
        )}

        <div className="pagination">
          <button
            type="button"
            className="button secondary"
            onClick={() => setPage((current) => current - 1)}
            disabled={page === 0}
          >
            Previous
          </button>
          <span>
            {totalElements} user{totalElements === 1 ? '' : 's'} · Page {totalPages ? page + 1 : 0} of {totalPages}
          </span>
          <button
            type="button"
            className="button secondary"
            onClick={() => setPage((current) => current + 1)}
            disabled={page >= totalPages - 1}
          >
            Next
          </button>
        </div>
      </div>

      {modal && (
        <div
          className="modal-backdrop"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) closeModal()
          }}
        >
          <div className="modal" role="dialog" aria-modal="true" aria-labelledby="user-modal-title">
            <div className="modal-header">
              <h2 id="user-modal-title">
                {modal.mode === 'create' ? 'Add user' : `Edit ${modal.user.username}`}
              </h2>
              <button type="button" className="icon-button" onClick={closeModal} aria-label="Close">
                <X size={16} />
              </button>
            </div>
            <UserForm
              key={modal.user?.id || 'new'}
              mode={modal.mode}
              initialUser={modal.user}
              submitting={saving}
              error={formError}
              fieldErrors={fieldErrors}
              onSubmit={handleSave}
              onCancel={closeModal}
            />
          </div>
        </div>
      )}

      {confirmUser && (
        <div className="modal-backdrop" role="presentation">
          <div className="modal confirm" role="alertdialog" aria-modal="true" aria-labelledby="confirm-title">
            <div className="modal-header">
              <h2 id="confirm-title">Deactivate user</h2>
            </div>
            <p>
              Deactivate <strong>{confirmUser.username}</strong>? Their active sessions will be revoked.
            </p>
            <div className="form-actions">
              <button
                type="button"
                className="button secondary"
                onClick={() => setConfirmUser(null)}
                disabled={confirming}
              >
                Cancel
              </button>
              <button type="button" className="button danger" onClick={handleDeactivate} disabled={confirming}>
                {confirming ? 'Deactivating...' : 'Deactivate'}
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  )
}

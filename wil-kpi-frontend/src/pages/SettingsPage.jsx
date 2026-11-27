import { ArrowUpRight, Bell, KeyRound, ShieldCheck, UserRound } from 'lucide-react'
import { Link } from 'react-router-dom'
import { getAlertRules, getNotifications } from '../api/system'
import useAuth from '../auth/useAuth'
import PageHeader from '../components/PageHeader'
import useApiData from '../hooks/useApiData'

const ROLE_LABELS = {
  ADMINISTRATOR: 'Administrator',
  KPI_OWNER: 'KPI Owner',
  LEADERSHIP: 'Leadership',
}

export default function SettingsPage() {
  const { user } = useAuth()
  const { data, error, loading } = useApiData(
    () => Promise.all([getAlertRules(), getNotifications()]).then(([rules, notifications]) => ({ rules, notifications })),
    [],
  )

  const roleLabel = ROLE_LABELS[user?.role] || user?.role || 'User'
  const unread = (data?.notifications || []).filter((item) => item.state === 'UNREAD').length

  return (
    <section className="page">
      <PageHeader
        eyebrow="Workspace"
        title="Settings"
        description="Account details, security actions and alert configuration for your WILlytics workspace."
      />

      {error && <div className="alert error">{error.message}</div>}
      {loading && !data && <div className="route-loading">Loading settings...</div>}

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <div>
              <h2>Profile</h2>
              <p className="muted small-text">Your signed-in account.</p>
            </div>
            <UserRound size={18} color="#0B3D2E" />
          </div>
          <dl className="detail-list vertical">
            <li>
              <dt>Name</dt>
              <dd>{user?.name || user?.username || '—'}</dd>
            </li>
            <li>
              <dt>Username</dt>
              <dd>{user?.username || '—'}</dd>
            </li>
            <li>
              <dt>Email</dt>
              <dd>{user?.email || 'Not provided'}</dd>
            </li>
            <li>
              <dt>Role</dt>
              <dd>{roleLabel}</dd>
            </li>
          </dl>
        </div>

        <div className="card">
          <div className="card-header">
            <div>
              <h2>Security</h2>
              <p className="muted small-text">Keep your account credentials current.</p>
            </div>
            <KeyRound size={18} color="#0B3D2E" />
          </div>
          <p className="muted">
            {user?.mustChangePassword
              ? 'A password change is required before continuing your work.'
              : 'Update your password regularly to protect access to KPI data.'}
          </p>
          <div className="form-actions">
            <Link className="button primary" to="/app/change-password">
              Change password
              <ArrowUpRight size={15} />
            </Link>
          </div>
        </div>
      </div>

      <div className="grid-2 top-gap">
        <div className="card">
          <div className="card-header">
            <div>
              <h2>Alert configuration</h2>
              <p className="muted small-text">Rules used by the monitoring engine.</p>
            </div>
            <ShieldCheck size={18} color="#10B981" />
          </div>
          {data?.rules && (
            <dl className="detail-list vertical">
              <li>
                <dt>At-risk gap</dt>
                <dd>{data.rules.atRiskGap}%</dd>
              </li>
              <li>
                <dt>Off-track gap</dt>
                <dd>{data.rules.offTrackGap}%</dd>
              </li>
              <li>
                <dt>Reminder lead</dt>
                <dd>{data.rules.reminderLead} days</dd>
              </li>
              <li>
                <dt>Reminder interval</dt>
                <dd>{data.rules.reminderInterval} days</dd>
              </li>
              <li>
                <dt>Max alert frequency</dt>
                <dd>{data.rules.maxAlertFrequency} days</dd>
              </li>
            </dl>
          )}
          <div className="form-actions">
            <Link className="button secondary" to="/app/alerts">
              Manage alerts
              <ArrowUpRight size={15} />
            </Link>
          </div>
        </div>

        <div className="card">
          <div className="card-header">
            <div>
              <h2>Notifications</h2>
              <p className="muted small-text">Status-change and overdue alerts.</p>
            </div>
            <Bell size={18} color="#F4B400" />
          </div>
          <ul className="detail-list vertical">
            <li>
              <dt>Total</dt>
              <dd>{data?.notifications.length ?? '—'}</dd>
            </li>
            <li>
              <dt>Unread</dt>
              <dd>{unread}</dd>
            </li>
          </ul>
          <div className="form-actions">
            <Link className="button secondary" to="/app/alerts">
              Open notifications
              <ArrowUpRight size={15} />
            </Link>
          </div>
        </div>
      </div>

      <div className="card top-gap">
        <div className="card-header">
          <div>
            <h2>System information</h2>
            <p className="muted small-text">WILlytics KPI management platform.</p>
          </div>
          <span className="brand-mark">WIL</span>
        </div>
        <p className="muted">
          Monitor · Analyze · Improve. All figures shown across the workspace are derived from live KPI cycles,
          check-ins, monitoring evaluations and approved action plans.
        </p>
      </div>
    </section>
  )
}

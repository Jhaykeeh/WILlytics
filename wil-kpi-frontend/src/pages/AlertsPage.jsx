import { BellRing, CheckCheck, ShieldCheck } from 'lucide-react'
import { useEffect, useState } from 'react'
import { getAlertRules, getNotifications, markNotificationRead, runAlertCheck, updateAlertRules } from '../api/system'
import useAuth from '../auth/useAuth'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'

export default function AlertsPage() {
  const { user } = useAuth()
  const canEditRules = user?.role === 'ADMINISTRATOR'
  const [rules, setRules] = useState(null)
  const [notifications, setNotifications] = useState([])
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState('')
  const [running, setRunning] = useState(false)

  useEffect(() => {
    Promise.all([getAlertRules(), getNotifications()])
      .then(([ruleData, notificationData]) => {
        setRules(ruleData)
        setNotifications(notificationData)
      })
      .catch((err) => setError(err))
  }, [])

  function setField(name, value) {
    setRules((current) => ({ ...current, [name]: value }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setError(null)
    setSuccess('')
    try {
      const updated = await updateAlertRules({
        atRiskGap: Number(rules.atRiskGap),
        offTrackGap: Number(rules.offTrackGap),
        reminderLead: Number(rules.reminderLead),
        reminderInterval: Number(rules.reminderInterval),
        maxAlertFrequency: Number(rules.maxAlertFrequency),
      })
      setRules(updated)
      setSuccess('Alert rules updated.')
    } catch (err) {
      setError(err)
    }
  }

  async function handleRun() {
    setError(null)
    setSuccess('')
    setRunning(true)
    try {
      const result = await runAlertCheck()
      setNotifications(await getNotifications())
      setSuccess(
        `Check complete: ${result.kpisEvaluated} KPIs evaluated, ${result.statusAlerts} status alerts, ` +
          `${result.reminders} reminders, ${result.emailsSent} emails sent.`,
      )
    } catch (err) {
      setError(err)
    } finally {
      setRunning(false)
    }
  }

  async function handleRead(id) {
    try {
      await markNotificationRead(id)
      setNotifications((current) =>
        current.map((item) => (item.id === id ? { ...item, state: 'READ' } : item)),
      )
    } catch (err) {
      setError(err)
    }
  }

  const unread = notifications.filter((item) => item.state === 'UNREAD').length

  return (
    <section className="page">
      <PageHeader
        eyebrow="Alerting"
        title="Alerts"
        description="KPIs are evaluated daily. Alerts are sent only when a KPI worsens to At Risk or Off Track."
        actions={
          <>
            {canEditRules && (
              <button type="button" className="button secondary" onClick={handleRun} disabled={running}>
                {running ? 'Running...' : 'Run check now'}
              </button>
            )}
            <span className="source-badge">
              <BellRing size={13} />
              {unread} unread
            </span>
          </>
        }
      />

      {success && <div className="alert success">{success}</div>}
      {error && <div className="alert error">{error.message}</div>}

      <div className={canEditRules ? 'two-column' : ''}>
        {canEditRules && (
          <div className="card">
            <div className="card-header">
              <div>
                <h2>Status rules</h2>
                <p className="muted small-text">Admin-only thresholds for status evaluation.</p>
              </div>
              <ShieldCheck size={18} color="#0B3D2E" />
            </div>
            {rules ? (
              <form onSubmit={handleSubmit}>
                <div className="form-grid">
                  <div className="field">
                    <label htmlFor="at-risk">At-risk gap (%)</label>
                    <input
                      id="at-risk"
                      type="number"
                      step="0.0001"
                      value={rules.atRiskGap}
                      onChange={(event) => setField('atRiskGap', event.target.value)}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="off-track">Off-track gap (%)</label>
                    <input
                      id="off-track"
                      type="number"
                      step="0.0001"
                      value={rules.offTrackGap}
                      onChange={(event) => setField('offTrackGap', event.target.value)}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="reminder-lead">Reminder lead (days)</label>
                    <input
                      id="reminder-lead"
                      type="number"
                      value={rules.reminderLead}
                      onChange={(event) => setField('reminderLead', event.target.value)}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="reminder-interval">Reminder interval (days)</label>
                    <input
                      id="reminder-interval"
                      type="number"
                      value={rules.reminderInterval}
                      onChange={(event) => setField('reminderInterval', event.target.value)}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="max-alerts">Max alert frequency (days)</label>
                    <input
                      id="max-alerts"
                      type="number"
                      value={rules.maxAlertFrequency}
                      onChange={(event) => setField('maxAlertFrequency', event.target.value)}
                    />
                  </div>
                </div>
                <div className="form-actions">
                  <button type="submit" className="button primary">
                    Save rules
                  </button>
                </div>
              </form>
            ) : (
              <div className="route-loading">Loading rules...</div>
            )}
          </div>
        )}

        <div className="card">
          <div className="card-header">
            <div>
              <h2>Notifications</h2>
              <p className="muted small-text">Generated from overdue and status-change events.</p>
            </div>
            <CheckCheck size={18} color="#10B981" />
          </div>
          <ul className="notification-list">
            {notifications.map((item) => (
              <li key={item.id}>
                <div>
                  <StatusBadge status={item.state} />
                  <strong>{item.message}</strong>
                  <span className="muted small-text">{new Date(item.createdAt).toLocaleString()}</span>
                </div>
                {item.state === 'UNREAD' && (
                  <button type="button" className="button link" onClick={() => handleRead(item.id)}>
                    Mark read
                  </button>
                )}
              </li>
            ))}
            {notifications.length === 0 && <li className="empty-state">No notifications.</li>}
          </ul>
        </div>
      </div>
    </section>
  )
}

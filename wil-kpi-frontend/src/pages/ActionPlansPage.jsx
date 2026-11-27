import { CheckCircle2, ClipboardList, RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { getActionPlans, updateActionPlan } from '../api/system'
import useAuth from '../auth/useAuth'
import EmptyState from '../components/EmptyState'
import MetricCard from '../components/MetricCard'
import Modal from '../components/Modal'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'
import useApiData from '../hooks/useApiData'

const STATUSES = ['APPROVED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED']

function priorityClass(priority) {
  return `badge priority-${priority.toLowerCase()}`
}

export default function ActionPlansPage() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMINISTRATOR'
  const { data, error, loading, reload } = useApiData(() => getActionPlans(), [])
  const [statusFilter, setStatusFilter] = useState('')
  const [selected, setSelected] = useState(null)
  const [form, setForm] = useState({ status: 'APPROVED', remarks: '' })
  const [saving, setSaving] = useState(false)
  const [actionError, setActionError] = useState(null)

  function openStatus(plan) {
    setActionError(null)
    setSelected(plan)
    setForm({ status: plan.status, remarks: plan.decisionRemarks || '' })
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setActionError(null)
    try {
      await updateActionPlan(selected.id, form)
      setSelected(null)
      reload()
    } catch (err) {
      setActionError(err)
    } finally {
      setSaving(false)
    }
  }

  const plans = (data || []).filter((plan) => !statusFilter || plan.status === statusFilter)
  const approved = (data || []).filter((plan) => plan.status === 'APPROVED').length
  const inProgress = (data || []).filter((plan) => plan.status === 'IN_PROGRESS').length
  const completed = (data || []).filter((plan) => plan.status === 'COMPLETED').length
  const displayedError = actionError || error

  return (
    <section className="page">
      <PageHeader
        eyebrow="Execution"
        title="Action Plans"
        description="Approved recommendations with accountable owners, timelines and status tracking."
        actions={
          <button type="button" className="button secondary" onClick={reload}>
            <RefreshCw size={15} />
            Refresh
          </button>
        }
      />

      {displayedError && <div className="alert error">{displayedError.message}</div>}

      <div className="stat-grid">
        <MetricCard title="Total plans" value={(data || []).length} meta="All time" icon={<ClipboardList size={17} />} />
        <MetricCard title="Approved" value={approved} meta="Ready" tone="accent" icon={<CheckCircle2 size={17} />} />
        <MetricCard title="In progress" value={inProgress} meta="Active work" tone="warning" icon={<ClipboardList size={17} />} />
        <MetricCard title="Completed" value={completed} meta="Closed" tone="positive" icon={<CheckCircle2 size={17} />} />
      </div>

      <div className="toolbar top-gap">
        <div className="field compact">
          <label htmlFor="plan-status">Status</label>
          <select id="plan-status" value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
            <option value="">All statuses</option>
            {STATUSES.map((status) => (
              <option key={status} value={status}>
                {status.replaceAll('_', ' ')}
              </option>
            ))}
          </select>
        </div>
      </div>

      {loading && !data && <div className="route-loading">Loading action plans...</div>}

      <div className="grid-2">
        {plans.map((plan) => (
          <div className="action-plan-card" key={plan.id}>
            <div className="action-plan-head">
              <div>
                <h3>{plan.title}</h3>
                <span className="muted small-text">
                  {plan.kpiName} · {plan.timeline || 'No timeline'}
                </span>
              </div>
              <div className="flag-list">
                <span className={priorityClass(plan.priority)}>{plan.priority}</span>
                <StatusBadge status={plan.status} />
              </div>
            </div>
            <div className="action-plan-body">
              <div className="action-plan-field">
                <strong>Issue</strong>
                {plan.issue}
              </div>
              <div className="action-plan-field">
                <strong>Action</strong>
                {plan.suggestedAction}
              </div>
              <div className="action-plan-field">
                <strong>Expected outcome</strong>
                {plan.expectedOutcome}
              </div>
            </div>
            <div className="recommendation-actions">
              <span className="source-badge approved">
                <CheckCircle2 size={12} />
                Approved by {plan.createdByName || 'Administrator'}
              </span>
              <span className="source-badge">
                {new Date(plan.createdAt).toLocaleString()}
              </span>
              {isAdmin && (
                <button type="button" className="button secondary" onClick={() => openStatus(plan)}>
                  Update status
                </button>
              )}
            </div>
            {plan.decisionRemarks && (
              <p className="muted small-text top-gap">Decision: {plan.decisionRemarks}</p>
            )}
          </div>
        ))}
        {plans.length === 0 && !loading && (
          <div className="card">
            <EmptyState
              title="No action plans"
              message="Approve a recommendation to create the first action plan."
            />
          </div>
        )}
      </div>

      {selected && (
        <Modal title="Update action plan" onClose={() => setSelected(null)} confirm>
          <form onSubmit={handleSubmit}>
            <div className="field">
              <label htmlFor="update-status">Status</label>
              <select
                id="update-status"
                value={form.status}
                onChange={(event) => setForm((current) => ({ ...current, status: event.target.value }))}
              >
                {STATUSES.map((status) => (
                  <option key={status} value={status}>
                    {status.replaceAll('_', ' ')}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="update-remarks">Decision remarks</label>
              <textarea
                id="update-remarks"
                value={form.remarks}
                onChange={(event) => setForm((current) => ({ ...current, remarks: event.target.value }))}
              />
            </div>
            <div className="form-actions">
              <button type="button" className="button secondary" onClick={() => setSelected(null)}>
                Cancel
              </button>
              <button type="submit" className="button primary" disabled={saving}>
                {saving ? 'Saving...' : 'Save status'}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </section>
  )
}

import { CheckCircle2, Lightbulb, RefreshCw, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { createActionPlan, getActionPlans, getAlertRules, getMonitoring } from '../api/system'
import useAuth from '../auth/useAuth'
import EmptyState from '../components/EmptyState'
import MetricCard from '../components/MetricCard'
import Modal from '../components/Modal'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'
import useApiData from '../hooks/useApiData'

const PRIORITY_ORDER = { HIGH: 0, MEDIUM: 1, LOW: 2 }

function priorityClass(priority) {
  return `badge priority-${priority.toLowerCase()}`
}

function buildSuggestions(items, rules) {
  return items
    .filter(
      (item) =>
        item.status !== 'ON_TRACK' || item.overdue || item.noData || item.missed,
    )
    .map((item) => {
      const actual = item.actualRate == null ? null : Number(item.actualRate)
      const expected = Number(item.expectedRate) || 0
      const gap = actual == null ? expected : Math.max(0, expected - actual)
      const factors = []
      if (item.overdue) factors.push('Check-in is overdue')
      if (item.noData) factors.push('No verified check-in data')
      if (item.missed) factors.push('A scheduled milestone was missed')
      if (actual != null && actual < expected) factors.push(`Verified progress is ${gap}% below schedule`)
      const priority =
        item.status === 'OFF_TRACK' || (item.noData && item.overdue)
          ? 'HIGH'
          : item.status === 'AT_RISK'
            ? 'MEDIUM'
            : 'LOW'
      const suggestedAction =
        item.noData && item.overdue
          ? 'Submit the overdue check-in with evidence, then verify the current value against the target.'
          : item.missed || item.status === 'OFF_TRACK'
            ? 'Review the root cause, assign a recovery owner, and submit a catch-up plan before the next check-in.'
            : 'Confirm the next milestone deliverable and monitor weekly until progress returns to schedule.'
      const timelineDays = Math.max(1, Number(rules?.reminderInterval) || 7)
      return {
        kpiId: item.kpiId,
        kpiName: item.kpiName,
        categoryName: item.categoryName,
        status: item.status,
        priority,
        title: `Improve ${item.kpiName} performance`,
        issue: `${item.status.replaceAll('_', ' ')}: verified progress is ${item.actualRate == null ? 'unavailable' : `${item.actualRate}%`} against ${expected}% expected.`,
        supportingData: `Expected ${expected}% · Actual ${item.actualRate == null ? 'none' : `${item.actualRate}%`} · Gap ${gap}%`,
        contributingFactors: factors.join('; ') || 'Progress is below the configured status threshold',
        suggestedAction,
        expectedOutcome: `Return ${item.kpiName} to on-track status at the next evaluation.`,
        timeline: `Within ${timelineDays} day${timelineDays === 1 ? '' : 's'}`,
      }
    })
    .sort((a, b) => PRIORITY_ORDER[a.priority] - PRIORITY_ORDER[b.priority])
}

export default function RecommendationsPage() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMINISTRATOR'
  const [priority, setPriority] = useState('')
  const [selected, setSelected] = useState(null)
  const [form, setForm] = useState(null)
  const [saving, setSaving] = useState(false)
  const [actionError, setActionError] = useState(null)
  const monitoringState = useApiData(
    () => Promise.all([getMonitoring(), getAlertRules()]).then(([items, rules]) => ({ items, rules })),
    [],
  )
  const plansState = useApiData(() => getActionPlans(), [])

  function reloadAll() {
    monitoringState.reload()
    plansState.reload()
  }

  function openApprove(suggestion) {
    setActionError(null)
    setSelected(suggestion)
    setForm({
      title: suggestion.title,
      issue: suggestion.issue,
      supportingData: suggestion.supportingData,
      contributingFactors: suggestion.contributingFactors,
      suggestedAction: suggestion.suggestedAction,
      priority: suggestion.priority,
      expectedOutcome: suggestion.expectedOutcome,
      timeline: suggestion.timeline,
    })
  }

  function setField(name, value) {
    setForm((current) => ({ ...current, [name]: value }))
  }

  async function handleApprove(event) {
    event.preventDefault()
    setSaving(true)
    setActionError(null)
    try {
      await createActionPlan({
        kpiId: selected.kpiId,
        ...form,
      })
      setSelected(null)
      plansState.reload()
    } catch (err) {
      setActionError(err)
    } finally {
      setSaving(false)
    }
  }

  const suggestions = buildSuggestions(
    monitoringState.data?.items || [],
    monitoringState.data?.rules,
  ).filter((item) => !priority || item.priority === priority)
  const plans = plansState.data || []
  const highCount = suggestions.filter((item) => item.priority === 'HIGH').length
  const mediumCount = suggestions.filter((item) => item.priority === 'MEDIUM').length
  const error = actionError || monitoringState.error || plansState.error

  return (
    <section className="page">
      <PageHeader
        eyebrow="Decision support"
        title="Recommendations"
        description="System-generated suggestions from live monitoring data. Approval creates an action plan; nothing is executed automatically."
        actions={
          <button type="button" className="button secondary" onClick={reloadAll}>
            <RefreshCw size={15} />
            Refresh
          </button>
        }
      />

      {error && <div className="alert error">{error.message}</div>}

      <div className="stat-grid">
        <MetricCard title="Open suggestions" value={suggestions.length} meta="Live data" tone="accent" icon={<Lightbulb size={17} />} />
        <MetricCard title="High priority" value={highCount} meta="Urgent" tone="danger" icon={<Lightbulb size={17} />} />
        <MetricCard title="Medium priority" value={mediumCount} meta="Monitor" tone="warning" icon={<Lightbulb size={17} />} />
        <MetricCard title="Approved plans" value={plans.length} meta="Persisted" tone="positive" icon={<CheckCircle2 size={17} />} />
      </div>

      <div className="card top-gap">
        <div className="card-header">
          <div>
            <h2>Suggested interventions</h2>
            <p className="muted small-text">Source: monitoring status, expected pace, overdue flags and alert rules.</p>
          </div>
          <div className="segmented" aria-label="Priority filter">
            <button type="button" className={!priority ? 'active' : ''} onClick={() => setPriority('')}>
              All
            </button>
            {['HIGH', 'MEDIUM', 'LOW'].map((value) => (
              <button
                key={value}
                type="button"
                className={priority === value ? 'active' : ''}
                onClick={() => setPriority(value)}
              >
                {value}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="grid-2 top-gap">
        {suggestions.map((item) => (
          <div className="recommendation-card" key={item.kpiId}>
            <div className="recommendation-head">
              <div>
                <h3>{item.title}</h3>
                <span className="muted small-text">
                  {item.kpiName} · {item.categoryName}
                </span>
              </div>
              <span className={priorityClass(item.priority)}>{item.priority}</span>
            </div>
            <div className="recommendation-body">
              <div className="recommendation-field">
                <strong>Issue</strong>
                {item.issue}
              </div>
              <div className="recommendation-field">
                <strong>Supporting data</strong>
                {item.supportingData}
              </div>
              <div className="recommendation-field">
                <strong>Contributing factors</strong>
                {item.contributingFactors}
              </div>
              <div className="recommendation-field">
                <strong>Suggested action</strong>
                {item.suggestedAction}
              </div>
              <div className="recommendation-field">
                <strong>Expected outcome</strong>
                {item.expectedOutcome}
              </div>
              <div className="recommendation-field">
                <strong>Timeline</strong>
                {item.timeline}
              </div>
            </div>
            <div className="recommendation-actions">
              <span className="source-badge">
                <Lightbulb size={12} />
                System-generated
              </span>
              <StatusBadge status={item.status} />
              {isAdmin ? (
                <button type="button" className="button primary" onClick={() => openApprove(item)}>
                  Review &amp; approve
                </button>
              ) : (
                <span className="source-badge approved">
                  <ShieldCheck size={12} />
                  Admin approval required
                </span>
              )}
            </div>
          </div>
        ))}
        {suggestions.length === 0 && (
          <div className="card">
            <EmptyState
              title="No suggestions"
              message="No underperforming KPIs were found in the current monitoring data."
            />
          </div>
        )}
      </div>

      {selected && form && (
        <Modal title="Approve recommendation" onClose={() => setSelected(null)} wide>
          <form onSubmit={handleApprove}>
            <div className="form-grid">
              <div className="field span-2">
                <label htmlFor="plan-title">Action title</label>
                <input id="plan-title" value={form.title} onChange={(event) => setField('title', event.target.value)} required />
              </div>
              <div className="field span-2">
                <label htmlFor="plan-issue">Issue</label>
                <textarea id="plan-issue" value={form.issue} onChange={(event) => setField('issue', event.target.value)} required />
              </div>
              <div className="field">
                <label htmlFor="plan-priority">Priority</label>
                <select id="plan-priority" value={form.priority} onChange={(event) => setField('priority', event.target.value)}>
                  {['HIGH', 'MEDIUM', 'LOW'].map((value) => (
                    <option key={value}>{value}</option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="plan-timeline">Timeline</label>
                <input id="plan-timeline" value={form.timeline} onChange={(event) => setField('timeline', event.target.value)} />
              </div>
              <div className="field span-2">
                <label htmlFor="plan-supporting">Supporting data</label>
                <input id="plan-supporting" value={form.supportingData} onChange={(event) => setField('supportingData', event.target.value)} />
              </div>
              <div className="field span-2">
                <label htmlFor="plan-factors">Contributing factors</label>
                <input id="plan-factors" value={form.contributingFactors} onChange={(event) => setField('contributingFactors', event.target.value)} />
              </div>
              <div className="field span-2">
                <label htmlFor="plan-action">Suggested action</label>
                <textarea id="plan-action" value={form.suggestedAction} onChange={(event) => setField('suggestedAction', event.target.value)} required />
              </div>
              <div className="field span-2">
                <label htmlFor="plan-outcome">Expected outcome</label>
                <input id="plan-outcome" value={form.expectedOutcome} onChange={(event) => setField('expectedOutcome', event.target.value)} required />
              </div>
            </div>
            <div className="form-actions">
              <button type="button" className="button secondary" onClick={() => setSelected(null)}>
                Cancel
              </button>
              <button type="submit" className="button primary" disabled={saving}>
                {saving ? 'Approving...' : 'Approve action plan'}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </section>
  )
}

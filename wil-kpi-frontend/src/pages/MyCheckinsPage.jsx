import { useEffect, useState } from 'react'
import { getKpi, getMyCheckins, submitCheckin } from '../api/system'
import Modal from '../components/Modal'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'
import useMetadata from '../hooks/useMetadata'

export default function MyCheckinsPage() {
  const { tags } = useMetadata()
  const [checkins, setCheckins] = useState([])
  const [editing, setEditing] = useState(null)
  const [kpi, setKpi] = useState(null)
  const [form, setForm] = useState({})
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState('')

  useEffect(() => {
    getMyCheckins()
      .then(setCheckins)
      .catch((err) => setError(err))
  }, [])

  function reload() {
    getMyCheckins()
      .then(setCheckins)
      .catch((err) => setError(err))
  }

  async function openForm(item) {
    setError(null)
    setSuccess('')
    setEditing(item)
    setForm({
      scheduleId: item.scheduleId,
      currentValue: item.currentValue ?? '',
      notes: '',
      evidenceKind: 'LINK',
      evidenceRef: '',
      originalName: '',
      rootCauseId: '',
      completedMilestoneIds: [],
    })
    try {
      setKpi(await getKpi(item.kpiId))
    } catch (err) {
      setError(err)
    }
  }

  function setField(name, value) {
    setForm((current) => ({ ...current, [name]: value }))
  }

  function toggleMilestone(id) {
    setForm((current) => {
      const selected = current.completedMilestoneIds.includes(id)
      return {
        ...current,
        completedMilestoneIds: selected
          ? current.completedMilestoneIds.filter((item) => item !== id)
          : [...current.completedMilestoneIds, id],
      }
    })
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setError(null)
    setSuccess('')
    try {
      await submitCheckin({
        scheduleId: form.scheduleId,
        currentValue: Number(form.currentValue),
        notes: form.notes.trim() || null,
        evidenceKind: form.evidenceKind,
        evidenceRef: form.evidenceRef.trim(),
        originalName: form.originalName.trim() || null,
        rootCauseId: form.rootCauseId || null,
        completedMilestoneIds: form.completedMilestoneIds,
      })
      setEditing(null)
      setKpi(null)
      setSuccess('Check-in submitted for review.')
      reload()
    } catch (err) {
      setError(err)
    }
  }

  return (
    <section className="page">
      <PageHeader
        eyebrow="Check-ins"
        title="My Check-ins"
        description="Submit progress updates with supporting evidence."
      />

      {success && <div className="alert success">{success}</div>}
      {error && !editing && <div className="alert error">{error.message}</div>}

      <div className="table-wrap">
        <table className="data-table">
          <thead>
            <tr>
              <th>Due date</th>
              <th>KPI</th>
              <th>Value</th>
              <th>Completion</th>
              <th>Status</th>
              <th>Submitted</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {checkins.map((item) => (
              <tr key={item.scheduleId}>
                <td>{item.dueDate}</td>
                <td>{item.kpiName}</td>
                <td>{item.currentValue ?? '—'}</td>
                <td>{item.completionRate == null ? '—' : `${item.completionRate}%`}</td>
                <td>{item.state ? <StatusBadge status={item.state} /> : <span className="muted">Not submitted</span>}</td>
                <td>{item.submittedAt ? formatDate(item.submittedAt) : '—'}</td>
                <td>
                  <button type="button" className="button link" onClick={() => openForm(item)}>
                    {item.checkinId ? 'Resubmit' : 'Submit'}
                  </button>
                </td>
              </tr>
            ))}
            {checkins.length === 0 && (
              <tr>
                <td colSpan={7} className="empty-state">
                  No check-in schedules assigned to you.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {editing && (
        <Modal title={`Check-in — ${editing.kpiName}`} onClose={() => setEditing(null)} wide>
          {error && <div className="alert error">{error.message}</div>}
          <form onSubmit={handleSubmit}>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="checkin-value">Current value</label>
                <input
                  id="checkin-value"
                  type="number"
                  step="0.0001"
                  value={form.currentValue}
                  onChange={(event) => setField('currentValue', event.target.value)}
                  required
                />
              </div>
              <div className="field">
                <label htmlFor="checkin-evidence-kind">Evidence type</label>
                <select
                  id="checkin-evidence-kind"
                  value={form.evidenceKind}
                  onChange={(event) => setField('evidenceKind', event.target.value)}
                >
                  <option value="LINK">Link</option>
                  <option value="FILE">File reference</option>
                  <option value="ATTENDANCE">Attendance record</option>
                </select>
              </div>
              <div className="field span-2">
                <label htmlFor="checkin-evidence">Evidence reference</label>
                <input
                  id="checkin-evidence"
                  value={form.evidenceRef}
                  onChange={(event) => setField('evidenceRef', event.target.value)}
                  placeholder="https://... or storage key"
                  required
                />
                {error?.fieldErrors?.evidenceRef && <span className="field-error">{error.fieldErrors.evidenceRef}</span>}
              </div>
              <div className="field">
                <label htmlFor="checkin-file-name">Original file name</label>
                <input
                  id="checkin-file-name"
                  value={form.originalName}
                  onChange={(event) => setField('originalName', event.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="checkin-root-cause">Root cause</label>
                <select
                  id="checkin-root-cause"
                  value={form.rootCauseId}
                  onChange={(event) => setField('rootCauseId', event.target.value)}
                >
                  <option value="">None</option>
                  {tags.map((tag) => (
                    <option key={tag.id} value={tag.id}>
                      {tag.name}
                    </option>
                  ))}
                </select>
                <span className="field-hint">Required when the KPI is behind schedule.</span>
                {error?.code === 'ROOT_CAUSE_REQUIRED' && (
                  <span className="field-error">Select a root cause for this update.</span>
                )}
              </div>
              <div className="field span-2">
                <label htmlFor="checkin-notes">Notes</label>
                <textarea
                  id="checkin-notes"
                  rows={3}
                  value={form.notes}
                  onChange={(event) => setField('notes', event.target.value)}
                />
              </div>
            </div>

            {kpi?.milestones?.length > 0 && (
              <div className="milestone-list">
                <h3>Milestones</h3>
                {kpi.milestones.map((milestone) => (
                  <label key={milestone.id} className="check-row">
                    <input
                      type="checkbox"
                      checked={form.completedMilestoneIds.includes(milestone.id)}
                      onChange={() => toggleMilestone(milestone.id)}
                    />
                    <span>
                      {milestone.name} — due {milestone.dueDate}
                    </span>
                  </label>
                ))}
              </div>
            )}

            <div className="form-actions">
              <button type="button" className="button secondary" onClick={() => setEditing(null)}>
                Cancel
              </button>
              <button type="submit" className="button primary">
                Submit check-in
              </button>
            </div>
          </form>
        </Modal>
      )}
    </section>
  )
}

function formatDate(value) {
  return new Date(value).toLocaleString()
}

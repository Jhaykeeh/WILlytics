import { useEffect, useState } from 'react'
import { getReviewQueue, reviewCheckin } from '../api/system'
import Modal from '../components/Modal'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'

const STATES = ['SUBMITTED', 'VERIFIED', 'RETURNED']

export default function ReviewPage() {
  const [state, setState] = useState('SUBMITTED')
  const [items, setItems] = useState([])
  const [selected, setSelected] = useState(null)
  const [decision, setDecision] = useState('VERIFIED')
  const [remarks, setRemarks] = useState('')
  const [error, setError] = useState(null)
  const [success, setSuccess] = useState('')

  useEffect(() => {
    getReviewQueue(state)
      .then(setItems)
      .catch((err) => setError(err))
  }, [state])

  function reload() {
    getReviewQueue(state)
      .then(setItems)
      .catch((err) => setError(err))
  }

  function open(item) {
    setSelected(item)
    setDecision('VERIFIED')
    setRemarks('')
    setError(null)
    setSuccess('')
  }

  async function handleReview(event) {
    event.preventDefault()
    setError(null)
    try {
      await reviewCheckin(selected.id, { decision, remarks: remarks.trim() || null })
      setSelected(null)
      setSuccess(`Check-in ${decision.toLowerCase()}.`)
      reload()
    } catch (err) {
      setError(err)
    }
  }

  return (
    <section className="page">
      <PageHeader
        eyebrow="Review"
        title="Check-in Review"
        description="Verify submissions or return them with remarks."
        actions={
          <div className="field compact">
            <label htmlFor="review-state">Status</label>
            <select id="review-state" value={state} onChange={(event) => setState(event.target.value)}>
              {STATES.map((item) => (
                <option key={item}>{item}</option>
              ))}
            </select>
          </div>
        }
      />

      {success && <div className="alert success">{success}</div>}
      {error && !selected && <div className="alert error">{error.message}</div>}

      <div className="table-wrap">
        <table className="data-table">
          <thead>
            <tr>
              <th>Submitted</th>
              <th>KPI</th>
              <th>Owner</th>
              <th>Value</th>
              <th>Completion</th>
              <th>Status</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {items.map((item) => (
              <tr key={item.id}>
                <td>{new Date(item.submittedAt).toLocaleString()}</td>
                <td>{item.kpiName}</td>
                <td>{item.ownerName}</td>
                <td>{item.currentValue}</td>
                <td>{item.completionRate == null ? '—' : `${item.completionRate}%`}</td>
                <td>
                  <StatusBadge status={item.state} />
                </td>
                <td>
                  <button type="button" className="button link" onClick={() => open(item)}>
                    Review
                  </button>
                </td>
              </tr>
            ))}
            {items.length === 0 && (
              <tr>
                <td colSpan={7} className="empty-state">
                  No check-ins with this status.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {selected && (
        <Modal title={`Review — ${selected.kpiName}`} onClose={() => setSelected(null)} wide>
          {error && <div className="alert error">{error.message}</div>}
          <dl className="detail-list">
            <div>
              <dt>Owner</dt>
              <dd>{selected.ownerName}</dd>
            </div>
            <div>
              <dt>Submitted</dt>
              <dd>{new Date(selected.submittedAt).toLocaleString()}</dd>
            </div>
            <div>
              <dt>Current value</dt>
              <dd>{selected.currentValue}</dd>
            </div>
            <div>
              <dt>Expected pace</dt>
              <dd>{selected.expectedRate}%</dd>
            </div>
            <div>
              <dt>Completion</dt>
              <dd>{selected.completionRate}%</dd>
            </div>
            <div>
              <dt>Root cause</dt>
              <dd>{selected.rootCauseName || 'None'}</dd>
            </div>
          </dl>
          <p className="muted">{selected.notes || 'No notes provided.'}</p>
          <h3>Evidence</h3>
          <ul className="evidence-list">
            {selected.evidence.map((item) => (
              <li key={item.id}>
                <span className="badge status-inactive">{item.kind}</span>{' '}
                {item.kind === 'LINK' ? (
                  <a href={item.ref} target="_blank" rel="noreferrer">
                    {item.originalName || item.ref}
                  </a>
                ) : (
                  <span>{item.originalName || item.ref}</span>
                )}
              </li>
            ))}
          </ul>
          <h3>Decision</h3>
          <form onSubmit={handleReview}>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="review-decision">Decision</label>
                <select id="review-decision" value={decision} onChange={(event) => setDecision(event.target.value)}>
                  <option value="VERIFIED">Verify</option>
                  <option value="RETURNED">Return</option>
                </select>
              </div>
              <div className="field span-2">
                <label htmlFor="review-remarks">Remarks</label>
                <textarea
                  id="review-remarks"
                  rows={3}
                  value={remarks}
                  onChange={(event) => setRemarks(event.target.value)}
                />
              </div>
            </div>
            <div className="form-actions">
              <button type="button" className="button secondary" onClick={() => setSelected(null)}>
                Cancel
              </button>
              <button type="submit" className="button primary" disabled={selected.state !== 'SUBMITTED'}>
                Save decision
              </button>
            </div>
          </form>
        </Modal>
      )}
    </section>
  )
}

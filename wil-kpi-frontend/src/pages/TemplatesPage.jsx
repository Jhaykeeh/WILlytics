import { useEffect, useState } from 'react'
import { getKpis, rolloverKpi } from '../api/system'
import PageHeader from '../components/PageHeader'
import useMetadata from '../hooks/useMetadata'

export default function TemplatesPage() {
  const { cycles } = useMetadata()
  const [kpis, setKpis] = useState([])
  const [sourceId, setSourceId] = useState('')
  const [targetCycleId, setTargetCycleId] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState(null)

  useEffect(() => {
    getKpis()
      .then((data) => {
        setKpis(data)
        setSourceId((current) => current || data[0]?.id || '')
      })
      .catch((err) => setError(err))
  }, [])

  useEffect(() => {
    setTargetCycleId((current) => current || cycles[0]?.id || '')
  }, [cycles])

  async function handleRollover(id = sourceId) {
    if (!id || !targetCycleId) return
    setError(null)
    setMessage('')
    try {
      const created = await rolloverKpi(id, targetCycleId)
      setMessage(`${created.name} rolled over to ${created.cycleName}.`)
      setKpis(await getKpis())
    } catch (err) {
      setError(err)
    }
  }

  return (
    <section className="page">
      <PageHeader
        eyebrow="KPI management"
        title="KPI Templates"
        description="Copy an existing KPI structure into another cycle."
      />

      {message && <div className="alert success">{message}</div>}
      {error && <div className="alert error">{error.message}</div>}

      <div className="card settings-card">
        <div className="field">
          <label htmlFor="template-source">Source KPI</label>
          <select id="template-source" value={sourceId} onChange={(event) => setSourceId(event.target.value)}>
            <option value="">Select KPI</option>
            {kpis.map((kpi) => (
              <option key={kpi.id} value={kpi.id}>
                {kpi.name} — {kpi.cycleName}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="template-cycle">Target cycle</label>
          <select
            id="template-cycle"
            value={targetCycleId}
            onChange={(event) => setTargetCycleId(event.target.value)}
          >
            <option value="">Select cycle</option>
            {cycles.map((cycle) => (
              <option key={cycle.id} value={cycle.id}>
                {cycle.name}
              </option>
            ))}
          </select>
          <span className="field-hint">Owners, milestones, and check-in dates are copied with adjusted dates.</span>
        </div>
        <div className="form-actions">
          <button type="button" className="button primary" onClick={() => handleRollover()}>
            Roll over
          </button>
        </div>
      </div>

      <div className="table-wrap top-gap">
        <table className="data-table">
          <thead>
            <tr>
              <th>KPI</th>
              <th>Cycle</th>
              <th>Category</th>
              <th>Target</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {kpis.map((kpi) => (
              <tr key={kpi.id}>
                <td>{kpi.name}</td>
                <td>{kpi.cycleName}</td>
                <td>{kpi.categoryName}</td>
                <td>{kpi.target}</td>
                <td>
                  <button type="button" className="button link" onClick={() => handleRollover(kpi.id)}>
                    Roll over
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}

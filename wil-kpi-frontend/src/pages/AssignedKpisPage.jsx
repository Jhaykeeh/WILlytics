import { useEffect, useState } from 'react'
import { getKpis, getMonitoring } from '../api/system'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'

export default function AssignedKpisPage() {
  const [kpis, setKpis] = useState([])
  const [statuses, setStatuses] = useState({})
  const [error, setError] = useState(null)

  useEffect(() => {
    Promise.all([getKpis(), getMonitoring()])
      .then(([kpiData, statusData]) => {
        setKpis(kpiData)
        setStatuses(Object.fromEntries(statusData.map((item) => [item.kpiId, item])))
      })
      .catch((err) => setError(err))
  }, [])

  return (
    <section className="page">
      <PageHeader
        eyebrow="KPI management"
        title="Assigned KPIs"
        description="Targets, check-in dates and current status for your KPIs."
      />

      {error && <div className="alert error">{error.message}</div>}

      <div className="table-wrap">
        <table className="data-table">
          <thead>
            <tr>
              <th>KPI</th>
              <th>Cycle</th>
              <th>Category</th>
              <th>Target</th>
              <th>Frequency</th>
              <th>Check-in dates</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {kpis.map((kpi) => {
              const status = statuses[kpi.id]
              return (
                <tr key={kpi.id}>
                  <td>{kpi.name}</td>
                  <td>{kpi.cycleName}</td>
                  <td>{kpi.categoryName}</td>
                  <td>
                    {kpi.target} {kpi.unit || ''}
                  </td>
                  <td>{kpi.frequency}</td>
                  <td>{kpi.scheduleDates.join(', ') || '—'}</td>
                  <td>{status ? <StatusBadge status={status.status} /> : '—'}</td>
                </tr>
              )
            })}
            {kpis.length === 0 && (
              <tr>
                <td colSpan={7} className="empty-state">
                  No KPIs are assigned to you.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </section>
  )
}

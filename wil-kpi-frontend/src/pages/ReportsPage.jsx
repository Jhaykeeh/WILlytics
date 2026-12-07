import { Download, FileBarChart, FileText, RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { downloadReport, downloadReportPdf, getDashboard, getReport } from '../api/system'
import EmptyState from '../components/EmptyState'
import MetricCard from '../components/MetricCard'
import PageHeader from '../components/PageHeader'
import StatusBadge from '../components/StatusBadge'
import useApiData from '../hooks/useApiData'
import useMetadata from '../hooks/useMetadata'

const STATUSES = ['ON_TRACK', 'AT_RISK', 'OFF_TRACK', 'NO_DATA']

export default function ReportsPage() {
  const { cycles, categories } = useMetadata()
  const [filters, setFilters] = useState({ cycleId: '', categoryId: '', status: '' })
  const [pdfExporting, setPdfExporting] = useState(false)
  const { data, error, loading, reload, setError } = useApiData(
    () =>
      Promise.all([
        getReport(filters),
        getDashboard(),
      ]).then(([report, dashboard]) => ({ report, dashboard })),
    [filters.cycleId, filters.categoryId, filters.status],
  )

  function setField(name, value) {
    setFilters((current) => ({ ...current, [name]: value }))
  }

  async function handleExport() {
    setError(null)
    try {
      await downloadReport(filters)
    } catch (err) {
      setError(err)
    }
  }

  async function handleExportPdf() {
    setError(null)
    setPdfExporting(true)
    try {
      await downloadReportPdf(filters)
    } catch (err) {
      setError(err)
    } finally {
      setPdfExporting(false)
    }
  }

  const rows = data?.report.rows || []
  const counts = STATUSES.map((status) => ({
    status,
    count: rows.filter((row) => row.status === status).length,
  }))

  return (
    <section className="page">
      <PageHeader
        eyebrow="Reporting"
        title="Reports"
        description="Preview current results and export a CSV or PDF snapshot for stakeholders."
        actions={
          <>
            <button type="button" className="button secondary" onClick={reload}>
              <RefreshCw size={15} />
              Refresh
            </button>
            <button type="button" className="button primary" onClick={handleExport}>
              <Download size={15} />
              Export CSV
            </button>
            <button
              type="button"
              className="button secondary"
              onClick={handleExportPdf}
              disabled={pdfExporting || loading || rows.length === 0}
            >
              <FileText size={15} />
              {pdfExporting ? 'Generating…' : 'Export PDF'}
            </button>
          </>
        }
      />

      {error && <div className="alert error">{error.message}</div>}

      <div className="toolbar">
        <div className="field compact">
          <label htmlFor="report-cycle">Cycle</label>
          <select id="report-cycle" value={filters.cycleId} onChange={(event) => setField('cycleId', event.target.value)}>
            <option value="">All cycles</option>
            {cycles.map((cycle) => (
              <option key={cycle.id} value={cycle.id}>
                {cycle.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field compact">
          <label htmlFor="report-category">Category</label>
          <select
            id="report-category"
            value={filters.categoryId}
            onChange={(event) => setField('categoryId', event.target.value)}
          >
            <option value="">All categories</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field compact">
          <label htmlFor="report-status">Status</label>
          <select id="report-status" value={filters.status} onChange={(event) => setField('status', event.target.value)}>
            <option value="">All statuses</option>
            {STATUSES.map((status) => (
              <option key={status} value={status}>
                {status.replaceAll('_', ' ')}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="stat-grid">
        <MetricCard
          title="Rows in report"
          value={rows.length}
          meta="Current filters"
          icon={<FileBarChart size={17} />}
        />
        <MetricCard
          title="On track"
          value={counts[0].count}
          meta="Healthy"
          tone="positive"
          icon={<FileBarChart size={17} />}
        />
        <MetricCard
          title="Needs attention"
          value={counts[1].count + counts[2].count}
          meta="At risk / off track"
          tone="warning"
          icon={<FileBarChart size={17} />}
        />
        <MetricCard
          title="Weighted achievement"
          value={`${data?.dashboard.weightedAchievement ?? '—'}%`}
          meta="Scope total"
          tone="accent"
          icon={<FileBarChart size={17} />}
        />
      </div>

      <div className="table-wrap top-gap">
        <table className="data-table">
          <thead>
            <tr>
              <th>KPI</th>
              <th>Cycle</th>
              <th>Category</th>
              <th>Target</th>
              <th>Actual</th>
              <th>Expected</th>
              <th>Status</th>
              <th>Owners</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row, index) => (
              <tr key={`${row.kpiName}-${index}`}>
                <td>{row.kpiName}</td>
                <td>{row.cycleName}</td>
                <td>{row.categoryName}</td>
                <td>{row.target}</td>
                <td>{row.actualRate || '—'}</td>
                <td>{row.expectedRate}%</td>
                <td>
                  <StatusBadge status={row.status} />
                </td>
                <td>{row.owners}</td>
              </tr>
            ))}
            {rows.length === 0 && !loading && (
              <tr>
                <td colSpan={8} className="empty-state">
                  <EmptyState title="No rows" message="No KPIs match these filters." />
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
    </section>
  )
}
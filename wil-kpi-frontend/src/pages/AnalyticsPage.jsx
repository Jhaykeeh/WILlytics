import {
  BarChart3,
  RefreshCw,
  Target,
  TrendingDown,
  TrendingUp,
} from 'lucide-react'
import { useState } from 'react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { getMonitoring, getMonitoringHistory } from '../api/system'
import ChartCard from '../components/ChartCard'
import EmptyState from '../components/EmptyState'
import MetricCard from '../components/MetricCard'
import PageHeader from '../components/PageHeader'
import ProgressBar from '../components/ProgressBar'
import StatusBadge from '../components/StatusBadge'
import useApiData from '../hooks/useApiData'
import useMetadata from '../hooks/useMetadata'

function average(values) {
  const numbers = values.filter((value) => value != null).map(Number)
  if (numbers.length === 0) return 0
  return Math.round(numbers.reduce((sum, value) => sum + value, 0) / numbers.length)
}

function shortName(name, max = 16) {
  return name.length > max ? `${name.slice(0, max - 1)}…` : name
}

export default function AnalyticsPage() {
  const { cycles, categories } = useMetadata()
  const [filters, setFilters] = useState({ cycleId: '', categoryId: '' })
  const monitoringState = useApiData(() => getMonitoring(), [])
  const historyState = useApiData(() => getMonitoringHistory({ limit: 200 }), [])

  function setField(name, value) {
    setFilters((current) => ({ ...current, [name]: value }))
  }

  function reloadAll() {
    monitoringState.reload()
    historyState.reload()
  }

  const monitoring = (monitoringState.data || []).filter(
    (item) =>
      (!filters.cycleId || item.cycleId === filters.cycleId) &&
      (!filters.categoryId || item.categoryId === filters.categoryId),
  )
  const allowedIds = new Set(monitoring.map((item) => item.kpiId))
  const history = (historyState.data || [])
    .filter((item) => allowedIds.has(item.kpiId))
    .sort((a, b) => new Date(a.evaluatedAt) - new Date(b.evaluatedAt))

  const grouped = new Map()
  history.forEach((item) => {
    const date = new Date(item.evaluatedAt)
    const key = `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`
    const label = date.toLocaleDateString(undefined, { month: 'short', day: 'numeric' })
    const entry = grouped.get(key) || { key, label, expected: [], actual: [] }
    entry.expected.push(Number(item.expectedRate) || 0)
    entry.actual.push(Number(item.actualRate) || 0)
    grouped.set(key, entry)
  })
  const trendData = [...grouped.values()]
    .sort((a, b) => a.key.localeCompare(b.key))
    .slice(-12)
    .map((entry) => ({
      name: entry.label,
      expected: average(entry.expected),
      actual: average(entry.actual),
    }))

  const categoryMap = new Map()
  monitoring.forEach((item) => {
    const entry = categoryMap.get(item.categoryName) || { expected: [], actual: [] }
    entry.expected.push(Number(item.expectedRate) || 0)
    entry.actual.push(Number(item.actualRate) || 0)
    categoryMap.set(item.categoryName, entry)
  })
  const categoryData = [...categoryMap.entries()].map(([name, entry]) => ({
    name: shortName(name),
    expected: average(entry.expected),
    actual: average(entry.actual),
  }))

  const avgExpected = average(monitoring.map((item) => item.expectedRate))
  const avgActual = average(monitoring.map((item) => item.actualRate))
  const gap = avgExpected - avgActual
  const offTrack = monitoring.filter((item) => item.status === 'OFF_TRACK').length
  const gaps = [...monitoring]
    .filter((item) => item.actualRate != null)
    .sort((a, b) => Number(a.actualRate) - Number(b.actualRate))
    .slice(0, 5)

  const error = monitoringState.error || historyState.error
  const loading = (monitoringState.loading && !monitoringState.data) || (historyState.loading && !historyState.data)

  return (
    <section className="page">
      <PageHeader
        eyebrow="Insights"
        title="Performance Analytics"
        description="Trends, category performance and progress gaps calculated from live KPI data."
        actions={
          <button type="button" className="button secondary" onClick={reloadAll}>
            <RefreshCw size={15} />
            Refresh
          </button>
        }
      />

      {error && <div className="alert error">{error.message}</div>}
      {loading && <div className="route-loading">Loading analytics...</div>}

      <div className="toolbar">
        <div className="field compact">
          <label htmlFor="analytics-cycle">Cycle</label>
          <select id="analytics-cycle" value={filters.cycleId} onChange={(event) => setField('cycleId', event.target.value)}>
            <option value="">All cycles</option>
            {cycles.map((cycle) => (
              <option key={cycle.id} value={cycle.id}>
                {cycle.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field compact">
          <label htmlFor="analytics-category">Category</label>
          <select
            id="analytics-category"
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
      </div>

      <div className="stat-grid">
        <MetricCard title="Average actual" value={`${avgActual}%`} meta="Verified progress" tone="positive" icon={<TrendingUp size={17} />} />
        <MetricCard title="Average expected" value={`${avgExpected}%`} meta="Scheduled pace" icon={<Target size={17} />} />
        <MetricCard title="Average gap" value={`${gap}%`} meta="Expected minus actual" tone={gap > 0 ? 'warning' : 'positive'} icon={<TrendingDown size={17} />} />
        <MetricCard title="Off track" value={offTrack} meta="KPIs" tone="danger" icon={<BarChart3 size={17} />} />
      </div>

      <div className="chart-grid top-gap">
        <ChartCard title="Progress trend" subtitle="Average expected and actual rates by evaluation date.">
          {trendData.length === 0 ? (
            <EmptyState title="No trend data" message="Monitoring history appears after evaluations run." />
          ) : (
            <div className="chart-container">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={trendData} margin={{ top: 8, right: 8, left: -20, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E5E7EB" />
                  <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <Tooltip />
                  <Line type="monotone" dataKey="expected" name="Expected %" stroke="#0B3D2E" strokeWidth={2} dot={false} />
                  <Line type="monotone" dataKey="actual" name="Actual %" stroke="#10B981" strokeWidth={2} dot={false} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>

        <ChartCard title="Category comparison" subtitle="Average rates across the selected scope.">
          {categoryData.length === 0 ? (
            <EmptyState title="No categories" message="Adjust the filters to see category data." />
          ) : (
            <div className="chart-container">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={categoryData} margin={{ top: 8, right: 8, left: -20, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E5E7EB" />
                  <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
                  <Tooltip />
                  <Bar dataKey="expected" name="Expected %" fill="#0B3D2E" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="actual" name="Actual %" fill="#F4B400" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
        </ChartCard>
      </div>

      <div className="card top-gap">
        <div className="card-header">
          <div>
            <h2>Largest performance gaps</h2>
            <p className="muted small-text">Lowest verified actual rates in the selected scope.</p>
          </div>
        </div>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>KPI</th>
                <th>Category</th>
                <th>Status</th>
                <th>Expected</th>
                <th>Actual</th>
                <th>Progress</th>
              </tr>
            </thead>
            <tbody>
              {gaps.map((item) => (
                <tr key={item.kpiId}>
                  <td>{item.kpiName}</td>
                  <td>{item.categoryName}</td>
                  <td>
                    <StatusBadge status={item.status} />
                  </td>
                  <td className="numeric">{item.expectedRate}%</td>
                  <td className="numeric">{item.actualRate}%</td>
                  <td style={{ minWidth: 140 }}>
                    <ProgressBar
                      value={item.actualRate}
                      tone={item.status === 'OFF_TRACK' ? 'danger' : item.status === 'AT_RISK' ? 'warning' : ''}
                    />
                  </td>
                </tr>
              ))}
              {gaps.length === 0 && (
                <tr>
                  <td colSpan={6} className="empty-state">
                    No verified progress data in this scope.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  )
}

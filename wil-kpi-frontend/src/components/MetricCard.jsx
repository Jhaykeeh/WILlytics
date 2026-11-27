export default function MetricCard({ title, value, meta, icon, tone = '' }) {
  return (
    <div className={`metric-card${tone ? ` ${tone}` : ''}`}>
      <div className="metric-top">
        <span className="metric-icon">{icon}</span>
        {meta && <span className="meta">{meta}</span>}
      </div>
      <span className="metric-title">{title}</span>
      <strong className="metric-value">{value}</strong>
    </div>
  )
}

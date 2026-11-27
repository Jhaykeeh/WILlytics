export default function ChartCard({ title, subtitle, action, children, className = '' }) {
  return (
    <div className={`card${className ? ` ${className}` : ''}`}>
      <div className="card-header">
        <div>
          <h2>{title}</h2>
          {subtitle && <p className="muted small-text">{subtitle}</p>}
        </div>
        {action}
      </div>
      {children}
    </div>
  )
}

export default function ProgressBar({ value, tone = '' }) {
  const number = Number(value) || 0
  const bounded = Math.max(0, Math.min(100, number))
  return (
    <div className="progress-track" role="progressbar" aria-valuenow={bounded} aria-valuemin={0} aria-valuemax={100}>
      <div className={`progress-fill${tone ? ` ${tone}` : ''}`} style={{ width: `${bounded}%` }} />
    </div>
  )
}

export default function EmptyState({ title = 'Nothing to show', message, action }) {
  return (
    <div className="empty-state">
      <strong>{title}</strong>
      {message && <span>{message}</span>}
      {action && <div className="top-gap">{action}</div>}
    </div>
  )
}

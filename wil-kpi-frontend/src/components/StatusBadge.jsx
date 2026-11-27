const STATUS_CLASSES = {
  ON_TRACK: 'status-on-track',
  AT_RISK: 'status-at-risk',
  OFF_TRACK: 'status-off-track',
  NO_DATA: 'status-no-data',
  SUBMITTED: 'status-warning',
  VERIFIED: 'status-verified',
  RETURNED: 'status-returned',
  UNREAD: 'status-unread',
  READ: 'status-read',
  APPROVED: 'status-active',
  IN_PROGRESS: 'status-warning',
  COMPLETED: 'status-completed',
  CANCELLED: 'status-inactive',
}

export default function StatusBadge({ status }) {
  const text = status ? status.replaceAll('_', ' ') : 'UNKNOWN'
  const className = STATUS_CLASSES[status] || 'status-inactive'
  return <span className={`badge ${className}`}>{text}</span>
}

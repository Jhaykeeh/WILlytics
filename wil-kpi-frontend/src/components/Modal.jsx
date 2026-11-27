import { X } from 'lucide-react'

export default function Modal({ title, onClose, children, wide = false, confirm = false }) {
  const className = ['modal', wide ? 'wide' : '', confirm ? 'confirm' : ''].filter(Boolean).join(' ')
  return (
    <div className="modal-backdrop" onMouseDown={onClose}>
      <div
        className={className}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onMouseDown={(event) => event.stopPropagation()}
      >
        <div className="modal-header">
          <h2>{title}</h2>
          <button type="button" className="icon-button" aria-label="Close" onClick={onClose}>
            <X size={16} />
          </button>
        </div>
        {children}
      </div>
    </div>
  )
}

import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { ShieldCheck } from 'lucide-react'

const GEO_LEVELS = ['COUNTRY', 'UNITS', 'SQUADS', 'TERRITORIES', 'FOT']

export default function RoleFormModal({ mode, roleName, onClose }) {
  const [form, setForm] = useState({
    role: mode === 'edit' ? roleName : '',
    geoLevel: '',
    active: true,
  })

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose])

  return createPortal(
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="admin-form-modal is-compact"
        role="dialog"
        aria-modal="true"
        aria-labelledby="admin-role-form-title"
      >
        <header className="admin-form-header">
          <h2 id="admin-role-form-title">{mode === 'add' ? 'Add Role' : 'Edit Role'}</h2>
        </header>

        <div className="admin-form-grid">
          <label className="admin-field">
            <span>
              Role <em aria-hidden="true">*</em>
            </span>
            <input
              type="text"
              value={form.role}
              onChange={(event) => setForm((current) => ({ ...current, role: event.target.value }))}
            />
          </label>

          <label className="admin-field">
            <span>
              Highest geo level access <em aria-hidden="true">*</em>
            </span>
            <select
              value={form.geoLevel}
              onChange={(event) =>
                setForm((current) => ({ ...current, geoLevel: event.target.value }))
              }
            >
              <option value="">Select a level</option>
              {GEO_LEVELS.map((level) => (
                <option key={level} value={level}>
                  {level}
                </option>
              ))}
            </select>
          </label>

          <label className="admin-toggle-row">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(event) =>
                setForm((current) => ({ ...current, active: event.target.checked }))
              }
            />
            <span className="admin-toggle" aria-hidden="true" />
            <span className="admin-toggle-label">Active</span>
          </label>
        </div>

        <p className="admin-form-note">
          <ShieldCheck size={15} aria-hidden="true" />
          Saving is not enabled in this build — roles are managed in the source system.
        </p>

        <footer className="admin-form-footer">
          <button type="button" className="button button-secondary" onClick={onClose}>
            Cancel
          </button>
          <button
            type="button"
            className="admin-save-button"
            disabled
            title="Managed in the source system"
          >
            Save
          </button>
        </footer>
      </section>
    </div>,
    document.body,
  )
}

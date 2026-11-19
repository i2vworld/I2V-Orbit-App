import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { adminApi } from '../../api/client'

const GEO_LEVELS = ['COUNTRY', 'UNITS', 'SQUADS', 'TERRITORIES', 'FOT']

export default function RoleFormModal({ mode, role, onClose, onSaved }) {
  const [form, setForm] = useState({
    role: role?.name || '',
    geoLevel: role?.geoLevel || '',
    active: role ? role.active !== false : true,
  })
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !saving) onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose, saving])

  const handleSave = async () => {
    if (saving) return
    if (!form.role.trim()) {
      setError('Please enter Role Name')
      return
    }
    if (!form.geoLevel) {
      setError('Please select the highest geo level access')
      return
    }

    setSaving(true)
    setError(null)
    const payload = {
      name: form.role.trim(),
      geoLevel: form.geoLevel,
      active: Boolean(form.active),
    }
    try {
      if (mode === 'edit' && role?.id) {
        await adminApi.updateRole(role.id, payload)
      } else {
        await adminApi.createRole(payload)
      }
      onSaved?.()
    } catch (saveError) {
      setError(saveError?.message || 'The role could not be saved.')
      setSaving(false)
    }
  }

  return createPortal(
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !saving) onClose()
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
              onChange={(event) =>
                setForm((current) => ({ ...current, role: event.target.value }))
              }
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

        {error ? (
          <p className="catalog-error-banner" role="alert">
            {error}
          </p>
        ) : null}

        <footer className="admin-form-footer">
          <button type="button" className="button button-secondary" onClick={onClose} disabled={saving}>
            Cancel
          </button>
          <button type="button" className="admin-save-button" onClick={handleSave} disabled={saving}>
            {saving ? 'Saving…' : 'Save'}
          </button>
        </footer>
      </section>
    </div>,
    document.body,
  )
}

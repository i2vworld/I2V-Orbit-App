import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { adminApi } from '../../api/client'

/** Admin → Users lock action: Set password (shows the current password). */
export default function PasswordFormModal({ row, onClose, onSaved }) {
  const [password, setPassword] = useState(row.password || '')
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
    if (!password.trim()) {
      setError('Please enter Password')
      return
    }
    setSaving(true)
    setError(null)
    try {
      await adminApi.resetUserPassword(row.key, password.trim())
      onSaved?.()
    } catch (saveError) {
      setError(saveError?.message || 'The password could not be saved.')
      setSaving(false)
    }
  }

  return createPortal(
    <div
      className="modal-backdrop catalog-modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !saving) onClose()
      }}
    >
      <section
        className="catalog-modal is-password"
        role="dialog"
        aria-modal="true"
        aria-labelledby="password-modal-title"
      >
        <h2 id="password-modal-title" className="catalog-modal-title">
          Set password
        </h2>

        <div className="catalog-modal-fields">
          <label className="catalog-field is-grow">
            <span className="catalog-field-label">Username</span>
            <input type="text" value={row.userId || ''} readOnly />
          </label>
          <label className="catalog-field is-grow">
            <span className="catalog-field-label">Password</span>
            <input
              type="text"
              value={password}
              autoFocus
              onChange={(event) => {
                setPassword(event.target.value)
                setError(null)
              }}
            />
          </label>
        </div>

        {error ? (
          <p className="catalog-error-banner" role="alert">
            {error}
          </p>
        ) : null}

        <div className="catalog-modal-actions">
          <button
            type="button"
            className="catalog-save"
            onClick={handleSave}
            disabled={saving}
          >
            {saving ? 'Saving…' : 'Save'}
          </button>
          <button
            type="button"
            className="catalog-cancel"
            onClick={onClose}
            disabled={saving}
          >
            Cancel
          </button>
        </div>
      </section>
    </div>,
    document.body,
  )
}

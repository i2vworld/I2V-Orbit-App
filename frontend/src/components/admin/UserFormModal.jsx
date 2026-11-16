import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { ShieldCheck } from 'lucide-react'

function Field({ label, required, type = 'text', value, onChange, placeholder }) {
  return (
    <label className="admin-field">
      <span>
        {label} {required ? <em aria-hidden="true">*</em> : null}
      </span>
      <input
        type={type}
        value={value}
        placeholder={placeholder || ''}
        onChange={onChange}
        required={required}
      />
    </label>
  )
}

export default function UserFormModal({ mode, row, roles, onClose }) {
  const [form, setForm] = useState(() => ({
    firstName: mode === 'edit' && row ? row.name : '',
    lastName: '',
    mobile: '',
    doj: '',
    greythr: '',
    resign: '',
    roleName: mode === 'edit' && row && row.role !== '—' ? row.role : '',
    userName: mode === 'edit' && row ? row.userId : '',
    password: '',
    active: mode === 'edit' && row ? row.active : true,
  }))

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

  const update = (key) => (event) =>
    setForm((current) => ({
      ...current,
      [key]: event.target.type === 'checkbox' ? event.target.checked : event.target.value,
    }))

  return createPortal(
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="admin-form-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="admin-user-form-title"
      >
        <header className="admin-form-header">
          <h2 id="admin-user-form-title">{mode === 'add' ? 'Add User' : 'Edit User'}</h2>
        </header>

        <div className="admin-form-grid">
          <Field
            label="First name"
            required
            value={form.firstName}
            onChange={update('firstName')}
          />
          <Field
            label="Last name"
            required
            value={form.lastName}
            onChange={update('lastName')}
          />
          <Field label="Mobile" required value={form.mobile} onChange={update('mobile')} />
          <Field
            label="Date of joining"
            type="date"
            value={form.doj}
            onChange={update('doj')}
          />

          <Field label="Greyt HR" value={form.greythr} onChange={update('greythr')} />
          <Field
            label="Date of resign"
            type="date"
            value={form.resign}
            onChange={update('resign')}
          />

          <label className="admin-field">
            <span>
              Role name <em aria-hidden="true">*</em>
            </span>
            <select value={form.roleName} onChange={update('roleName')}>
              <option value="">Select a role</option>
              {roles.map((role) => (
                <option key={role} value={role}>
                  {role}
                </option>
              ))}
            </select>
          </label>

          <Field
            label="User name"
            required
            value={form.userName}
            onChange={update('userName')}
          />

          <Field
            label="Password"
            type="password"
            value={form.password}
            onChange={update('password')}
          />

          <label className="admin-toggle-row">
            <input
              type="checkbox"
              checked={form.active}
              onChange={update('active')}
            />
            <span className="admin-toggle" aria-hidden="true" />
            <span className="admin-toggle-label">Active</span>
          </label>
        </div>

        <p className="admin-form-note">
          <ShieldCheck size={15} aria-hidden="true" />
          Saving is not enabled in this build — accounts are managed in the source system.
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

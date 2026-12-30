import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { adminApi } from '../../api/client'

function Field({
  label,
  required,
  type = 'text',
  value,
  onChange,
  placeholder,
  name,
  autoComplete = 'off',
  readOnly = false,
  onFocus,
}) {
  return (
    <label className="admin-field">
      <span>
        {label} {required ? <em aria-hidden="true">*</em> : null}
      </span>
      <input
        type={type}
        name={name}
        value={value}
        placeholder={placeholder || ''}
        onChange={onChange}
        onFocus={onFocus}
        required={required}
        autoComplete={autoComplete}
        readOnly={readOnly}
        spellCheck={false}
      />
    </label>
  )
}

/** dd-MM-yyyy (API display) → yyyy-MM-dd (date input). */
function toInputDate(display) {
  if (!display || display === '—') return ''
  const match = /^(\d{2})-(\d{2})-(\d{4})$/.exec(display)
  return match ? `${match[3]}-${match[2]}-${match[1]}` : ''
}

const clean = (value) => (value && value !== '—' ? value : '')

export default function UserFormModal({ mode, row, roles, geoOptions = {}, onClose, onSaved }) {
  const [form, setForm] = useState(() => ({
    firstName: clean(row?.name),
    lastName: clean(row?.lastName),
    mobile: clean(row?.mobile),
    doj: toInputDate(row?.doj),
    greythr: clean(row?.greythr),
    resign: toInputDate(row?.resign),
    roleName: clean(row?.role),
    userName: clean(row?.userId),
    version: clean(row?.version),
    password: '',
    active: row ? Boolean(row.active) : true,
    unitName: clean(row?.unitName),
    squadName: clean(row?.squadName),
    territoryName: clean(row?.territoryName),
    fotName: clean(row?.fotName),
  }))
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)
  // Keep the credential fields non-writable until the admin focuses them so
  // browser password managers cannot inject the signed-in admin's saved
  // username/password into a new-user form on the same origin.
  const [credentialUnlocked, setCredentialUnlocked] = useState(false)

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

  const update = (key) => (event) =>
    setForm((current) => ({
      ...current,
      [key]: event.target.type === 'checkbox' ? event.target.checked : event.target.value,
    }))

  const updateGeo = (key) => (event) => {
    const value = event.target.value
    setForm((current) => {
      const next = { ...current, [key]: value }
      if (key === 'unitName') {
        next.squadName = ''
        next.territoryName = ''
        next.fotName = ''
      } else if (key === 'squadName') {
        next.territoryName = ''
        next.fotName = ''
      } else if (key === 'territoryName') {
        next.fotName = ''
      }
      return next
    })
  }

  const geoChoices = (level, parent, current) => {
    const names = (geoOptions[level] || [])
      .filter((option) => !parent || option.parent === parent)
      .filter((option) => option.active !== false || option.name === current)
      .map((option) => option.name)
      .filter(Boolean)
    const unique = [...new Set(names)]
    if (current && !unique.includes(current)) unique.unshift(current)
    return unique
  }

  const handleSave = async () => {
    if (saving) return
    const required = [
      ['userName', 'Please enter User Name'],
      ['firstName', 'Please enter First name'],
      ['lastName', 'Please enter Last name'],
      ['mobile', 'Please enter Mobile'],
      ['roleName', 'Please select a Role'],
    ]
    for (const [key, message] of required) {
      if (!String(form[key] || '').trim()) {
        setError(message)
        return
      }
    }

    setSaving(true)
    setError(null)
    const payload = {
      userName: form.userName.trim(),
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      mobile: form.mobile.trim(),
      role: form.roleName,
      version: form.version.trim(),
      doj: form.doj,
      resignDate: form.resign,
      greytHR: form.greythr.trim(),
      password: form.password,
      active: Boolean(form.active),
      unitName: form.unitName,
      squadName: form.squadName,
      territoryName: form.territoryName,
      fotName: form.fotName,
    }
    try {
      if (mode === 'edit' && row) {
        await adminApi.updateUser(row.key, payload)
      } else {
        await adminApi.createUser(payload)
      }
      onSaved?.()
    } catch (saveError) {
      setError(saveError?.message || 'The user could not be saved.')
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
        className="admin-form-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="admin-user-form-title"
      >
        <header className="admin-form-header">
          <h2 id="admin-user-form-title">{mode === 'add' ? 'Add User' : 'Edit User'}</h2>
        </header>

        <div className="admin-form-grid">
          <Field label="First name" required value={form.firstName} onChange={update('firstName')} />
          <Field label="Last name" required value={form.lastName} onChange={update('lastName')} />
          <Field label="Mobile" required value={form.mobile} onChange={update('mobile')} />
          <Field label="Date of joining" type="date" value={form.doj} onChange={update('doj')} />

          <Field label="Greyt HR" value={form.greythr} onChange={update('greythr')} />
          <Field label="Date of resign" type="date" value={form.resign} onChange={update('resign')} />
          <Field label="App version" value={form.version} onChange={update('version')} />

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

          <label className="admin-field">
            <span>Unit</span>
            <select value={form.unitName} onChange={updateGeo('unitName')}>
              <option value="">Select unit</option>
              {geoChoices('units', '', form.unitName).map((name) => (
                <option key={name} value={name}>{name}</option>
              ))}
            </select>
          </label>

          <label className="admin-field">
            <span>Squad</span>
            <select value={form.squadName} onChange={updateGeo('squadName')}>
              <option value="">Select squad</option>
              {geoChoices('squads', form.unitName, form.squadName).map((name) => (
                <option key={name} value={name}>{name}</option>
              ))}
            </select>
          </label>

          <label className="admin-field">
            <span>Territory</span>
            <select value={form.territoryName} onChange={updateGeo('territoryName')}>
              <option value="">Select territory</option>
              {geoChoices('territories', form.squadName, form.territoryName).map((name) => (
                <option key={name} value={name}>{name}</option>
              ))}
            </select>
          </label>

          <label className="admin-field">
            <span>FOT</span>
            <select value={form.fotName} onChange={updateGeo('fotName')}>
              <option value="">Select FOT</option>
              {geoChoices('fots', form.territoryName, form.fotName).map((name) => (
                <option key={name} value={name}>{name}</option>
              ))}
            </select>
          </label>

          <Field
            label="User name"
            required
            value={form.userName}
            onChange={update('userName')}
            name={mode === 'add' ? 'new_user_login' : 'edit_user_login'}
            autoComplete="off"
            readOnly={!credentialUnlocked}
            onFocus={() => setCredentialUnlocked(true)}
          />

          <Field
            label={mode === 'edit' ? 'Password (leave blank to keep)' : 'Password'}
            type="password"
            value={form.password}
            onChange={update('password')}
            name={mode === 'add' ? 'new_user_password' : 'edit_user_password'}
            autoComplete="new-password"
            readOnly={!credentialUnlocked}
            onFocus={() => setCredentialUnlocked(true)}
          />

          <label className="admin-toggle-row">
            <input type="checkbox" checked={form.active} onChange={update('active')} />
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

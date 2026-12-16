import { useEffect, useMemo, useState } from 'react'
import { createPortal } from 'react-dom'
import { LoaderCircle } from 'lucide-react'

export default function FeatureFormModal({
  mode,
  row,
  tenants = [],
  modules = [],
  onSubmit,
  onClose,
}) {
  const initialTenantId = row?.tenantId || ''
  const [values, setValues] = useState({
    tenantId: initialTenantId,
    moduleName: row?.parent || '',
    featureName: row?.name || '',
    active: row ? Boolean(row.active) : true,
    code: row?.code || '',
  })
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [apiError, setApiError] = useState(null)

  const tenantModules = useMemo(
    () =>
      modules.filter(
        (module) => !values.tenantId || module.tenantId === values.tenantId,
      ),
    [modules, values.tenantId],
  )
  const moduleNames = useMemo(
    () =>
      [...new Set(tenantModules.map((module) => module.name).filter(Boolean))].sort(
        (a, b) => a.localeCompare(b),
      ),
    [tenantModules],
  )

  useEffect(() => {
    const handleKeyDown = (event) => {
      if (event.key === 'Escape' && !submitting) onClose()
    }
    window.addEventListener('keydown', handleKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', handleKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose, submitting])

  const setValue = (key, value) => {
    setValues((current) => {
      const next = { ...current, [key]: value }
      if (key === 'tenantId') {
        const allowed = new Set(
          modules
            .filter((module) => !value || module.tenantId === value)
            .map((module) => module.name)
            .filter(Boolean),
        )
        if (next.moduleName && !allowed.has(next.moduleName)) {
          next.moduleName = ''
        }
      }
      return next
    })
    setApiError(null)
    setErrors((current) => {
      if (!current[key]) return current
      const next = { ...current }
      delete next[key]
      return next
    })
  }

  const handleSave = async () => {
    if (submitting) return
    const nextErrors = {}
    if (!values.tenantId) nextErrors.tenantId = 'Please choose a tenant'
    if (!values.moduleName) nextErrors.moduleName = 'Please choose a module'
    if (!values.featureName.trim()) nextErrors.featureName = 'Please enter a feature name'
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return

    setSubmitting(true)
    setApiError(null)
    try {
      await onSubmit({
        tenantId: values.tenantId,
        parent: values.moduleName,
        name: values.featureName.trim(),
        code: values.code,
        active: Boolean(values.active),
      })
    } catch (error) {
      setApiError(error?.message || 'The feature could not be saved.')
    } finally {
      setSubmitting(false)
    }
  }

  return createPortal(
    <div
      className="ga-modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose()
      }}
    >
      <section
        className="ga-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ga-feature-modal-title"
      >
        <h2 id="ga-feature-modal-title">{mode === 'edit' ? 'Edit Features' : 'Add Features'}</h2>

        <div className="ga-modal-fields">
          <label className={`ga-modal-field ${errors.tenantId ? 'has-error' : ''}`}>
            <span>
              Choose tenant <em>*</em>
            </span>
            <select
              value={values.tenantId}
              onChange={(event) => setValue('tenantId', event.target.value)}
              disabled={submitting}
            >
              <option value="">Choose tenant</option>
              {tenants.map((tenant) => (
                <option key={tenant.tenantId} value={tenant.tenantId}>
                  {tenant.tenantName}
                </option>
              ))}
            </select>
            {errors.tenantId ? <small>{errors.tenantId}</small> : null}
          </label>

          <label className={`ga-modal-field ${errors.moduleName ? 'has-error' : ''}`}>
            <span>
              Choose module <em>*</em>
            </span>
            <select
              value={values.moduleName}
              onChange={(event) => setValue('moduleName', event.target.value)}
              disabled={submitting || !values.tenantId}
            >
              <option value="">Choose module</option>
              {moduleNames.map((name) => (
                <option key={name} value={name}>
                  {name}
                </option>
              ))}
            </select>
            {errors.moduleName ? <small>{errors.moduleName}</small> : null}
          </label>

          <label className={`ga-modal-field ${errors.featureName ? 'has-error' : ''}`}>
            <span>
              Feature name <em>*</em>
            </span>
            <input
              type="text"
              value={values.featureName}
              onChange={(event) => setValue('featureName', event.target.value)}
              disabled={submitting}
              autoFocus
            />
            {errors.featureName ? <small>{errors.featureName}</small> : null}
          </label>

          <label className="ga-modal-toggle-row">
            <button
              type="button"
              role="switch"
              aria-checked={values.active}
              className={`ga-toggle ${values.active ? 'is-on' : ''}`}
              onClick={() => setValue('active', !values.active)}
              disabled={submitting}
            >
              <span />
            </button>
            <span>Active</span>
          </label>
        </div>

        {apiError ? (
          <p className="ga-modal-error" role="alert">
            {apiError}
          </p>
        ) : null}

        <div className="ga-modal-actions">
          <button
            type="button"
            className="ga-modal-save"
            onClick={handleSave}
            disabled={submitting}
          >
            {submitting ? <LoaderCircle size={16} className="is-spinning" /> : null}
            {submitting ? 'Saving...' : 'Save'}
          </button>
          <button
            type="button"
            className="ga-modal-cancel"
            onClick={onClose}
            disabled={submitting}
          >
            Cancel
          </button>
        </div>
      </section>
    </div>,
    document.body,
  )
}

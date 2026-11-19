import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'

/**
 * Reference-styled catalog form: underline inputs, red required asterisks,
 * inline validation, pink Active toggle, red Save / white Cancel.
 *
 * onSubmit(values) performs the real API write; the parent closes the modal
 * and reloads the table when the promise resolves. API errors (validation
 * messages from the backend) are shown inside the modal.
 */
export default function CatalogFormModal({
  title,
  fields,
  initialValues = {},
  onSubmit,
  onClose,
}) {
  const [values, setValues] = useState(initialValues)
  const [errors, setErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [apiError, setApiError] = useState(null)

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape' && !submitting) onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose, submitting])

  const setValue = (key, value) => {
    setValues((current) => ({ ...current, [key]: value }))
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
    fields.forEach((field) => {
      if (field.type === 'toggle' || !field.required) return
      const value = values[field.key]
      if (value === undefined || value === null || String(value).trim() === '') {
        nextErrors[field.key] =
          field.errorMessage || `Please enter ${field.label}`
      }
    })
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return

    setSubmitting(true)
    setApiError(null)
    try {
      await onSubmit?.(values)
    } catch (error) {
      setApiError(error?.message || 'The record could not be saved.')
    } finally {
      setSubmitting(false)
    }
  }

  return createPortal(
    <div
      className="modal-backdrop catalog-modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose()
      }}
    >
      <section
        className="catalog-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="catalog-modal-title"
      >
        <h2 id="catalog-modal-title" className="catalog-modal-title">
          {title}
        </h2>

        <div className="catalog-modal-fields">
          {fields.map((field) => {
            if (field.type === 'toggle') {
              const on = Boolean(values[field.key])
              return (
                <label key={field.key} className="catalog-toggle-field">
                  <button
                    type="button"
                    role="switch"
                    aria-checked={on}
                    className={`catalog-toggle ${on ? 'is-on' : ''}`}
                    onClick={() => setValue(field.key, !on)}
                  >
                    <span className="catalog-toggle-knob" />
                  </button>
                  <span>{field.label}</span>
                </label>
              )
            }

            return (
              <label
                key={field.key}
                className={`catalog-field ${errors[field.key] ? 'has-error' : ''} ${
                  field.grow ? 'is-grow' : ''
                }`}
              >
                <span className="catalog-field-label">
                  {field.label}
                  {field.required ? <em>*</em> : null}
                </span>
                {field.type === 'select' ? (
                  <select
                    value={values[field.key] || ''}
                    onChange={(event) => setValue(field.key, event.target.value)}
                  >
                    <option value="">{field.placeholder || 'Select'}</option>
                    {(field.options || []).map((option) => (
                      <option key={option} value={option}>
                        {option}
                      </option>
                    ))}
                  </select>
                ) : (
                  <input
                    type="text"
                    value={values[field.key] || ''}
                    placeholder={field.placeholder || ''}
                    onChange={(event) => setValue(field.key, event.target.value)}
                  />
                )}
                {errors[field.key] ? (
                  <span className="catalog-field-error">{errors[field.key]}</span>
                ) : null}
              </label>
            )
          })}
        </div>

        {apiError ? (
          <p className="catalog-error-banner" role="alert">
            {apiError}
          </p>
        ) : null}

        <div className="catalog-modal-actions">
          <button
            type="button"
            className="catalog-save"
            onClick={handleSave}
            disabled={submitting}
          >
            {submitting ? 'Saving…' : 'Save'}
          </button>
          <button
            type="button"
            className="catalog-cancel"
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

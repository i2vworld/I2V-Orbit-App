import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { Package, X } from 'lucide-react'
import { formatDate, formatLocalIsoDate } from '../utils/format'

export default function SupplyRequestModal({ onClose, onSubmit }) {
  const [values, setValues] = useState({
    requestDate: formatLocalIsoDate(),
    squad: '',
    suppliesType: '',
    brand: '',
    totalQty: '1',
  })
  const [errors, setErrors] = useState({})
  const [apiError, setApiError] = useState('')
  const [submitting, setSubmitting] = useState(false)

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
    setApiError('')
    setErrors((current) => {
      if (!current[key]) return current
      const next = { ...current }
      delete next[key]
      return next
    })
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (submitting) return
    const nextErrors = {}
    if (!values.requestDate) nextErrors.requestDate = 'Please choose a request date.'
    if (!values.squad.trim()) nextErrors.squad = 'Please enter a squad.'
    if (!values.suppliesType.trim()) nextErrors.suppliesType = 'Please enter a supplies type.'
    const quantity = Number(values.totalQty)
    if (!Number.isInteger(quantity) || quantity < 1) {
      nextErrors.totalQty = 'Enter a whole quantity greater than zero.'
    }
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return

    setSubmitting(true)
    setApiError('')
    try {
      await onSubmit({
        requestDate: values.requestDate,
        squad: values.squad.trim(),
        suppliesType: values.suppliesType.trim(),
        brand: values.brand.trim() || null,
        totalQty: quantity,
      })
      onClose()
    } catch (error) {
      setApiError(error?.message || 'The supply request could not be saved.')
    } finally {
      setSubmitting(false)
    }
  }

  return createPortal(
    <div
      className="modal-backdrop supplies-modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !submitting) onClose()
      }}
    >
      <section
        className="supplies-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="supply-request-modal-title"
      >
        <header className="supplies-modal-head">
          <div className="supplies-modal-title-wrap">
            <span className="supplies-modal-icon" aria-hidden="true"><Package size={19} /></span>
            <div>
              <span className="eyebrow">HO Supplies</span>
              <h2 id="supply-request-modal-title">Add Request Supplies</h2>
            </div>
          </div>
          <button
            type="button"
            className="icon-button"
            onClick={onClose}
            disabled={submitting}
            aria-label="Close add request form"
          >
            <X size={17} />
          </button>
        </header>

        <form onSubmit={handleSubmit}>
          <div className="supplies-modal-body">
            <label className={`supplies-form-field ${errors.requestDate ? 'has-error' : ''}`}>
              <span>Date <b>*</b></span>
              <input
                type="date"
                value={values.requestDate}
                onChange={(event) => setValue('requestDate', event.target.value)}
                disabled={submitting}
              />
              {errors.requestDate && <small>{errors.requestDate}</small>}
            </label>

            <label className={`supplies-form-field ${errors.squad ? 'has-error' : ''}`}>
              <span>Squad <b>*</b></span>
              <input
                type="text"
                value={values.squad}
                onChange={(event) => setValue('squad', event.target.value)}
                placeholder="e.g. ANANTHAPUR"
                maxLength={120}
                disabled={submitting}
                autoFocus
              />
              {errors.squad && <small>{errors.squad}</small>}
            </label>

            <label className={`supplies-form-field is-wide ${errors.suppliesType ? 'has-error' : ''}`}>
              <span>Supplies type <b>*</b></span>
              <input
                type="text"
                value={values.suppliesType}
                onChange={(event) => setValue('suppliesType', event.target.value)}
                placeholder="e.g. Banner, Flex, Standee"
                maxLength={160}
                disabled={submitting}
              />
              {errors.suppliesType && <small>{errors.suppliesType}</small>}
            </label>

            <label className="supplies-form-field">
              <span>Brand</span>
              <input
                type="text"
                value={values.brand}
                onChange={(event) => setValue('brand', event.target.value)}
                placeholder="Optional"
                maxLength={120}
                disabled={submitting}
              />
            </label>

            <label className={`supplies-form-field ${errors.totalQty ? 'has-error' : ''}`}>
              <span>Total qty <b>*</b></span>
              <input
                type="number"
                min="1"
                step="1"
                value={values.totalQty}
                onChange={(event) => setValue('totalQty', event.target.value)}
                disabled={submitting}
              />
              {errors.totalQty && <small>{errors.totalQty}</small>}
            </label>
          </div>

          {apiError ? <p className="supplies-form-error" role="alert">{apiError}</p> : null}

          <footer className="supplies-modal-foot">
            <span><b>*</b> Required fields</span>
            <div>
              <button
                type="button"
                className="button button-secondary"
                onClick={onClose}
                disabled={submitting}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="button button-primary"
                disabled={submitting}
                aria-busy={submitting}
              >
                {submitting ? 'Saving...' : 'Save Request'}
              </button>
            </div>
          </footer>
        </form>
      </section>
    </div>,
    document.body,
  )
}

export function SupplyRequestDetailModal({ request, onClose }) {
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
      className="modal-backdrop supplies-modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="supplies-modal supplies-detail-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="supply-request-detail-title"
      >
        <header className="supplies-modal-head">
          <div className="supplies-modal-title-wrap">
            <span className="supplies-modal-icon" aria-hidden="true"><Package size={19} /></span>
            <div>
              <span className="eyebrow">Request Supplies</span>
              <h2 id="supply-request-detail-title">Request #{request.id}</h2>
            </div>
          </div>
          <button
            type="button"
            className="icon-button"
            onClick={onClose}
            aria-label="Close request details"
          >
            <X size={17} />
          </button>
        </header>

        <div className="supplies-detail-grid">
          <div><span>Date</span><strong>{formatDate(request.requestDate)}</strong></div>
          <div><span>Squad</span><strong>{request.squad}</strong></div>
          <div className="is-wide"><span>Supplies type</span><strong>{request.suppliesType}</strong></div>
          <div><span>Brand</span><strong>{request.brand || '—'}</strong></div>
          <div><span>Total qty</span><strong>{request.totalQty} qty</strong></div>
          <div><span>Status</span><strong><i className="supplies-status-pill">{request.status || 'Pending'}</i></strong></div>
          <div><span>Requested by</span><strong>{request.requestedBy || '—'}</strong></div>
        </div>

        <footer className="supplies-modal-foot">
          <span>Read-only request details</span>
          <div>
            <button type="button" className="button button-secondary" onClick={onClose}>
              Close
            </button>
          </div>
        </footer>
      </section>
    </div>,
    document.body,
  )
}

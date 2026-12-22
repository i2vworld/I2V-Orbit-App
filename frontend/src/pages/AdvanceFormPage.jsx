import { useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowLeft,
  CalendarDays,
  CheckCircle2,
  Circle,
  FileText,
  Paperclip,
  Save,
  Send,
  Upload,
  Wallet,
  X,
} from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import ErrorState from '../components/ErrorState'
import { advancesApi } from '../api/client'
import { canCreateAdvances } from '../auth/roles'
import { useAuth } from '../context/AuthContext'
import { useApiQuery } from '../hooks/useApiQuery'
import {
  ADVANCE_FILE_ACCEPT,
  MAX_ADVANCE_FILES,
  fileSizeLabel,
  validateAdvanceFiles,
} from '../utils/advances'
import { formatLocalIsoDate } from '../utils/format'
import '../styles-advances.css'

const EMPTY_FORM = {
  title: '',
  fotId: '',
  purpose: '',
  startDate: '',
  endDate: '',
  requestedAmount: '',
}

function locationLabel(location) {
  return [location.fotName, location.territoryName, location.squadName, location.unitName]
    .filter(Boolean)
    .join(' · ')
}

export default function AdvanceFormPage() {
  const { id } = useParams()
  const editing = Boolean(id)
  const navigate = useNavigate()
  const { user } = useAuth()
  const canCreate = canCreateAdvances(user?.role)
  const [form, setForm] = useState(EMPTY_FORM)
  const [newFiles, setNewFiles] = useState([])
  const [existingFiles, setExistingFiles] = useState([])
  const [keepAttachmentIds, setKeepAttachmentIds] = useState([])
  const [formError, setFormError] = useState('')
  const [fileError, setFileError] = useState('')
  const [saving, setSaving] = useState(null)
  const [prefilled, setPrefilled] = useState(false)
  const fileInputRef = useRef(null)

  const locationsQuery = useApiQuery(
    (signal) => advancesApi.locations(signal),
    [],
    { enabled: !editing || canCreate, globalLoading: false },
  )
  const detailQuery = useApiQuery(
    (signal) => advancesApi.detail(id, signal),
    [id],
    { enabled: editing, globalLoading: false },
  )
  const detail = detailQuery.data

  useEffect(() => {
    if (!editing || !detail || prefilled) return
    setForm({
      title: detail.title || '',
      fotId: detail.fotId || '',
      purpose: detail.purpose || '',
      startDate: detail.startDate || '',
      endDate: detail.endDate || '',
      requestedAmount: detail.requestedAmount !== null && detail.requestedAmount !== undefined
        ? String(detail.requestedAmount)
        : '',
    })
    setExistingFiles(detail.attachments || [])
    setKeepAttachmentIds((detail.attachments || []).map((file) => file.id))
    setPrefilled(true)
  }, [detail, editing, prefilled])

  const locations = locationsQuery.data || []
  const selectedLocation = locations.find((location) => location.id === form.fotId)
  const keptExisting = useMemo(
    () => existingFiles.filter((file) => keepAttachmentIds.includes(file.id)),
    [existingFiles, keepAttachmentIds],
  )
  const attachmentCount = keptExisting.length + newFiles.length

  const readiness = useMemo(() => {
    const amount = Number(form.requestedAmount)
    const datesReady = Boolean(form.startDate && form.endDate && form.endDate >= form.startDate)
    return [
      { key: 'title', label: 'Event title', ready: Boolean(form.title.trim()) },
      { key: 'fot', label: 'FOT', ready: Boolean(form.fotId) },
      { key: 'purpose', label: 'Purpose', ready: Boolean(form.purpose.trim()) },
      { key: 'dates', label: 'Start and end dates', ready: datesReady },
      { key: 'amount', label: 'Requested amount', ready: Number.isFinite(amount) && amount > 0 },
      { key: 'mail', label: 'Approval mail screenshot', ready: attachmentCount > 0 },
    ]
  }, [form, attachmentCount])
  const readyCount = readiness.filter((item) => item.ready).length

  const updateField = (field, value) => {
    setForm((current) => ({ ...current, [field]: value }))
    if (formError) setFormError('')
  }

  if (!editing && !canCreate) {
    return (
      <div className="adv-page">
        <section className="adv-message-card">
          <h1>New advance event</h1>
          <p>Only Operations Managers can raise an advance event. Finance handles disbursement and closing.</p>
          <Link to="/advances" className="adv-btn adv-btn-primary">Back to advances</Link>
        </section>
      </div>
    )
  }

  if (editing && detailQuery.error) {
    return (
      <div className="adv-page">
        <ErrorState
          error={detailQuery.error}
          onRetry={detailQuery.reload}
          title="Unable to load this advance event"
        />
      </div>
    )
  }

  if (editing && !detail) {
    return (
      <div className="adv-page">
        <div className="adv-loading-panel" role="status">
          <span className="adv-spinner" /> Loading advance event…
        </div>
      </div>
    )
  }

  if (editing && detail && !detail.can?.edit) {
    return (
      <div className="adv-page">
        <section className="adv-message-card">
          <h1>This advance event cannot be edited</h1>
          <p>
            Only draft or sent-back events can be edited by the Operations Manager who raised them.
            Current status: <strong>{detail.status}</strong>.
          </p>
          <Link to={`/advances/${detail.id}`} className="adv-btn adv-btn-primary">
            Back to {detail.eventCode}
          </Link>
        </section>
      </div>
    )
  }

  const handleFileChange = (event) => {
    const selected = Array.from(event.target.files || [])
    event.target.value = ''
    if (!selected.length) return
    const error = validateAdvanceFiles(selected, keptExisting.length + newFiles.length)
    if (error) {
      setFileError(error)
      return
    }
    setFileError('')
    setNewFiles((current) => [...current, ...selected])
  }

  const removeNewFile = (index) => {
    setNewFiles((current) => current.filter((_, itemIndex) => itemIndex !== index))
    setFileError('')
  }

  const toggleExistingFile = (fileId, keep) => {
    setKeepAttachmentIds((current) => (
      keep
        ? (current.includes(fileId) ? current : [...current, fileId])
        : current.filter((value) => value !== fileId)
    ))
    setFileError('')
  }

  const validateForm = (submitForApproval) => {
    if (!form.title.trim()) return 'Event title is required.'
    if (!form.fotId) return 'Select the FOT where the event happens.'
    if (!selectedLocation && locations.length > 0) return 'Select a valid FOT.'
    if (!form.purpose.trim()) return 'Purpose is required.'
    if (form.purpose.trim().length > 1000) return 'Purpose must be 1000 characters or fewer.'
    if (!form.startDate) return 'Start date is required.'
    if (!form.endDate) return 'End date is required.'
    if (form.endDate < form.startDate) return 'End date cannot be before the start date.'
    const amount = Number(form.requestedAmount)
    if (!Number.isFinite(amount) || amount <= 0) return 'Enter a requested advance amount greater than zero.'
    const fileErrorValue = validateAdvanceFiles(newFiles, keptExisting.length)
    if (fileErrorValue) return fileErrorValue
    if (keptExisting.length + newFiles.length > MAX_ADVANCE_FILES) {
      return `You can attach up to ${MAX_ADVANCE_FILES} approval mail files.`
    }
    if (submitForApproval && attachmentCount === 0) {
      return 'Add at least one approval mail screenshot (JPG, PNG or PDF) before submitting.'
    }
    return ''
  }

  const handleSave = async (submitForApproval) => {
    const error = validateForm(submitForApproval)
    if (error) {
      setFormError(error)
      return
    }
    setSaving(submitForApproval ? 'submit' : 'draft')
    setFormError('')
    try {
      const payload = {
        title: form.title.trim(),
        fotId: form.fotId,
        purpose: form.purpose.trim(),
        startDate: form.startDate,
        endDate: form.endDate,
        requestedAmount: Number(form.requestedAmount),
        submit: submitForApproval,
        ...(editing ? { keepAttachmentIds } : {}),
      }
      const result = editing
        ? await advancesApi.update(id, { payload, files: newFiles })
        : await advancesApi.create({ payload, files: newFiles })
      navigate(`/advances/${result.id}`, { replace: true })
    } catch (saveError) {
      setFormError(saveError?.message || 'The advance event could not be saved. Please try again.')
    } finally {
      setSaving(null)
    }
  }

  const today = formatLocalIsoDate()

  return (
    <div className="adv-page adv-form-page">
      <header className="adv-form-top">
        <Link to={editing && detail ? `/advances/${detail.id}` : '/advances'} className="adv-back-link">
          <ArrowLeft size={16} /> Event advances
        </Link>
        <span className="adv-kicker"><Wallet size={14} /> {editing ? detail.eventCode : 'New request'}</span>
        <h1>{editing ? 'Edit advance event' : 'New advance event'}</h1>
        <p>
          {editing
            ? 'Update the event details or approval mail, then save or resubmit for approval.'
            : 'Raise a cash advance for a field event and track it through approval, vendor bills and settlement.'}
        </p>
      </header>

      <div className="adv-form-layout">
        <form
          className="adv-form-card"
          onSubmit={(event) => {
            event.preventDefault()
            handleSave(false)
          }}
          noValidate
        >
          {formError ? (
            <div className="adv-alert is-error" role="alert">{formError}</div>
          ) : null}

          <section className="adv-form-section">
            <div className="adv-section-number">1</div>
            <div className="adv-section-head">
              <h2>The event</h2>
              <p>What it is and where it happens.</p>
            </div>
            <label className="adv-form-field" htmlFor="af-title">
              <span>Event title <em>*</em></span>
              <input
                id="af-title"
                type="text"
                maxLength={200}
                value={form.title}
                onChange={(event) => updateField('title', event.target.value)}
                placeholder="e.g. Farmer meeting, Guntur cluster"
              />
            </label>
            <label className="adv-form-field" htmlFor="af-fot">
              <span>FOT <em>*</em></span>
              <select
                id="af-fot"
                value={form.fotId}
                onChange={(event) => updateField('fotId', event.target.value)}
              >
                <option value="">
                  {locationsQuery.loading ? 'Loading FOTs…' : 'Choose the FOT'}
                </option>
                {locations.map((location) => (
                  <option key={location.id} value={location.id}>
                    {locationLabel(location)}
                  </option>
                ))}
              </select>
              {selectedLocation ? (
                <small className="adv-field-hint">
                  {[selectedLocation.territoryName, selectedLocation.squadName, selectedLocation.unitName, selectedLocation.countryName]
                    .filter(Boolean)
                    .join(' · ')}
                </small>
              ) : null}
            </label>
            <label className="adv-form-field" htmlFor="af-purpose">
              <span>Purpose <em>*</em> <small>{form.purpose.length}/1000</small></span>
              <textarea
                id="af-purpose"
                rows={4}
                maxLength={1000}
                value={form.purpose}
                onChange={(event) => updateField('purpose', event.target.value)}
                placeholder="What the advance is for: activities, expected attendance, main costs"
              />
            </label>
          </section>

          <section className="adv-form-section">
            <div className="adv-section-number">2</div>
            <div className="adv-section-head">
              <h2>Dates and amount</h2>
              <p>Vendor payments can only tag activities inside these dates.</p>
            </div>
            <div className="adv-form-grid-2">
              <label className="adv-form-field" htmlFor="af-start">
                <span>Start date <em>*</em></span>
                <div className="adv-input-icon">
                  <CalendarDays size={16} aria-hidden="true" />
                  <input
                    id="af-start"
                    type="date"
                    value={form.startDate}
                    onChange={(event) => updateField('startDate', event.target.value)}
                  />
                </div>
              </label>
              <label className="adv-form-field" htmlFor="af-end">
                <span>End date <em>*</em></span>
                <div className="adv-input-icon">
                  <CalendarDays size={16} aria-hidden="true" />
                  <input
                    id="af-end"
                    type="date"
                    value={form.endDate}
                    min={form.startDate || undefined}
                    onChange={(event) => updateField('endDate', event.target.value)}
                  />
                </div>
              </label>
            </div>
            <label className="adv-form-field" htmlFor="af-amount">
              <span>Requested advance <em>*</em></span>
              <div className="adv-money-input">
                <b>₹</b>
                <input
                  id="af-amount"
                  type="number"
                  min="0"
                  step="0.01"
                  inputMode="decimal"
                  value={form.requestedAmount}
                  onChange={(event) => updateField('requestedAmount', event.target.value)}
                  placeholder="0.00"
                />
              </div>
            </label>
          </section>

          <section className="adv-form-section">
            <div className="adv-section-number">3</div>
            <div className="adv-section-head">
              <h2>Approval mail <em>*</em></h2>
              <p>
                Screenshot of the mail that approves this spend. At least 1 is needed to submit; up to {MAX_ADVANCE_FILES}.
              </p>
            </div>
            <div className="adv-upload-zone">
              <div className="adv-upload-icon"><Upload size={20} /></div>
              <div>
                <strong>Choose files or drop them here</strong>
                <small>JPG, PNG or PDF · up to 5 MB each · {attachmentCount}/{MAX_ADVANCE_FILES} added</small>
              </div>
              <button
                type="button"
                className="adv-btn adv-btn-outline"
                onClick={() => fileInputRef.current?.click()}
                disabled={attachmentCount >= MAX_ADVANCE_FILES}
              >
                <Paperclip size={15} /> Choose files
              </button>
              <input
                ref={fileInputRef}
                type="file"
                multiple
                accept={ADVANCE_FILE_ACCEPT}
                onChange={handleFileChange}
                className="adv-hidden-input"
                aria-label="Upload approval mail files"
              />
            </div>
            {fileError ? <p className="adv-inline-error" role="alert">{fileError}</p> : null}

            {existingFiles.length > 0 ? (
              <div className="adv-file-list">
                <span className="adv-file-list-title">Saved files</span>
                {existingFiles.map((file) => {
                  const kept = keepAttachmentIds.includes(file.id)
                  return (
                    <label key={file.id} className={`adv-file-row ${kept ? '' : 'is-removed'}`}>
                      <input
                        type="checkbox"
                        checked={kept}
                        onChange={(event) => toggleExistingFile(file.id, event.target.checked)}
                      />
                      <FileText size={15} aria-hidden="true" />
                      <span>
                        <strong>{file.fileName}</strong>
                        <small>{fileSizeLabel(file.sizeBytes)}</small>
                      </span>
                      <em>{kept ? 'Keep' : 'Remove'}</em>
                    </label>
                  )
                })}
              </div>
            ) : null}

            {newFiles.length > 0 ? (
              <div className="adv-file-list">
                <span className="adv-file-list-title">New files to upload</span>
                {newFiles.map((file, index) => (
                  <div className="adv-file-row" key={`${file.name}-${file.size}-${index}`}>
                    <FileText size={15} aria-hidden="true" />
                    <span>
                      <strong>{file.name}</strong>
                      <small>{fileSizeLabel(file.size)}</small>
                    </span>
                    <button
                      type="button"
                      className="adv-file-remove"
                      onClick={() => removeNewFile(index)}
                      aria-label={`Remove ${file.name}`}
                    >
                      <X size={15} />
                    </button>
                  </div>
                ))}
              </div>
            ) : null}
          </section>

          <div className="adv-form-actions">
            <button
              type="button"
              className="adv-btn adv-btn-quiet"
              onClick={() => navigate(editing && detail ? `/advances/${detail.id}` : '/advances')}
              disabled={Boolean(saving)}
            >
              Cancel
            </button>
            <div className="adv-form-actions-right">
              <button
                type="submit"
                className="adv-btn adv-btn-outline"
                disabled={Boolean(saving)}
              >
                <Save size={15} /> {saving === 'draft' ? 'Saving…' : 'Save draft'}
              </button>
              <button
                type="button"
                className="adv-btn adv-btn-primary"
                onClick={() => handleSave(true)}
                disabled={Boolean(saving)}
              >
                <Send size={15} /> {saving === 'submit' ? 'Submitting…' : 'Submit for approval'}
              </button>
            </div>
          </div>
        </form>

        <aside className="adv-form-aside">
          <section className="adv-aside-card">
            <div className="adv-readiness-head">
              <div>
                <span className="adv-eyebrow">Ready to submit</span>
                <strong className={readyCount === readiness.length ? 'is-ready' : ''}>
                  {readyCount}/{readiness.length}
                </strong>
              </div>
              <div className="adv-readiness-track">
                <i style={{ width: `${(readyCount / readiness.length) * 100}%` }} />
              </div>
            </div>
            <ul className="adv-checklist">
              {readiness.map((item) => (
                <li key={item.key} className={item.ready ? 'is-ready' : ''}>
                  {item.ready ? <CheckCircle2 size={16} /> : <Circle size={16} />}
                  {item.label}
                </li>
              ))}
            </ul>
            <p className="adv-aside-note">
              You can save a draft at any time and finish later. Today is {today.split('-').reverse().join('/')}.
            </p>
          </section>

          <section className="adv-aside-card">
            <span className="adv-eyebrow">What happens next</span>
            <ol className="adv-next-steps">
              <li>Project Manager or Operations Manager approves, sends it back for changes, or rejects it.</li>
              <li>Finance pays the advance to you, in one go or in parts.</li>
              <li>You record each vendor payment with its bill and the activities it was for.</li>
              <li>You (the field requester) submit the settlement; any balance is returned.</li>
              <li>Finance reviews the bills and closes the advance.</li>
            </ol>
          </section>
        </aside>
      </div>
    </div>
  )
}

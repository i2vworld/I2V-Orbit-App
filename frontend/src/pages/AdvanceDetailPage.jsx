import { useEffect, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import {
  AlertCircle,
  ArrowLeft,
  Banknote,
  CalendarDays,
  CheckCircle2,
  Circle,
  Clock3,
  Download,
  FileText,
  MapPin,
  Paperclip,
  Plus,
  RefreshCw,
  Send,
  ShieldCheck,
  Trash2,
  Wallet,
  X,
} from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import EmptyState from '../components/EmptyState'
import ErrorState from '../components/ErrorState'
import { advancesApi } from '../api/client'
import { useAuth } from '../context/AuthContext'
import { useApiQuery } from '../hooks/useApiQuery'
import {
  ADVANCE_FILE_ACCEPT,
  MAX_ADVANCE_FILES,
  PAYMENT_MODE_OPTIONS,
  advanceEventDateLabel,
  advanceStatusClass,
  advanceStatusDescription,
  advanceStatusLabel,
  fileSizeLabel,
  formatAdvanceDate,
  formatAdvanceDateTime,
  formatAdvanceMoney,
  paymentModeLabel,
  validateAdvanceFiles,
} from '../utils/advances'
import { formatLocalIsoDate } from '../utils/format'
import '../styles-advances.css'

const TABS = [
  { key: 'request', label: 'Request' },
  { key: 'disbursements', label: 'Disbursements' },
  { key: 'payments', label: 'Vendor payments' },
  { key: 'history', label: 'History' },
]

const ACTION_LABELS = {
  Saved: 'Draft saved',
  Submitted: 'Submitted for approval',
  Approved: 'Approved',
  SentBack: 'Sent back for changes',
  Rejected: 'Rejected',
  Disbursed: 'Advance disbursed',
  VendorPaymentAdded: 'Vendor payment added',
  VendorPaymentRemoved: 'Vendor payment removed',
  SettlementSubmitted: 'Settlement submitted',
  Closed: 'Advance closed',
}

function actionLabel(action) {
  return ACTION_LABELS[action] || action || 'Updated'
}

function primaryActionPrompt(detail) {
  switch (detail.status) {
    case 'Draft':
      return {
        eyebrow: 'Draft',
        title: 'Finish and submit this request',
        text: 'Complete the event details and approval mail, then submit for Project Manager or Operations Manager approval.',
      }
    case 'PendingApproval':
      return {
        eyebrow: 'Waiting',
        title: 'With the Project Manager or Operations Manager',
        text: 'Money moves only after the Project Manager or Operations Manager approves this event.',
      }
    case 'SentBack':
      return {
        eyebrow: 'Action needed',
        title: 'Sent back for changes',
        text: 'Review the remarks, update the request and resubmit it for approval.',
      }
    case 'Rejected':
      return {
        eyebrow: 'Rejected',
        title: 'This request was rejected',
        text: 'You can raise a fresh event advance for future field activity.',
      }
    case 'Approved':
      return {
        eyebrow: 'Approved',
        title: 'Waiting for Finance to disburse',
        text: 'Finance will pay the approved advance in one go or in parts.',
      }
    case 'PartlyDisbursed':
      return {
        eyebrow: 'Partly disbursed',
        title: 'Finance is releasing the remaining advance',
        text: 'Vendor bills can be recorded once the full advance has been disbursed.',
      }
    case 'Disbursed':
      return {
        eyebrow: 'Your turn',
        title: 'Record vendor payments',
        text: detail.vendorPayments?.length
          ? 'Add any remaining bills, then submit the settlement. Any balance is returned.'
          : 'Add each bill paid from this advance with its activities, then submit the settlement.',
      }
    case 'SettlementSubmitted':
      return {
        eyebrow: 'With Finance',
        title: 'Waiting for settlement review',
        text: 'Finance will check the bills and close the advance.',
      }
    case 'Closed':
      return {
        eyebrow: 'Completed',
        title: 'Advance closed',
        text: detail.settlementRemarks || 'The advance and its settlement have been reviewed and closed.',
      }
    default:
      return null
  }
}

function Stepper({ detail }) {
  const status = detail.status
  const order = {
    Draft: 0,
    PendingApproval: 1,
    SentBack: 1,
    Rejected: 1,
    Approved: 2,
    PartlyDisbursed: 2,
    Disbursed: 3,
    SettlementSubmitted: 4,
    Closed: 5,
  }
  const current = order[status] ?? 0
  const paymentCount = detail.vendorPayments?.length || 0
  const steps = [
    {
      title: 'Request',
      note: status === 'Draft'
        ? 'Draft'
        : detail.submittedOn
          ? `Submitted ${formatAdvanceDate(detail.submittedOn)}`
          : 'Not submitted',
      state: current > 0 || Boolean(detail.submittedOn) ? 'done' : 'current',
    },
    {
      title: 'PM approval',
      note: status === 'Approved' || current > 2
        ? `Approved ${formatAdvanceDate(detail.approvedOn)}`
        : status === 'PendingApproval'
          ? 'Waiting for decision'
          : status === 'SentBack'
            ? 'Sent back for changes'
            : status === 'Rejected'
              ? 'Rejected'
              : 'Pending',
      state: ['Approved', 'PartlyDisbursed', 'Disbursed', 'SettlementSubmitted', 'Closed'].includes(status)
        ? 'done'
        : status === 'Rejected'
          ? 'error'
          : current === 1 && status !== 'Draft'
            ? 'current'
            : current > 1 ? 'done' : 'todo',
    },
    {
      title: 'Disbursement',
      note: detail.totalDisbursed > 0
        ? `${formatAdvanceMoney(detail.totalDisbursed)} paid out`
        : 'Not started',
      state: detail.totalDisbursed > 0 && status !== 'PartlyDisbursed' ? 'done' : current === 2 && status !== 'Draft' ? (detail.totalDisbursed > 0 ? 'current' : 'current') : current > 2 ? 'done' : 'todo',
    },
    {
      title: 'Vendor payments',
      note: paymentCount > 0
        ? `${paymentCount} payment${paymentCount === 1 ? '' : 's'} · ${formatAdvanceMoney(detail.totalPaidToVendors)}`
        : status === 'Disbursed' ? 'None yet' : 'Pending',
      state: paymentCount > 0 && current > 3 ? 'done' : current === 3 ? (paymentCount > 0 ? 'current' : 'current') : current > 3 ? 'done' : 'todo',
    },
    {
      title: 'Settlement',
      note: status === 'SettlementSubmitted'
        ? 'Waiting for review'
        : status === 'Closed'
          ? `Submitted ${formatAdvanceDate(detail.settlementSubmittedOn)}`
          : detail.settlementSubmittedOn
            ? `Submitted ${formatAdvanceDate(detail.settlementSubmittedOn)}`
            : 'Not submitted',
      state: status === 'Closed' ? 'done' : current === 4 ? 'current' : 'todo',
    },
    {
      title: 'Closed',
      note: status === 'Closed'
        ? `Closed ${formatAdvanceDate(detail.closedOn)}`
        : 'Not closed',
      state: status === 'Closed' ? 'done' : 'todo',
    },
  ]
  return (
    <ol className="adv-stepper" aria-label="Advance event progress">
      {steps.map((step, index) => (
        <li key={step.title} className={`adv-step is-${step.state}`}>
          <span className="adv-step-icon">
            {step.state === 'done' ? <CheckCircle2 size={17} /> : step.state === 'error' ? <AlertCircle size={17} /> : <span>{index + 1}</span>}
          </span>
          <span className="adv-step-copy">
            <strong>{step.title}</strong>
            <small>{step.note}</small>
          </span>
        </li>
      ))}
    </ol>
  )
}

function Modal({ title, subtitle, onClose, children, size = 'md' }) {
  useEffect(() => {
    const handleKey = (event) => {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', handleKey)
    return () => window.removeEventListener('keydown', handleKey)
  }, [onClose])
  return createPortal(
    <div className="adv-modal-backdrop" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose() }}>
      <div className={`adv-modal is-${size}`} role="dialog" aria-modal="true" aria-label={title}>
        <header className="adv-modal-head">
          <div>
            <h2>{title}</h2>
            {subtitle ? <p>{subtitle}</p> : null}
          </div>
          <button type="button" className="adv-icon-btn" onClick={onClose} aria-label="Close dialog">
            <X size={18} />
          </button>
        </header>
        <div className="adv-modal-body">{children}</div>
      </div>
    </div>,
    document.body,
  )
}

function DecisionModal({ detail, mode, busy, error, onClose, onSubmit }) {
  const [approvedAmount, setApprovedAmount] = useState(
    String(detail.approvedAmount ?? detail.requestedAmount ?? ''),
  )
  const [remarks, setRemarks] = useState('')
  const [localError, setLocalError] = useState('')
  const isApprove = mode === 'approve'
  const title = isApprove ? 'Approve advance request' : mode === 'sendback' ? 'Send back for changes' : 'Reject request'
  const submit = (event) => {
    event.preventDefault()
    setLocalError('')
    if (isApprove) {
      const amount = Number(approvedAmount)
      if (!Number.isFinite(amount) || amount <= 0) {
        setLocalError('Enter an approved amount greater than zero.')
        return
      }
      if (amount > Number(detail.requestedAmount)) {
        setLocalError('Approved amount cannot be more than the requested amount.')
        return
      }
    } else if (!remarks.trim()) {
      setLocalError(mode === 'sendback' ? 'Add a remark explaining what needs to change.' : 'Add a remark explaining why this request is rejected.')
      return
    }
    onSubmit({
      decision: mode,
      approvedAmount: isApprove ? Number(approvedAmount) : undefined,
      remarks: remarks.trim() || undefined,
    })
  }
  return (
    <Modal title={title} subtitle={`${detail.eventCode} · ${detail.title}`} onClose={onClose} size="sm">
      <form className="adv-modal-form" onSubmit={submit}>
        {error || localError ? <div className="adv-alert is-error" role="alert">{localError || error}</div> : null}
        {isApprove ? (
          <>
            <div className="adv-summary-strip">
              <span>Requested</span><strong>{formatAdvanceMoney(detail.requestedAmount)}</strong>
            </div>
            <label className="adv-form-field">
              <span>Approved amount</span>
              <div className="adv-money-input">
                <b>₹</b>
                <input type="number" min="0" step="0.01" value={approvedAmount} onChange={(event) => setApprovedAmount(event.target.value)} />
              </div>
              <small className="adv-field-hint">You can approve the full amount or a lower amount up to the requested advance.</small>
            </label>
            <label className="adv-form-field">
              <span>Remarks (optional)</span>
              <textarea rows={3} value={remarks} onChange={(event) => setRemarks(event.target.value)} maxLength={1000} placeholder="Optional note for the requester and Finance" />
            </label>
          </>
        ) : (
          <label className="adv-form-field">
            <span>Remarks <em>*</em></span>
            <textarea rows={4} value={remarks} onChange={(event) => setRemarks(event.target.value)} maxLength={1000} placeholder={mode === 'sendback' ? 'What needs to change before this can be approved?' : 'Why is this request being rejected?'} />
          </label>
        )}
        <div className="adv-modal-actions">
          <button type="button" className="adv-btn adv-btn-quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="submit" className={`adv-btn ${mode === 'reject' ? 'adv-btn-danger' : 'adv-btn-primary'}`} disabled={busy}>
            {busy ? 'Saving…' : isApprove ? 'Approve request' : mode === 'sendback' ? 'Send back' : 'Reject request'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

function DisbursementModal({ detail, busy, error, onClose, onSubmit }) {
  const approved = Number(detail.approvedAmount ?? detail.requestedAmount ?? 0)
  const already = Number(detail.totalDisbursed || 0)
  const remaining = Math.max(approved - already, 0)
  const [amount, setAmount] = useState(remaining > 0 ? String(remaining) : '')
  const [disbursedOn, setDisbursedOn] = useState(formatLocalIsoDate())
  const [paymentMode, setPaymentMode] = useState('BankTransfer')
  const [referenceNo, setReferenceNo] = useState('')
  const [remarks, setRemarks] = useState('')
  const [localError, setLocalError] = useState('')
  const submit = (event) => {
    event.preventDefault()
    setLocalError('')
    const value = Number(amount)
    if (!Number.isFinite(value) || value <= 0) return setLocalError('Enter a disbursement amount greater than zero.')
    if (value > remaining) return setLocalError(`Amount cannot exceed the remaining approved advance of ${formatAdvanceMoney(remaining)}.`)
    if (!disbursedOn) return setLocalError('Disbursement date is required.')
    if (!paymentMode) return setLocalError('Payment mode is required.')
    onSubmit({
      amount: value,
      disbursedOn,
      paymentMode,
      referenceNo: referenceNo.trim() || undefined,
      remarks: remarks.trim() || undefined,
    })
  }
  return (
    <Modal title="Add disbursement" subtitle={`${detail.eventCode} · ${detail.title}`} onClose={onClose}>
      <form className="adv-modal-form" onSubmit={submit}>
        {error || localError ? <div className="adv-alert is-error" role="alert">{localError || error}</div> : null}
        <div className="adv-modal-money-grid">
          <div><span>Approved</span><strong>{formatAdvanceMoney(approved)}</strong></div>
          <div><span>Already disbursed</span><strong>{formatAdvanceMoney(already)}</strong></div>
          <div className="is-highlight"><span>Remaining</span><strong>{formatAdvanceMoney(remaining)}</strong></div>
        </div>
        <div className="adv-form-grid-2">
          <label className="adv-form-field">
            <span>Amount <em>*</em></span>
            <div className="adv-money-input">
              <b>₹</b>
              <input type="number" min="0" max={remaining} step="0.01" value={amount} onChange={(event) => setAmount(event.target.value)} />
            </div>
          </label>
          <label className="adv-form-field">
            <span>Disbursement date <em>*</em></span>
            <input type="date" value={disbursedOn} onChange={(event) => setDisbursedOn(event.target.value)} />
          </label>
          <label className="adv-form-field">
            <span>Payment mode <em>*</em></span>
            <select value={paymentMode} onChange={(event) => setPaymentMode(event.target.value)}>
              {PAYMENT_MODE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </select>
          </label>
          <label className="adv-form-field">
            <span>Reference number</span>
            <input type="text" maxLength={120} value={referenceNo} onChange={(event) => setReferenceNo(event.target.value)} placeholder="UTR, transaction or cheque no." />
          </label>
        </div>
        <div className="adv-receiver-box">
          <span>Paid to</span>
          <strong>{detail.createdByName || 'Event requester'}</strong>
          <small>{detail.createdBy}</small>
        </div>
        <label className="adv-form-field">
          <span>Remarks (optional)</span>
          <textarea rows={3} maxLength={500} value={remarks} onChange={(event) => setRemarks(event.target.value)} placeholder="Optional note about this payment" />
        </label>
        <div className="adv-modal-actions">
          <button type="button" className="adv-btn adv-btn-quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="submit" className="adv-btn adv-btn-primary" disabled={busy}>{busy ? 'Saving…' : 'Record disbursement'}</button>
        </div>
      </form>
    </Modal>
  )
}

function VendorPaymentModal({ detail, busy, error, onClose, onSubmit }) {
  const [mode, setMode] = useState('new')
  const [vendorId, setVendorId] = useState('')
  const [vendorName, setVendorName] = useState('')
  const [vendorMobile, setVendorMobile] = useState('')
  const [vendorGstin, setVendorGstin] = useState('')
  const [amount, setAmount] = useState('')
  const [paymentDate, setPaymentDate] = useState(formatLocalIsoDate())
  const [paymentMode, setPaymentMode] = useState('UPI')
  const [referenceNo, setReferenceNo] = useState('')
  const [billNumber, setBillNumber] = useState('')
  const [billDate, setBillDate] = useState('')
  const [gstIncluded, setGstIncluded] = useState(false)
  const [remarks, setRemarks] = useState('')
  const [files, setFiles] = useState([])
  const [selectedActivityIds, setSelectedActivityIds] = useState([])
  const [activitySearch, setActivitySearch] = useState('')
  const [debouncedActivitySearch, setDebouncedActivitySearch] = useState('')
  const [localError, setLocalError] = useState('')
  const [fileError, setFileError] = useState('')
  const fileInputRef = useRef(null)

  const available = Math.max(Number(detail.totalDisbursed || 0) - Number(detail.totalPaidToVendors || 0), 0)
  const amountNumber = Number(amount)
  const balanceAfter = Number.isFinite(amountNumber) ? Math.max(available - amountNumber, 0) : available

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedActivitySearch(activitySearch.trim()), 300)
    return () => window.clearTimeout(timer)
  }, [activitySearch])

  const vendorsQuery = useApiQuery(
    (signal) => advancesApi.vendors({}, signal),
    [],
    { globalLoading: false },
  )
  const activitiesQuery = useApiQuery(
    (signal) => advancesApi.activities(detail.id, { search: debouncedActivitySearch || undefined }, signal),
    [detail.id, debouncedActivitySearch],
    { globalLoading: false },
  )
  const vendors = vendorsQuery.data || []
  const activities = activitiesQuery.data || []

  useEffect(() => {
    if (mode === 'existing' && !vendorId && vendors.length > 0) setVendorId(vendors[0].id)
  }, [mode, vendorId, vendors])

  const toggleActivity = (activityId) => {
    setSelectedActivityIds((current) => (
      current.includes(activityId) ? current.filter((value) => value !== activityId) : [...current, activityId]
    ))
  }

  const handleFiles = (event) => {
    const selected = Array.from(event.target.files || [])
    event.target.value = ''
    if (!selected.length) return
    const fileErrorValue = validateAdvanceFiles(selected, files.length)
    if (fileErrorValue) {
      setFileError(fileErrorValue)
      return
    }
    setFileError('')
    setFiles((current) => [...current, ...selected])
  }

  const submit = (event) => {
    event.preventDefault()
    setLocalError('')
    if (mode === 'existing' && !vendorId) return setLocalError('Select a vendor or add a new vendor.')
    if (mode === 'new' && !vendorName.trim()) return setLocalError('Vendor name is required.')
    if (!Number.isFinite(amountNumber) || amountNumber <= 0) return setLocalError('Enter a payment amount greater than zero.')
    if (amountNumber > available) return setLocalError(`Payment amount cannot exceed the available balance of ${formatAdvanceMoney(available)}.`)
    if (!paymentDate) return setLocalError('Payment date is required.')
    if (!paymentMode) return setLocalError('Payment mode is required.')
    if (!billNumber.trim()) return setLocalError('Bill number is required.')
    if (!billDate) return setLocalError('Bill date is required.')
    if (!files.length) return setLocalError('Add at least one bill file (JPG, PNG or PDF).')
    if (files.length > MAX_ADVANCE_FILES) return setLocalError(`You can attach up to ${MAX_ADVANCE_FILES} bill files.`)
    if (!selectedActivityIds.length) return setLocalError('Tag at least one activity for this vendor payment.')
    onSubmit({
      payload: {
        vendorId: mode === 'existing' ? vendorId : undefined,
        vendorName: mode === 'new' ? vendorName.trim() : undefined,
        vendorMobile: mode === 'new' ? (vendorMobile.trim() || undefined) : undefined,
        vendorGstin: mode === 'new' ? (vendorGstin.trim() || undefined) : undefined,
        amount: amountNumber,
        paymentDate,
        paymentMode,
        referenceNo: referenceNo.trim() || undefined,
        billNumber: billNumber.trim(),
        billDate,
        gstIncluded,
        remarks: remarks.trim() || undefined,
        taggedActivityIds: selectedActivityIds,
      },
      files,
    })
  }

  return (
    <Modal title="Add vendor payment" subtitle={`${detail.eventCode} · ${detail.title}`} onClose={onClose} size="lg">
      <form className="adv-modal-form" onSubmit={submit}>
        {error || localError ? <div className="adv-alert is-error" role="alert">{localError || error}</div> : null}
        <div className="adv-modal-money-grid">
          <div><span>Disbursed</span><strong>{formatAdvanceMoney(detail.totalDisbursed)}</strong></div>
          <div><span>Already paid to vendors</span><strong>{formatAdvanceMoney(detail.totalPaidToVendors)}</strong></div>
          <div className="is-highlight"><span>Available</span><strong>{formatAdvanceMoney(available)}</strong></div>
          <div><span>Balance after this payment</span><strong>{formatAdvanceMoney(balanceAfter)}</strong></div>
        </div>

        <section className="adv-modal-section">
          <h3>Vendor and payment</h3>
          <div className="adv-segmented" role="group" aria-label="Vendor selection">
            <button type="button" className={mode === 'existing' ? 'is-active' : ''} onClick={() => setMode('existing')}>Existing vendor</button>
            <button type="button" className={mode === 'new' ? 'is-active' : ''} onClick={() => setMode('new')}>Add new vendor</button>
          </div>
          {mode === 'existing' ? (
            <label className="adv-form-field">
              <span>Vendor <em>*</em></span>
              <select value={vendorId} onChange={(event) => setVendorId(event.target.value)}>
                <option value="">{vendorsQuery.loading ? 'Loading vendors…' : 'Choose vendor'}</option>
                {vendors.map((vendor) => (
                  <option key={vendor.id} value={vendor.id}>
                    {vendor.name}{vendor.mobile ? ` · ${vendor.mobile}` : ''}{vendor.gstin ? ` · ${vendor.gstin}` : ''}
                  </option>
                ))}
              </select>
              {!vendorsQuery.loading && vendors.length === 0 ? <small className="adv-field-hint">No vendors yet — switch to “Add new vendor”.</small> : null}
            </label>
          ) : (
            <div className="adv-form-grid-2">
              <label className="adv-form-field">
                <span>Vendor name <em>*</em></span>
                <input type="text" maxLength={200} value={vendorName} onChange={(event) => setVendorName(event.target.value)} placeholder="e.g. Sharma Tent House" />
              </label>
              <label className="adv-form-field">
                <span>Mobile</span>
                <input type="text" maxLength={30} value={vendorMobile} onChange={(event) => setVendorMobile(event.target.value)} placeholder="Vendor mobile" />
              </label>
              <label className="adv-form-field">
                <span>GSTIN</span>
                <input type="text" maxLength={40} value={vendorGstin} onChange={(event) => setVendorGstin(event.target.value)} placeholder="Optional" />
              </label>
            </div>
          )}
          <div className="adv-form-grid-3">
            <label className="adv-form-field">
              <span>Amount <em>*</em></span>
              <div className="adv-money-input">
                <b>₹</b>
                <input type="number" min="0" max={available} step="0.01" value={amount} onChange={(event) => setAmount(event.target.value)} placeholder="0.00" />
              </div>
            </label>
            <label className="adv-form-field">
              <span>Payment date <em>*</em></span>
              <input type="date" value={paymentDate} onChange={(event) => setPaymentDate(event.target.value)} />
            </label>
            <label className="adv-form-field">
              <span>Payment mode <em>*</em></span>
              <select value={paymentMode} onChange={(event) => setPaymentMode(event.target.value)}>
                {PAYMENT_MODE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
          </div>
          <label className="adv-form-field">
            <span>Reference (optional)</span>
            <input type="text" maxLength={120} value={referenceNo} onChange={(event) => setReferenceNo(event.target.value)} placeholder="UTR, UPI or cheque no." />
          </label>
        </section>

        <section className="adv-modal-section">
          <h3>Bill</h3>
          <div className="adv-form-grid-3">
            <label className="adv-form-field">
              <span>Bill number <em>*</em></span>
              <input type="text" maxLength={120} value={billNumber} onChange={(event) => setBillNumber(event.target.value)} placeholder="e.g. INV-778" />
            </label>
            <label className="adv-form-field">
              <span>Bill date <em>*</em></span>
              <input type="date" value={billDate} onChange={(event) => setBillDate(event.target.value)} />
            </label>
            <label className="adv-checkbox-field">
              <input type="checkbox" checked={gstIncluded} onChange={(event) => setGstIncluded(event.target.checked)} />
              <span>GST included in the amount</span>
            </label>
          </div>
          <label className="adv-form-field">
            <span>Remarks (optional)</span>
            <textarea rows={2} maxLength={500} value={remarks} onChange={(event) => setRemarks(event.target.value)} placeholder="e.g. Tent and chairs for the farmer meeting" />
          </label>
          <div className="adv-form-field">
            <span>Bill files <em>*</em></span>
            <div className="adv-upload-zone is-compact">
              <div className="adv-upload-icon"><Paperclip size={18} /></div>
              <div>
                <strong>Choose files or drop them here</strong>
                <small>JPG, PNG or PDF · up to 5 MB each · {files.length}/{MAX_ADVANCE_FILES} added</small>
              </div>
              <button type="button" className="adv-btn adv-btn-outline" onClick={() => fileInputRef.current?.click()} disabled={files.length >= MAX_ADVANCE_FILES}>
                Choose files
              </button>
              <input ref={fileInputRef} type="file" multiple accept={ADVANCE_FILE_ACCEPT} onChange={handleFiles} className="adv-hidden-input" aria-label="Upload bill files" />
            </div>
            {fileError ? <p className="adv-inline-error" role="alert">{fileError}</p> : null}
            {files.length > 0 ? (
              <div className="adv-file-list">
                {files.map((file, index) => (
                  <div className="adv-file-row" key={`${file.name}-${file.size}-${index}`}>
                    <FileText size={15} />
                    <span><strong>{file.name}</strong><small>{fileSizeLabel(file.size)}</small></span>
                    <button type="button" className="adv-file-remove" onClick={() => setFiles((current) => current.filter((_, i) => i !== index))} aria-label={`Remove ${file.name}`}><X size={15} /></button>
                  </div>
                ))}
              </div>
            ) : null}
          </div>
        </section>

        <section className="adv-modal-section">
          <div className="adv-tag-head">
            <h3>Tagged activities <em>*</em></h3>
            <span>{selectedActivityIds.length} selected</span>
          </div>
          <p className="adv-field-hint">
            Only activities of {detail.fotName} between {formatAdvanceDate(detail.startDate)} and {formatAdvanceDate(detail.endDate)} can be tagged.
          </p>
          <label className="adv-search adv-modal-search">
            <SearchIcon />
            <input type="search" value={activitySearch} onChange={(event) => setActivitySearch(event.target.value)} placeholder={`Search activities of ${detail.fotName}`} />
          </label>
          {activitiesQuery.error ? (
            <p className="adv-inline-error">{activitiesQuery.error.message || 'Unable to load activities.'}</p>
          ) : activitiesQuery.loading && !activitiesQuery.data ? (
            <p className="adv-muted-note">Loading activities…</p>
          ) : activities.length === 0 ? (
            <p className="adv-muted-note">
              No GroundOps activities of this FOT fall within the event dates. Vendor payments require at least one tagged activity.
            </p>
          ) : (
            <div className="adv-activity-picker">
              {activities.map((activity) => {
                const checked = selectedActivityIds.includes(activity.id)
                return (
                  <label key={activity.id} className={`adv-activity-option ${checked ? 'is-selected' : ''}`}>
                    <input type="checkbox" checked={checked} onChange={() => toggleActivity(activity.id)} />
                    <span>
                      <strong>{activity.label}</strong>
                      <small>
                        {formatAdvanceDate(activity.date)}
                        {activity.detail ? ` · ${activity.detail}` : ''}
                        {activity.village ? ` · ${activity.village}` : ''}
                        {activity.growers ? ` · ${activity.growers} growers` : ''}
                      </small>
                    </span>
                  </label>
                )
              })}
            </div>
          )}
        </section>

        <div className="adv-modal-actions">
          <button type="button" className="adv-btn adv-btn-quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="submit" className="adv-btn adv-btn-primary" disabled={busy}>{busy ? 'Saving…' : 'Add payment'}</button>
        </div>
      </form>
    </Modal>
  )
}

function SearchIcon() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      <circle cx="11" cy="11" r="7" />
      <path d="m20 20-3.5-3.5" />
    </svg>
  )
}

function SettlementModal({ detail, busy, error, onClose, onSubmit }) {
  const [remarks, setRemarks] = useState('')
  const balance = Math.max(Number(detail.totalDisbursed || 0) - Number(detail.totalPaidToVendors || 0), 0)
  return (
    <Modal title="Submit settlement" subtitle={`${detail.eventCode} · ${detail.title}`} onClose={onClose}>
      <form className="adv-modal-form" onSubmit={(event) => { event.preventDefault(); onSubmit({ remarks: remarks.trim() || undefined }) }}>
        {error ? <div className="adv-alert is-error" role="alert">{error}</div> : null}
        <div className="adv-modal-money-grid">
          <div><span>Disbursed</span><strong>{formatAdvanceMoney(detail.totalDisbursed)}</strong></div>
          <div><span>Paid to vendors</span><strong>{formatAdvanceMoney(detail.totalPaidToVendors)}</strong></div>
          <div className="is-highlight"><span>Balance to return</span><strong>{formatAdvanceMoney(balance)}</strong></div>
        </div>
        <p className="adv-modal-note">
          Submitting locks the vendor payments for Finance review. Any unspent balance of {formatAdvanceMoney(balance)} is returned to the company.
        </p>
        <label className="adv-form-field">
          <span>Settlement remarks (optional)</span>
          <textarea rows={4} maxLength={1000} value={remarks} onChange={(event) => setRemarks(event.target.value)} placeholder="Any note for Finance about the bills or returned balance" />
        </label>
        <div className="adv-modal-actions">
          <button type="button" className="adv-btn adv-btn-quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="submit" className="adv-btn adv-btn-primary" disabled={busy}>{busy ? 'Submitting…' : 'Submit settlement'}</button>
        </div>
      </form>
    </Modal>
  )
}

function CloseModal({ detail, busy, error, onClose, onSubmit }) {
  const [remarks, setRemarks] = useState('')
  const balance = Math.max(Number(detail.totalDisbursed || 0) - Number(detail.totalPaidToVendors || 0), 0)
  return (
    <Modal title="Review and close advance" subtitle={`${detail.eventCode} · ${detail.title}`} onClose={onClose}>
      <form className="adv-modal-form" onSubmit={(event) => { event.preventDefault(); onSubmit({ remarks: remarks.trim() || undefined }) }}>
        {error ? <div className="adv-alert is-error" role="alert">{error}</div> : null}
        <div className="adv-modal-money-grid">
          <div><span>Disbursed</span><strong>{formatAdvanceMoney(detail.totalDisbursed)}</strong></div>
          <div><span>Paid to vendors</span><strong>{formatAdvanceMoney(detail.totalPaidToVendors)}</strong></div>
          <div className="is-highlight"><span>Balance returned</span><strong>{formatAdvanceMoney(balance)}</strong></div>
        </div>
        <p className="adv-modal-note">
          There are {detail.vendorPayments?.length || 0} vendor payment{(detail.vendorPayments?.length || 0) === 1 ? '' : 's'} with {detail.vendorPayments?.reduce((count, payment) => count + (payment.files?.length || 0), 0) || 0} uploaded bill file(s) to review.
        </p>
        <label className="adv-form-field">
          <span>Closing remarks (optional)</span>
          <textarea rows={3} maxLength={1000} value={remarks} onChange={(event) => setRemarks(event.target.value)} placeholder="Optional review note" />
        </label>
        <div className="adv-modal-actions">
          <button type="button" className="adv-btn adv-btn-quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="submit" className="adv-btn adv-btn-primary" disabled={busy}>{busy ? 'Closing…' : 'Close advance'}</button>
        </div>
      </form>
    </Modal>
  )
}

function ConfirmModal({ title, message, confirmLabel, busy, error, onClose, onConfirm }) {
  return (
    <Modal title={title} onClose={onClose} size="sm">
      <div className="adv-modal-form">
        {error ? <div className="adv-alert is-error" role="alert">{error}</div> : null}
        <p className="adv-modal-note">{message}</p>
        <div className="adv-modal-actions">
          <button type="button" className="adv-btn adv-btn-quiet" onClick={onClose} disabled={busy}>Cancel</button>
          <button type="button" className="adv-btn adv-btn-danger" onClick={onConfirm} disabled={busy}>{busy ? 'Please wait…' : confirmLabel}</button>
        </div>
      </div>
    </Modal>
  )
}

export default function AdvanceDetailPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { user } = useAuth()
  const [tab, setTab] = useState('request')
  const [override, setOverride] = useState(null)
  const [dialog, setDialog] = useState(null)
  const [actionError, setActionError] = useState('')
  const [busy, setBusy] = useState(null)
  const [downloadingId, setDownloadingId] = useState(null)

  useEffect(() => {
    setOverride(null)
    setDialog(null)
    setActionError('')
    setTab('request')
  }, [id])

  const query = useApiQuery(
    (signal) => advancesApi.detail(id, signal),
    [id],
    { globalLoading: false },
  )
  const detail = override || query.data

  const refresh = () => {
    setOverride(null)
    query.reload()
  }

  const openDialog = (nextDialog) => {
    setActionError('')
    setDialog(nextDialog)
  }

  const closeDialog = () => {
    if (busy) return
    setDialog(null)
    setActionError('')
  }

  const runAction = async (label, action, { close = true, navigateTo = null } = {}) => {
    setBusy(label)
    setActionError('')
    try {
      const updated = await action()
      if (navigateTo) {
        navigate(navigateTo, { replace: true })
        return
      }
      if (updated?.id) setOverride(updated)
      if (close) setDialog(null)
    } catch (error) {
      setActionError(error?.message || 'The action could not be completed. Please try again.')
    } finally {
      setBusy(null)
    }
  }

  const handleDownload = async (file) => {
    setDownloadingId(file.id)
    setActionError('')
    try {
      const blob = await advancesApi.file(detail.id, file.id)
      const url = URL.createObjectURL(blob)
      const anchor = document.createElement('a')
      anchor.href = url
      anchor.target = '_blank'
      anchor.rel = 'noopener noreferrer'
      document.body.appendChild(anchor)
      anchor.click()
      anchor.remove()
      window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
    } catch (error) {
      setActionError(error?.message || 'The file could not be opened.')
    } finally {
      setDownloadingId(null)
    }
  }

  const can = detail?.can || {}
  const prompt = detail ? primaryActionPrompt(detail) : null
  const counts = useMemo(() => ({
    disbursements: detail?.disbursements?.length || 0,
    payments: detail?.vendorPayments?.length || 0,
    history: detail?.actions?.length || 0,
  }), [detail])

  if (query.error && !detail) {
    return (
      <div className="adv-page">
        <Link to="/advances" className="adv-back-link"><ArrowLeft size={16} /> Event advances</Link>
        <ErrorState error={query.error} onRetry={query.reload} title="Unable to load this advance event" />
      </div>
    )
  }

  if (!detail) {
    return (
      <div className="adv-page">
        <div className="adv-loading-panel" role="status">
          <span className="adv-spinner" /> Loading advance event…
        </div>
      </div>
    )
  }

  const balanceInHand = Math.max(Number(detail.totalDisbursed || 0) - Number(detail.totalPaidToVendors || 0), 0)

  return (
    <div className="adv-page adv-detail-page">
      <div className="adv-detail-topbar">
        <Link to="/advances" className="adv-back-link"><ArrowLeft size={16} /> Event advances</Link>
        <div className="adv-detail-topbar-actions">
          <button type="button" className="adv-icon-btn" onClick={refresh} aria-label="Refresh event" title="Refresh">
            <RefreshCw size={16} className={query.loading ? 'is-spinning' : ''} />
          </button>
          {can.edit ? (
            <Link to={`/advances/${detail.id}/edit`} className="adv-btn adv-btn-outline">Edit</Link>
          ) : null}
          {can.delete ? (
            <button type="button" className="adv-btn adv-btn-outline adv-btn-danger-outline" onClick={() => openDialog({ type: 'delete' })}>
              <Trash2 size={15} /> Delete draft
            </button>
          ) : null}
          {can.submit ? (
            <button
              type="button"
              className="adv-btn adv-btn-primary"
              onClick={() => runAction('submit', () => advancesApi.submit(detail.id))}
              disabled={busy === 'submit'}
            >
              <Send size={15} /> {busy === 'submit' ? 'Submitting…' : 'Submit for approval'}
            </button>
          ) : null}
          {can.decide ? (
            <>
              <button type="button" className="adv-btn adv-btn-outline" onClick={() => openDialog({ type: 'decision', mode: 'sendback' })}>Send back</button>
              <button type="button" className="adv-btn adv-btn-outline adv-btn-danger-outline" onClick={() => openDialog({ type: 'decision', mode: 'reject' })}>Reject</button>
              <button type="button" className="adv-btn adv-btn-primary" onClick={() => openDialog({ type: 'decision', mode: 'approve' })}>Approve request</button>
            </>
          ) : null}
          {can.disburse ? (
            <button type="button" className="adv-btn adv-btn-primary" onClick={() => openDialog({ type: 'disburse' })}>
              <Banknote size={15} /> Add disbursement
            </button>
          ) : null}
          {can.managePayments ? (
            <button type="button" className="adv-btn adv-btn-outline" onClick={() => openDialog({ type: 'vendor' })}>
              <Plus size={15} /> Add vendor payment
            </button>
          ) : null}
          {can.submitSettlement ? (
            <button type="button" className="adv-btn adv-btn-primary" onClick={() => openDialog({ type: 'settlement' })}>
              <Send size={15} /> Submit settlement
            </button>
          ) : null}
          {can.close ? (
            <button type="button" className="adv-btn adv-btn-primary" onClick={() => openDialog({ type: 'close' })}>
              <ShieldCheck size={15} /> Review &amp; close
            </button>
          ) : null}
        </div>
      </div>

      {actionError && !dialog ? (
        <div className="adv-alert is-error" role="alert">{actionError}</div>
      ) : null}

      <section className="adv-detail-hero">
        <div className="adv-detail-hero-top">
          <div>
            <span className="adv-kicker"><Wallet size={14} /> {detail.eventCode}</span>
            <div className="adv-title-row">
              <h1>{detail.title}</h1>
              <span className={`adv-status ${advanceStatusClass(detail.status)}`}>{advanceStatusLabel(detail.status)}</span>
            </div>
            <p className="adv-detail-location">
              <MapPin size={15} aria-hidden="true" />
              {detail.fotName || 'FOT not set'} · {[detail.territoryName, detail.squadName, detail.unitName].filter(Boolean).join(' · ') || '—'}
            </p>
            <p className="adv-detail-dates">
              <CalendarDays size={15} aria-hidden="true" />
              {advanceEventDateLabel(detail.startDate, detail.endDate)} · Raised by {detail.createdByName || detail.createdBy}
            </p>
          </div>
          <div className="adv-detail-hero-amount">
            <span>{detail.approvedAmount !== null && detail.approvedAmount !== undefined ? 'Approved advance' : 'Requested advance'}</span>
            <strong>{formatAdvanceMoney(detail.approvedAmount ?? detail.requestedAmount)}</strong>
            <small>{advanceStatusDescription(detail.status)}</small>
          </div>
        </div>
        <Stepper detail={detail} />
      </section>

      <nav className="adv-detail-tabs" aria-label="Advance event sections">
        {TABS.map((item) => (
          <button
            key={item.key}
            type="button"
            className={tab === item.key ? 'is-active' : ''}
            onClick={() => setTab(item.key)}
            aria-selected={tab === item.key}
          >
            {item.label}
            {counts[item.key] ? <span>{counts[item.key]}</span> : null}
          </button>
        ))}
      </nav>

      {tab === 'request' ? (
        <div className="adv-detail-grid">
          <div className="adv-detail-main">
            <section className="adv-card">
              <div className="adv-card-head">
                <div>
                  <span className="adv-eyebrow">Request</span>
                  <h2>Advance request details</h2>
                </div>
                <span className={`adv-status ${advanceStatusClass(detail.status)}`}>{advanceStatusLabel(detail.status)}</span>
              </div>
              <div className="adv-request-facts">
                <div><span>Requested</span><strong>{formatAdvanceMoney(detail.requestedAmount)}</strong></div>
                <div><span>Approved</span><strong>{detail.approvedAmount !== null && detail.approvedAmount !== undefined ? formatAdvanceMoney(detail.approvedAmount) : 'Not yet'}</strong></div>
                <div><span>Submitted</span><strong>{detail.submittedOn ? formatAdvanceDateTime(detail.submittedOn) : 'Not submitted'}</strong></div>
              </div>
              <div className="adv-request-section">
                <span className="adv-label">Purpose</span>
                <p className="adv-purpose-text">{detail.purpose || 'No purpose recorded.'}</p>
              </div>
              <div className="adv-request-section">
                <div className="adv-attachment-head">
                  <span className="adv-label">Approval mail attachments</span>
                  <em>{detail.attachments?.length || 0}</em>
                </div>
                {detail.attachments?.length ? (
                  <div className="adv-attachment-list">
                    {detail.attachments.map((file) => (
                      <div className="adv-attachment-row" key={file.id}>
                        <span className="adv-attachment-icon"><FileText size={16} /></span>
                        <span>
                          <strong>{file.fileName}</strong>
                          <small>{fileSizeLabel(file.sizeBytes)}</small>
                        </span>
                        <button type="button" className="adv-btn adv-btn-outline adv-btn-small" onClick={() => handleDownload(file)} disabled={downloadingId === file.id}>
                          <Download size={14} /> {downloadingId === file.id ? 'Opening…' : 'View'}
                        </button>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="adv-muted-note">No approval mail screenshot attached yet.</p>
                )}
              </div>
              <div className="adv-request-section">
                <div className="adv-attachment-head">
                  <span className="adv-label">Recorded approval history</span>
                  <em>{detail.actions?.length || 0}</em>
                </div>
                {detail.actions?.length ? (
                  <div className="adv-mini-timeline">
                    {detail.actions.map((action) => (
                      <div key={action.id} className="adv-mini-timeline-row">
                        <i />
                        <div>
                          <strong>{actionLabel(action.action)}</strong>
                          <small>{action.byName || action.byUserName} · {formatAdvanceDateTime(action.onDate)}</small>
                          {action.remarks ? <p>{action.remarks}</p> : null}
                        </div>
                      </div>
                    ))}
                  </div>
                ) : <p className="adv-muted-note">No actions recorded yet.</p>}
              </div>
            </section>

            <section className="adv-card">
              <div className="adv-card-head">
                <div>
                  <span className="adv-eyebrow">Money</span>
                  <h2>Advance position</h2>
                </div>
              </div>
              <div className="adv-money-grid">
                <div><span>Requested</span><strong>{formatAdvanceMoney(detail.requestedAmount)}</strong><small>Employee request</small></div>
                <div><span>Approved</span><strong>{detail.approvedAmount !== null && detail.approvedAmount !== undefined ? formatAdvanceMoney(detail.approvedAmount) : '—'}</strong><small>{detail.approvedByName || 'Not approved yet'}</small></div>
                <div><span>Disbursed</span><strong>{formatAdvanceMoney(detail.totalDisbursed)}</strong><small>Paid by Finance</small></div>
                <div><span>Paid to vendors</span><strong>{formatAdvanceMoney(detail.totalPaidToVendors)}</strong><small>{detail.vendorPayments?.length || 0} payment{(detail.vendorPayments?.length || 0) === 1 ? '' : 's'}</small></div>
                <div className="is-highlight"><span>Balance in hand</span><strong>{formatAdvanceMoney(balanceInHand)}</strong><small>Disbursed − paid to vendors</small></div>
              </div>
            </section>
          </div>

          <aside className="adv-detail-aside">
            {prompt ? (
              <section className="adv-card adv-prompt-card">
                <span className="adv-eyebrow">{prompt.eyebrow}</span>
                <h2>{prompt.title}</h2>
                <p>{prompt.text}</p>
              </section>
            ) : null}
            <section className="adv-card">
              <span className="adv-eyebrow">Details</span>
              <dl className="adv-details-list">
                <div><dt>FOT</dt><dd>{detail.fotName || '—'}</dd></div>
                <div><dt>Hierarchy</dt><dd>{[detail.territoryName, detail.squadName, detail.unitName].filter(Boolean).join(' · ') || '—'}</dd></div>
                <div><dt>Raised by</dt><dd>{detail.createdByName || detail.createdBy}<small>{formatAdvanceDateTime(detail.createdOn)}</small></dd></div>
                {detail.approvedOn ? (
                  <div><dt>Approved by</dt><dd>{detail.approvedByName || detail.approvedBy}<small>{formatAdvanceDateTime(detail.approvedOn)}</small></dd></div>
                ) : null}
                {detail.totalDisbursed > 0 ? (
                  <div><dt>Advance paid to</dt><dd>{detail.disbursements?.[0]?.receivedByName || detail.createdByName}</dd></div>
                ) : null}
                {detail.settlementSubmittedOn ? (
                  <div><dt>Settlement submitted</dt><dd>{formatAdvanceDateTime(detail.settlementSubmittedOn)}</dd></div>
                ) : null}
                {detail.closedOn ? (
                  <div><dt>Closed by</dt><dd>{detail.closedByName || detail.closedBy}<small>{formatAdvanceDateTime(detail.closedOn)}</small></dd></div>
                ) : null}
              </dl>
            </section>
          </aside>
        </div>
      ) : null}

      {tab === 'disbursements' ? (
        <section className="adv-card">
          <div className="adv-card-head">
            <div>
              <span className="adv-eyebrow">Disbursements</span>
              <h2>Money released by Finance</h2>
            </div>
            <span className="adv-count-pill">{formatAdvanceMoney(detail.totalDisbursed)} paid out</span>
          </div>
          {detail.disbursements?.length ? (
            <div className="adv-table-scroll">
              <table className="adv-table adv-inner-table">
                <thead>
                  <tr><th>Date</th><th>Amount</th><th>Mode</th><th>Reference</th><th>Received by</th><th>Remarks</th><th>Recorded</th></tr>
                </thead>
                <tbody>
                  {detail.disbursements.map((row) => (
                    <tr key={row.id}>
                      <td>{formatAdvanceDate(row.disbursedOn)}</td>
                      <td><strong>{formatAdvanceMoney(row.amount)}</strong></td>
                      <td>{paymentModeLabel(row.paymentMode)}</td>
                      <td>{row.referenceNo || '—'}</td>
                      <td>{row.receivedByName || row.receivedBy}<small className="adv-cell-note">{row.receivedBy}</small></td>
                      <td>{row.remarks || '—'}</td>
                      <td>{row.recordedByName || row.recordedBy}<small className="adv-cell-note">{formatAdvanceDateTime(row.recordedOn)}</small></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState
              icon={Banknote}
              title="No disbursements recorded yet"
              description={detail.status === 'Approved' || detail.status === 'PartlyDisbursed'
                ? 'Finance can release the approved advance in one go or in multiple parts.'
                : 'Disbursements will appear here after Finance pays the approved advance.'}
              action={can.disburse ? <button type="button" className="adv-btn adv-btn-primary" onClick={() => openDialog({ type: 'disburse' })}><Plus size={15} /> Add disbursement</button> : null}
            />
          )}
        </section>
      ) : null}

      {tab === 'payments' ? (
        <section className="adv-card">
          <div className="adv-card-head">
            <div>
              <span className="adv-eyebrow">Vendor payments</span>
              <h2>Bills paid from this advance</h2>
            </div>
            <div className="adv-head-actions">
              <span className="adv-count-pill">{formatAdvanceMoney(detail.totalPaidToVendors)} paid · {formatAdvanceMoney(balanceInHand)} balance</span>
              {can.managePayments ? (
                <button type="button" className="adv-btn adv-btn-primary" onClick={() => openDialog({ type: 'vendor' })}>
                  <Plus size={15} /> Add vendor payment
                </button>
              ) : null}
            </div>
          </div>
          {detail.status === 'Disbursed' && (detail.vendorPayments?.length || 0) === 0 ? (
            <div className="adv-inline-callout">
              <div><strong>Record vendor payments</strong><span>Add each bill paid from this advance with its activities, then submit the settlement.</span></div>
              {can.managePayments ? (
                <button type="button" className="adv-btn adv-btn-outline" onClick={() => openDialog({ type: 'vendor' })}><Plus size={15} /> Add vendor payment</button>
              ) : null}
            </div>
          ) : null}
          {detail.vendorPayments?.length ? (
            <div className="adv-payment-list">
              {detail.vendorPayments.map((payment) => (
                <article key={payment.id} className="adv-payment-card">
                  <div className="adv-payment-top">
                    <div>
                      <span className="adv-eyebrow">Vendor payment</span>
                      <h3>{payment.vendorName}</h3>
                      <small>{[payment.vendorMobile, payment.vendorGstin].filter(Boolean).join(' · ') || 'Vendor details not supplied'}</small>
                    </div>
                    <div className="adv-payment-amount">
                      <strong>{formatAdvanceMoney(payment.amount)}</strong>
                      <small>{formatAdvanceDate(payment.paymentDate)} · {paymentModeLabel(payment.paymentMode)}</small>
                    </div>
                  </div>
                  <div className="adv-payment-facts">
                    <div><span>Bill number</span><strong>{payment.billNumber}</strong></div>
                    <div><span>Bill date</span><strong>{formatAdvanceDate(payment.billDate)}</strong></div>
                    <div><span>GST included</span><strong>{payment.gstIncluded ? 'Yes' : 'No'}</strong></div>
                    <div><span>Reference</span><strong>{payment.referenceNo || '—'}</strong></div>
                    <div><span>Recorded by</span><strong>{payment.recordedByName || payment.recordedBy}</strong></div>
                  </div>
                  {payment.remarks ? <p className="adv-payment-remarks">{payment.remarks}</p> : null}
                  <div className="adv-payment-lower">
                    <div>
                      <span className="adv-label">Tagged activities</span>
                      <div className="adv-tag-list">
                        {(payment.activities || []).map((activity) => (
                          <span className="adv-tag" key={activity.id}>
                            <strong>{activity.label}</strong>
                            <small>{formatAdvanceDate(activity.date)}{activity.detail ? ` · ${activity.detail}` : ''}</small>
                          </span>
                        ))}
                      </div>
                    </div>
                    <div>
                      <span className="adv-label">Bill files</span>
                      <div className="adv-attachment-list">
                        {(payment.files || []).map((file) => (
                          <div className="adv-attachment-row" key={file.id}>
                            <span className="adv-attachment-icon"><FileText size={16} /></span>
                            <span><strong>{file.fileName}</strong><small>{fileSizeLabel(file.sizeBytes)}</small></span>
                            <button type="button" className="adv-btn adv-btn-outline adv-btn-small" onClick={() => handleDownload(file)} disabled={downloadingId === file.id}>
                              <Download size={14} /> {downloadingId === file.id ? 'Opening…' : 'View'}
                            </button>
                          </div>
                        ))}
                      </div>
                    </div>
                  </div>
                  {can.managePayments ? (
                    <div className="adv-payment-footer">
                      <button
                        type="button"
                        className="adv-btn adv-btn-quiet adv-btn-danger-link"
                        onClick={() => openDialog({ type: 'deletePayment', payment })}
                      >
                        <Trash2 size={14} /> Remove payment
                      </button>
                    </div>
                  ) : null}
                </article>
              ))}
            </div>
          ) : detail.status !== 'Disbursed' ? (
            <EmptyState
              icon={FileText}
              title="No vendor payments yet"
              description="Once Finance disburses the full advance, you can record each bill paid with its activities here."
            />
          ) : null}
        </section>
      ) : null}

      {tab === 'history' ? (
        <section className="adv-card">
          <div className="adv-card-head">
            <div>
              <span className="adv-eyebrow">History</span>
              <h2>Event timeline</h2>
            </div>
            <span className="adv-count-pill">{detail.actions?.length || 0} entries</span>
          </div>
          {detail.actions?.length ? (
            <div className="adv-timeline">
              {detail.actions.map((action) => (
                <div className="adv-timeline-row" key={action.id}>
                  <span className="adv-timeline-dot"><Clock3 size={14} /></span>
                  <div>
                    <div className="adv-timeline-head">
                      <strong>{actionLabel(action.action)}</strong>
                      <small>{formatAdvanceDateTime(action.onDate)}</small>
                    </div>
                    <p>{action.byName || action.byUserName}{action.byUserName ? ` (${action.byUserName})` : ''}</p>
                    {action.fromStatus && action.toStatus && action.fromStatus !== action.toStatus ? (
                      <span className="adv-timeline-status">{advanceStatusLabel(action.fromStatus)} → {advanceStatusLabel(action.toStatus)}</span>
                    ) : null}
                    {action.remarks ? <blockquote>{action.remarks}</blockquote> : null}
                  </div>
                </div>
              ))}
            </div>
          ) : <EmptyState icon={Clock3} title="No history yet" description="Workflow actions will be recorded here." />}
        </section>
      ) : null}

      {dialog?.type === 'decision' ? (
        <DecisionModal
          detail={detail}
          mode={dialog.mode}
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onSubmit={(payload) => runAction('decision', () => advancesApi.decide(detail.id, payload))}
        />
      ) : null}
      {dialog?.type === 'disburse' ? (
        <DisbursementModal
          detail={detail}
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onSubmit={(payload) => runAction('disburse', () => advancesApi.addDisbursement(detail.id, payload))}
        />
      ) : null}
      {dialog?.type === 'vendor' ? (
        <VendorPaymentModal
          detail={detail}
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onSubmit={({ payload, files }) => runAction('vendor', () => advancesApi.addVendorPayment(detail.id, { payload, files }))}
        />
      ) : null}
      {dialog?.type === 'settlement' ? (
        <SettlementModal
          detail={detail}
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onSubmit={(payload) => runAction('settlement', () => advancesApi.submitSettlement(detail.id, payload))}
        />
      ) : null}
      {dialog?.type === 'close' ? (
        <CloseModal
          detail={detail}
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onSubmit={(payload) => runAction('close', () => advancesApi.close(detail.id, payload))}
        />
      ) : null}
      {dialog?.type === 'delete' ? (
        <ConfirmModal
          title="Delete draft advance?"
          message="This removes the draft event and its approval mail attachments. It cannot be undone."
          confirmLabel="Delete draft"
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onConfirm={() => runAction('delete', async () => { await advancesApi.remove(detail.id); return null }, { navigateTo: '/advances' })}
        />
      ) : null}
      {dialog?.type === 'deletePayment' ? (
        <ConfirmModal
          title="Remove vendor payment?"
          message={`Remove bill ${dialog.payment.billNumber} from ${dialog.payment.vendorName} for ${formatAdvanceMoney(dialog.payment.amount)}? The bill files and tagged activities for this payment will also be removed.`}
          confirmLabel="Remove payment"
          busy={Boolean(busy)}
          error={actionError}
          onClose={closeDialog}
          onConfirm={() => runAction('deletePayment', () => advancesApi.deleteVendorPayment(detail.id, dialog.payment.id))}
        />
      ) : null}
    </div>
  )
}

import { useEffect, useMemo, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Check, FileText, LoaderCircle, Store, Upload, X } from 'lucide-react'
import { adminApi } from '../../api/client'
import { normalizeBankName, readVendorBill } from '../../utils/billReader'
import { formatCurrency } from '../../utils/format'

const EMPTY_LIST = []
const BILL_ACCEPT = '.pdf,.jpg,.jpeg,.png,.webp,.bmp,.doc,.docx'
const MAX_BILL_STORAGE_BYTES = 10 * 1024 * 1024
const MOBILE_PATTERN = /^[6-9][0-9]{9}$/
const BANK_ACCOUNT_PATTERN = /^[0-9]{9,18}$/
const IFSC_PATTERN = /^[A-Z]{4}0[A-Z0-9]{6}$/
const PAN_PATTERN = /^[A-Z]{5}[0-9]{4}[A-Z]$/
const GST_PATTERN = /^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/

const SERVICE_TYPES = [
  'Catering',
  'Tent House & Furniture',
  'Sound & Lighting',
  'Printing & Stationery',
  'Transport & Vehicles',
  'Venue / Hall',
  'Event Management',
  'Farmer Meeting Services',
  'Other',
]

const FIELD_IDS = {
  vendorName: 'vendor-field-name',
  serviceType: 'vendor-field-service',
  mobile: 'vendor-field-mobile',
  address: 'vendor-field-address',
  bankAccountNumber: 'vendor-field-bank-account',
  ifscCode: 'vendor-field-ifsc',
  bankName: 'vendor-field-bank-name',
  panNumber: 'vendor-field-pan',
  gstNumber: 'vendor-field-gst',
  supplies: 'vendor-field-supplies',
  billAmount: 'vendor-field-bill-amount',
}

const BILL_FIELD_MAP = [
  { from: 'vendorName', key: 'vendorName', label: 'vendor name' },
  { from: 'serviceType', key: 'serviceType', label: 'type of service' },
  { from: 'mobile', key: 'mobile', label: 'mobile' },
  { from: 'address', key: 'address', label: 'address' },
  { from: 'bankAccountNumber', key: 'bankAccountNumber', label: 'bank account number' },
  { from: 'ifscCode', key: 'ifscCode', label: 'IFSC code' },
  { from: 'bankName', key: 'bankName', label: 'bank name' },
  { from: 'panNumber', key: 'panNumber', label: 'PAN' },
  { from: 'gstNumber', key: 'gstNumber', label: 'GST number' },
  { from: 'billAmount', key: 'billAmount', label: 'bill amount' },
  { from: 'suppliesText', key: 'suppliesText', label: 'supplies' },
]

function formatLabelList(labels) {
  if (!labels?.length) return ''
  if (labels.length === 1) return labels[0]
  return `${labels.slice(0, -1).join(', ')} and ${labels[labels.length - 1]}`
}

function keyOf(value) {
  return String(value || '').trim().toLowerCase()
}

const OWN_VENDOR_MARKER_PATTERN =
  /^\s*I\s*2\s*V(?:\s+(?:ORBIT|CONSULTING|WORLD|AGRI|FARMS?|TECH|INFOTECH|DIGITAL))?(?:\s+(?:PVT\.?|PRIVATE|LTD\.?|LIMITED|LLP))*\s*$/i

function vendorDisplayLabel(vendor) {
  const name = String(vendor?.vendorName || '').trim()
  const id = String(vendor?.vendorId || '').trim()
  if (name && id) return `${name} (${id})`
  return name || id || 'another vendor'
}

function uniqueSorted(values) {
  const seen = new Set()
  const names = []
  ;(values || []).forEach((value) => {
    const raw = String(value || '').trim()
    const key = raw.toLowerCase()
    if (!raw || seen.has(key)) return
    seen.add(key)
    names.push(raw)
  })
  return names.sort((a, b) => a.localeCompare(b))
}

function parseSupplyList(text) {
  const seen = new Set()
  const items = []
  String(text || '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
    .forEach((item) => {
      const key = item.toLowerCase()
      if (seen.has(key)) return
      seen.add(key)
      items.push(item)
    })
  return items
}

function digitsOnly(value, maxLength) {
  return String(value || '')
    .replace(/\D/g, '')
    .slice(0, maxLength)
}

function upperAlphaNumeric(value, maxLength) {
  return String(value || '')
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
    .slice(0, maxLength)
}

function sanitizeMoneyInput(value) {
  const cleaned = String(value || '').replace(/[^\d.]/g, '')
  const dot = cleaned.indexOf('.')
  if (dot < 0) return cleaned.slice(0, 12)
  return `${cleaned.slice(0, dot + 1)}${cleaned.slice(dot + 1).replace(/\./g, '').slice(0, 2)}`
}

function parseMoneyValue(value) {
  const raw = String(value ?? '').trim()
  if (!raw) return null
  const number = Number(raw.replace(/,/g, ''))
  if (!Number.isFinite(number) || number < 0) return null
  return Math.round(number * 100) / 100
}

function fileToBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => {
      const result = String(reader.result || '')
      const comma = result.indexOf(',')
      resolve(comma >= 0 ? result.slice(comma + 1) : result)
    }
    reader.onerror = () => reject(new Error('Could not read the bill file.'))
    reader.readAsDataURL(file)
  })
}

function inferBillMimeType(file) {
  if (file?.type) return file.type
  const lower = String(file?.name || '').toLowerCase()
  if (lower.endsWith('.pdf')) return 'application/pdf'
  if (lower.endsWith('.png')) return 'image/png'
  if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'image/jpeg'
  if (lower.endsWith('.webp')) return 'image/webp'
  if (lower.endsWith('.bmp')) return 'image/bmp'
  if (lower.endsWith('.doc')) return 'application/msword'
  if (lower.endsWith('.docx')) {
    return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
  }
  return 'application/octet-stream'
}

function formatBillUploadedAt(value) {
  if (!value) return '—'
  const normalized = String(value).replace(/([+-]\d{2})(\d{2})$/, '$1:$2')
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(date)
}

function base64ToBlob(contentBase64, mimeType) {
  const binary = window.atob(String(contentBase64 || ''))
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.charCodeAt(index)
  }
  return new Blob([bytes], { type: mimeType || 'application/octet-stream' })
}

/**
 * Add/Edit vendor dialog matching the vendor master reference layout:
 * bill helper, service + contact, cascading location, supplies, bank details,
 * tax details and active toggle. Extended fields are persisted by the API.
 */
export default function VendorFormModal({
  mode = 'add',
  row = null,
  vendors = EMPTY_LIST,
  vendorScope = null,
  geoOptions,
  geoLoading = false,
  geoError = null,
  onRetryGeo,
  notice = null,
  carry = null,
  onExistingVendor,
  onSubmit,
  onClose,
}) {
  const isEdit = mode === 'edit'
  const nameInputRef = useRef(null)
  const billInputRef = useRef(null)
  const [values, setValues] = useState(() => ({
    vendorName: row?.vendorName || '',
    serviceType: row?.serviceTypeName || '',
    mobile: row?.mobile || '',
    address: row?.address || '',
    country: row?.country || '',
    unit: row?.unit || '',
    squad: row?.squad || '',
    territory: row?.territory || '',
    suppliesText: (row?.supplies || []).join(', '),
    bankAccountNumber: row?.bankAccountNumber || '',
    ifscCode: row?.ifscCode || '',
    bankName: normalizeBankName(row?.bankName) || row?.bankName || '',
    panNumber: row?.panNumber || '',
    gstNumber: row?.gstNumber || '',
    billAmount: carry?.billAmount || '',
    active: row ? Boolean(row.active) : true,
  }))
  const [errors, setErrors] = useState({})
  const [apiError, setApiError] = useState(null)
  const [saving, setSaving] = useState(false)
  const [billReading, setBillReading] = useState(false)
  const [billProgress, setBillProgress] = useState(null)
  const [billNotice, setBillNotice] = useState(null)
  const [billDragOver, setBillDragOver] = useState(false)
  const [pendingBill, setPendingBill] = useState(() => carry?.pendingBill || null)
  const [billPreview, setBillPreview] = useState(null)
  const [billOpeningId, setBillOpeningId] = useState(null)
  const [billOpenError, setBillOpenError] = useState(null)
  const valuesRef = useRef(values)
  valuesRef.current = values
  const [ocrFilledKeys, setOcrFilledKeys] = useState([])
  const [reviewKeys, setReviewKeys] = useState([])
  const savedBills = Array.isArray(row?.bills) ? row.bills : EMPTY_LIST
  const savedBillsTotal = Number.isFinite(Number(row?.totalBillAmount))
    ? Number(row.totalBillAmount)
    : savedBills.reduce((sum, bill) => sum + (Number(bill.amount) || 0), 0)
  const currentBillAmount = parseMoneyValue(values.billAmount) || 0
  const totalBillAmount = savedBillsTotal + currentBillAmount

  const units = geoOptions?.units || EMPTY_LIST
  const squads = geoOptions?.squads || EMPTY_LIST
  const territories = geoOptions?.territories || EMPTY_LIST
  const locationDisabled = geoLoading || Boolean(geoError)

  // Operations Managers create vendors within the location scope mapped to
  // their account. Add mode auto-fills and restricts the location controls;
  // editing an existing vendor keeps its saved location.
  const applyScope = Boolean(vendorScope?.operationsManager) && !isEdit
  const allowedUnitNames = useMemo(
    () =>
      applyScope
        ? uniqueSorted(
            [...(vendorScope?.units || []), vendorScope?.unitName].filter(Boolean),
          )
        : [],
    [applyScope, vendorScope?.units, vendorScope?.unitName],
  )
  const allowedSquadNames = useMemo(
    () =>
      applyScope
        ? uniqueSorted(
            [...(vendorScope?.squads || []), vendorScope?.squadName].filter(Boolean),
          )
        : [],
    [applyScope, vendorScope?.squads, vendorScope?.squadName],
  )
  const allowedTerritoryNames = useMemo(
    () =>
      applyScope
        ? uniqueSorted(
            [...(vendorScope?.territories || []), vendorScope?.territoryName].filter(Boolean),
          )
        : [],
    [applyScope, vendorScope?.territories, vendorScope?.territoryName],
  )
  const scopeUnit = applyScope
    ? vendorScope?.unitName || (allowedUnitNames.length === 1 ? allowedUnitNames[0] : '')
    : ''
  const scopeSquad = applyScope
    ? vendorScope?.squadName || (allowedSquadNames.length === 1 ? allowedSquadNames[0] : '')
    : ''
  const scopeTerritory = applyScope
    ? vendorScope?.territoryName ||
      (allowedTerritoryNames.length === 1 ? allowedTerritoryNames[0] : '')
    : ''
  const countryLocked = Boolean(scopeUnit)
  const unitLocked = Boolean(scopeUnit)
  const squadLocked = Boolean(scopeSquad)
  const territoryLocked = Boolean(scopeTerritory)

  useEffect(() => {
    nameInputRef.current?.focus()
  }, [])

  useEffect(() => {
    const url = billPreview?.url
    return () => {
      if (url) URL.revokeObjectURL(url)
    }
  }, [billPreview])

  const closeBillPreview = () => setBillPreview(null)

  const showBlobPreview = (blob, fileName, mimeType, amount) => {
    const url = URL.createObjectURL(blob)
    setBillOpenError(null)
    setBillPreview({ url, fileName, mimeType: mimeType || blob.type, amount })
  }

  const handleOpenPendingBill = () => {
    if (!pendingBill?.contentBase64) return
    try {
      const blob = base64ToBlob(pendingBill.contentBase64, pendingBill.mimeType)
      showBlobPreview(blob, pendingBill.fileName, pendingBill.mimeType, currentBillAmount)
    } catch {
      setBillOpenError('Could not open the uploaded bill.')
    }
  }

  const handleOpenSavedBill = async (bill) => {
    if (!bill?.hasFile || !row?.id || billOpeningId) return
    setBillOpeningId(bill.id)
    setBillOpenError(null)
    try {
      const { blob, contentType } = await adminApi.vendorBillFile(row.id, bill.id)
      showBlobPreview(
        blob,
        bill.fileName || 'Bill',
        bill.mimeType || contentType,
        Number(bill.amount) || 0,
      )
    } catch (error) {
      setBillOpenError(error?.message || 'Could not open the bill file.')
    } finally {
      setBillOpeningId(null)
    }
  }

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

  // Fill cascading location defaults and align legacy casing with the Geo
  // catalogs once those small catalogs have loaded.
  useEffect(() => {
    if (!units.length && !squads.length && !territories.length) return
    setValues((current) => {
      let next = current
      const countries = uniqueSorted(units.map((item) => item.parent))
      if (countries.length > 0) {
        if (!next.country) {
          if (countries.length === 1) next = { ...next, country: countries[0] }
        } else {
          const countryMatch = countries.find(
            (country) => keyOf(country) === keyOf(next.country),
          )
          if (countryMatch && countryMatch !== next.country) {
            next = { ...next, country: countryMatch }
          }
        }
      }

      let unitRow = units.find((item) => keyOf(item.name) === keyOf(next.unit))
      if (!unitRow && next.squad) {
        const squadForUnit = squads.find(
          (item) => keyOf(item.name) === keyOf(next.squad),
        )
        if (squadForUnit) {
          unitRow = units.find(
            (item) => keyOf(item.name) === keyOf(squadForUnit.parent),
          )
        }
      }
      if (unitRow) {
        if (unitRow.name !== next.unit) next = { ...next, unit: unitRow.name }
        if (!next.country && unitRow.parent) {
          next = { ...next, country: unitRow.parent }
        }
      }

      const squadRow = squads.find((item) => keyOf(item.name) === keyOf(next.squad))
      if (squadRow && squadRow.name !== next.squad) {
        next = { ...next, squad: squadRow.name }
      }

      if (next.territory && next.squad) {
        const territoryRow = territories.find(
          (item) =>
            keyOf(item.parent) === keyOf(next.squad) &&
            keyOf(item.name) === keyOf(next.territory),
        )
        if (territoryRow && territoryRow.name !== next.territory) {
          next = { ...next, territory: territoryRow.name }
        }
      }
      return next
    })
  }, [units, squads, territories])

  // Apply the Operations Manager's mapped location to a new vendor as soon
  // as the scope (and optionally geo catalogs) arrives.
  useEffect(() => {
    if (!applyScope) return
    if (!scopeUnit && !scopeSquad && !scopeTerritory) return
    setValues((current) => {
      let next = current
      if (scopeUnit) {
        const unitRow = units.find((item) => keyOf(item.name) === keyOf(scopeUnit))
        const canonicalUnit = unitRow?.name || scopeUnit
        if (next.unit !== canonicalUnit) {
          next = {
            ...next,
            unit: canonicalUnit,
            squad: scopeSquad ? next.squad : '',
            territory: scopeTerritory ? next.territory : '',
          }
        }
        if (!next.country) {
          const countries = uniqueSorted(units.map((item) => item.parent))
          const country = unitRow?.parent || (countries.length === 1 ? countries[0] : '')
          if (country) next = { ...next, country }
        }
      }
      if (scopeSquad) {
        const squadRow = squads.find((item) => keyOf(item.name) === keyOf(scopeSquad))
        const canonicalSquad = squadRow?.name || scopeSquad
        if (next.squad !== canonicalSquad) {
          next = {
            ...next,
            squad: canonicalSquad,
            territory: scopeTerritory ? next.territory : '',
          }
        }
      }
      if (scopeTerritory) {
        const territoryRow = territories.find(
          (item) =>
            keyOf(item.name) === keyOf(scopeTerritory) &&
            (!next.squad || keyOf(item.parent) === keyOf(next.squad)),
        )
        const canonicalTerritory = territoryRow?.name || scopeTerritory
        if (next.territory !== canonicalTerritory) {
          next = { ...next, territory: canonicalTerritory }
        }
      }
      return next
    })
  }, [applyScope, scopeUnit, scopeSquad, scopeTerritory, units, squads, territories])

  const countryChoices = useMemo(() => {
    const names = uniqueSorted(units.map((item) => item.parent))
    if (values.country && !names.some((name) => keyOf(name) === keyOf(values.country))) {
      names.push(values.country)
    }
    return names.sort((a, b) => a.localeCompare(b))
  }, [units, values.country])

  const unitChoices = useMemo(() => {
    const names = uniqueSorted(
      units
        .filter((item) => !values.country || keyOf(item.parent) === keyOf(values.country))
        .filter((item) => item.active !== false)
        .filter(
          (item) =>
            allowedUnitNames.length === 0 ||
            allowedUnitNames.some((name) => keyOf(name) === keyOf(item.name)),
        )
        .map((item) => item.name),
    )
    if (values.unit && !names.some((name) => keyOf(name) === keyOf(values.unit))) {
      names.push(values.unit)
    }
    return names.sort((a, b) => a.localeCompare(b))
  }, [units, values.country, values.unit, allowedUnitNames])

  const squadChoices = useMemo(() => {
    const names = uniqueSorted(
      squads
        .filter((item) => keyOf(item.parent) === keyOf(values.unit))
        .filter((item) => item.active !== false)
        .filter(
          (item) =>
            allowedSquadNames.length === 0 ||
            allowedSquadNames.some((name) => keyOf(name) === keyOf(item.name)),
        )
        .map((item) => item.name),
    )
    if (values.squad && !names.some((name) => keyOf(name) === keyOf(values.squad))) {
      names.push(values.squad)
    }
    return names.sort((a, b) => a.localeCompare(b))
  }, [squads, values.unit, values.squad, allowedSquadNames])

  const territoryChoices = useMemo(() => {
    const names = uniqueSorted(
      territories
        .filter((item) => keyOf(item.parent) === keyOf(values.squad))
        .filter((item) => item.active !== false)
        .filter(
          (item) =>
            allowedTerritoryNames.length === 0 ||
            allowedTerritoryNames.some((name) => keyOf(name) === keyOf(item.name)),
        )
        .map((item) => item.name),
    )
    if (
      values.territory &&
      !names.some((name) => keyOf(name) === keyOf(values.territory))
    ) {
      names.push(values.territory)
    }
    return names.sort((a, b) => a.localeCompare(b))
  }, [territories, values.squad, values.territory, allowedTerritoryNames])

  const serviceChoices = useMemo(() => {
    const names = uniqueSorted(SERVICE_TYPES)
    if (values.serviceType && !names.some((name) => keyOf(name) === keyOf(values.serviceType))) {
      names.push(values.serviceType)
    }
    return names.sort((a, b) => a.localeCompare(b))
  }, [values.serviceType])

  const supplyTags = useMemo(
    () => parseSupplyList(values.suppliesText),
    [values.suppliesText],
  )

  const gstPanMismatch = useMemo(() => {
    const gst = values.gstNumber.trim()
    const pan = values.panNumber.trim()
    return (
      GST_PATTERN.test(gst) &&
      PAN_PATTERN.test(pan) &&
      gst.substring(2, 12) !== pan
    )
  }, [values.gstNumber, values.panNumber])

  const clearErrorKeys = (...keys) => {
    setErrors((current) => {
      if (!keys.some((key) => current[key])) return current
      const next = { ...current }
      keys.forEach((key) => delete next[key])
      return next
    })
  }

  const setValue = (key, value) => {
    setOcrFilledKeys((current) =>
      current.includes(key) ? current.filter((item) => item !== key) : current,
    )
    setReviewKeys((current) =>
      current.includes(key) ? current.filter((item) => item !== key) : current,
    )
    setValues((current) => ({ ...current, [key]: value }))
    setApiError(null)
    clearErrorKeys(key)
  }

  const fieldClass = (key, extra = '') =>
    [
      'vendors-field',
      extra,
      ocrFilledKeys.includes(key) ? 'is-ocr-filled' : '',
      reviewKeys.includes(key) ? 'needs-review' : '',
    ]
      .filter(Boolean)
      .join(' ')

  const renderReviewBadge = (key) =>
    reviewKeys.includes(key) ? (
      <span className="vendors-field-review" title="Please verify this OCR value">
        Needs review
      </span>
    ) : null

  const handleCountryChange = (event) => {
    const country = event.target.value
    setValues((current) => ({
      ...current,
      country,
      unit: '',
      squad: '',
      territory: '',
    }))
    setApiError(null)
    clearErrorKeys('unit', 'squad', 'territory')
  }

  const handleUnitChange = (event) => {
    const unit = event.target.value
    setValues((current) => ({
      ...current,
      unit,
      squad: '',
      territory: '',
    }))
    setApiError(null)
    clearErrorKeys('unit', 'squad', 'territory')
  }

  const handleSquadChange = (event) => {
    const squad = event.target.value
    setValues((current) => {
      const validNext = territories.some(
        (item) =>
          keyOf(item.parent) === keyOf(squad) &&
          keyOf(item.name) === keyOf(current.territory),
      )
      const sameAsSaved =
        Boolean(row) &&
        keyOf(row.squad) === keyOf(squad) &&
        keyOf(row.territory) === keyOf(current.territory)
      return {
        ...current,
        squad,
        territory: validNext || sameAsSaved ? current.territory : '',
      }
    })
    setApiError(null)
    clearErrorKeys('squad', 'territory')
  }

  const applyExtractedBill = (fields, fileName, meta = {}) => {
    const current = valuesRef.current
    const next = { ...current }
    const appliedKeys = []
    const appliedLabels = []
    const conflicts = []
    const missing = []

    BILL_FIELD_MAP.forEach(({ from, key, label }) => {
      const extracted = String(fields?.[from] ?? '').trim()
      const value = key === 'billAmount' ? sanitizeMoneyInput(extracted) : extracted
      if (!value) {
        missing.push(label)
        return
      }
      const existing = String(current[key] || '').trim()
      const replaceInternalMarker =
        key === 'vendorName' && OWN_VENDOR_MARKER_PATTERN.test(existing)
      // Master rule: OCR only fills empty fields. Never overwrite existing or
      // manually entered values; show a warning when the document differs.
      if (!existing || replaceInternalMarker) {
        next[key] = value
        appliedKeys.push(key)
        appliedLabels.push(label)
      } else if (keyOf(existing) !== keyOf(value)) {
        conflicts.push(label)
      }
    })

    const reviewSource = Array.isArray(meta.needsReview) ? meta.needsReview : []
    const appliedReviewKeys = appliedKeys.filter((key) => reviewSource.includes(key))
    setOcrFilledKeys(appliedKeys)
    setReviewKeys(appliedReviewKeys)

    if (appliedKeys.length > 0) {
      valuesRef.current = next
      setValues(next)
      setApiError(null)
      clearErrorKeys(...appliedKeys)
    }

    const language = meta?.detectedLanguage?.label || meta?.documentInfo?.detectedLanguage?.label
    const documentType = meta?.documentInfo?.documentType
    const invoiceNumber = meta?.documentInfo?.invoiceNumber
    const invoiceDate = meta?.documentInfo?.invoiceDate
    const ocrConfidence = Number(meta?.confidence)
    const extractionDetail = [
      language ? `Detected language: ${language}.` : '',
      Number.isFinite(ocrConfidence) && meta?.usedOcr
        ? `OCR confidence: ${Math.round(ocrConfidence)}%.`
        : '',
      documentType ? `Document: ${documentType}.` : '',
      invoiceNumber ? `Invoice no: ${invoiceNumber}.` : '',
      invoiceDate ? `Date: ${invoiceDate}.` : '',
    ]
      .filter(Boolean)
      .join(' ')
    const conflictDetail = conflicts.length
      ? `Kept what you entered for ${formatLabelList(conflicts)}; the bill shows something else.`
      : ''
    const missingDetail = missing.length
      ? `Not found on the bill: ${formatLabelList(missing)}.${
          missing.includes('bill amount') ? ' Enter the bill amount manually.' : ''
        }`
      : ''
    const reviewDetail = appliedReviewKeys.length
      ? `Please review: ${formatLabelList(
          BILL_FIELD_MAP.filter((item) => appliedReviewKeys.includes(item.key)).map(
            (item) => item.label,
          ),
        )}.`
      : ''

    if (appliedKeys.length > 0) {
      setBillNotice({
        tone: appliedReviewKeys.length > 0 ? 'info' : 'ok',
        title: `Filled ${appliedKeys.length} field${
          appliedKeys.length > 1 ? 's' : ''
        } from ${fileName}.`,
        detail: [extractionDetail, conflictDetail, missingDetail, reviewDetail]
          .filter(Boolean)
          .join(' '),
      })
      return
    }
    if (conflicts.length > 0) {
      setBillNotice({
        tone: 'info',
        title: 'Nothing was changed.',
        detail: [extractionDetail, `Kept what you entered for ${formatLabelList(conflicts)}.`]
          .filter(Boolean)
          .join(' '),
      })
      return
    }
    if (Object.keys(fields || {}).length > 0) {
      setBillNotice({
        tone: 'info',
        title: `The details on ${fileName} are already filled in.`,
        detail: [extractionDetail, missingDetail].filter(Boolean).join(' '),
      })
      return
    }
    setBillNotice({
      tone: 'error',
      title: `No vendor details found in ${fileName}.`,
      detail: 'Try a clearer, straight photo of the bill, or upload the original PDF.',
    })
  }

  const handleBill = async (file) => {
    if (!file || saving || billReading) return
    const name = file.name || 'bill'
    const lower = name.toLowerCase()
    const supported = BILL_ACCEPT.split(',').some((extension) =>
      lower.endsWith(extension),
    )
    if (!supported) {
      setBillNotice({
        tone: 'error',
        title: `Unsupported file: ${name}`,
        detail: 'Upload a PDF, photo (JPG, PNG, WEBP, BMP) or Word (.doc, .docx) bill.',
      })
      return
    }
    if (file.size > MAX_BILL_STORAGE_BYTES) {
      setBillNotice({
        tone: 'error',
        title: `File is too large: ${name}`,
        detail: 'Upload a bill smaller than 10 MB so it can be saved with the vendor.',
      })
      return
    }

    setOcrFilledKeys([])
    setReviewKeys([])
    setBillReading(true)
    setBillNotice(null)
    setBillProgress({ label: 'Reading bill file', percent: null })
    try {
      const mimeType = inferBillMimeType(file)
      const contentBase64 = await fileToBase64(file)
      setPendingBill({
        fileName: name,
        mimeType,
        sizeBytes: file.size,
        contentBase64,
      })
      setBillOpenError(null)
      const result = await readVendorBill(file, (progress) => {
        if (progress) setBillProgress(progress)
      })
      applyExtractedBill(result.fields, name, result)
    } catch (error) {
      setBillNotice({
        tone: 'error',
        title: `Could not read ${name}.`,
        detail:
          (error?.message ||
            'Try a clearer, straight photo of the bill, or upload the original PDF.') +
          ' The file is attached; enter the amount and save to keep it.',
      })
    } finally {
      setBillReading(false)
      setBillProgress(null)
    }
  }

  const handleBillPicked = (event) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    handleBill(file)
  }

  const handleBillDrop = (event) => {
    if (!event.dataTransfer?.types?.includes('Files')) return
    event.preventDefault()
    setBillDragOver(false)
    const file = event.dataTransfer.files?.[0]
    handleBill(file)
  }

  const focusFirstError = (nextErrors) => {
    const firstKey = Object.keys(nextErrors)[0]
    if (!firstKey) return
    requestAnimationFrame(() => {
      const element =
        firstKey === 'vendorName'
          ? nameInputRef.current
          : document.getElementById(FIELD_IDS[firstKey])
      element?.focus()
      element?.scrollIntoView?.({ block: 'center', behavior: 'smooth' })
    })
  }

  const findDuplicateBankVendor = () => {
    const bankAccountNumber = values.bankAccountNumber.trim()
    const ifscCode = values.ifscCode.trim().toUpperCase()
    if (
      !BANK_ACCOUNT_PATTERN.test(bankAccountNumber) ||
      !IFSC_PATTERN.test(ifscCode)
    ) {
      return null
    }
    const selfId = row?.id == null ? '' : String(row.id)
    return (
      (vendors || []).find((vendor) => {
        if (String(vendor?.id ?? '') === selfId) return false
        const existingAccount = String(vendor?.bankAccountNumber || '').trim()
        const existingIfsc = String(vendor?.ifscCode || '').trim().toUpperCase()
        return (
          existingAccount &&
          existingIfsc &&
          existingAccount === bankAccountNumber &&
          existingIfsc === ifscCode
        )
      }) || null
    )
  }

  const validate = () => {
    const nextErrors = {}
    const vendorName = values.vendorName.trim()
    const selfId = row?.id == null ? '' : String(row.id)
    const otherVendors = (vendors || []).filter(
      (vendor) => String(vendor?.id ?? '') !== selfId,
    )

    if (!vendorName) {
      nextErrors.vendorName = 'Please enter Vendor name'
    } else if (OWN_VENDOR_MARKER_PATTERN.test(vendorName)) {
      nextErrors.vendorName = 'Enter the actual vendor name, not I2V.'
    } else if (vendorName.length > 150) {
      nextErrors.vendorName = 'Vendor name must be 150 characters or fewer'
    } else if (otherVendors.some((vendor) => keyOf(vendor.vendorName) === keyOf(vendorName))) {
      nextErrors.vendorName = 'A vendor with this name already exists.'
    }

    if (!values.serviceType.trim()) {
      nextErrors.serviceType = 'Please select Type of service'
    }

    const mobile = values.mobile.trim()
    if (mobile && !MOBILE_PATTERN.test(mobile)) {
      nextErrors.mobile = 'Mobile must be a 10-digit number starting with 6-9.'
    }
    if (values.address.length > 500) {
      nextErrors.address = 'Address must be 500 characters or fewer.'
    }
    if (values.suppliesText.length > 500) {
      nextErrors.supplies = 'Supplies must be 500 characters or fewer.'
    }

    const bankAccountNumber = values.bankAccountNumber.trim()
    if (!bankAccountNumber) {
      nextErrors.bankAccountNumber = 'Please enter Bank account number'
    } else if (!BANK_ACCOUNT_PATTERN.test(bankAccountNumber)) {
      nextErrors.bankAccountNumber = 'Bank account number must contain 9 to 18 digits.'
    }

    const ifscCode = values.ifscCode.trim()
    if (!ifscCode) {
      nextErrors.ifscCode = 'Please enter IFSC code'
    } else if (!IFSC_PATTERN.test(ifscCode)) {
      nextErrors.ifscCode = 'IFSC code must look like SBIN0001234.'
    } else if (isEdit) {
      const duplicateBankVendor = findDuplicateBankVendor()
      if (duplicateBankVendor) {
        const normalizedIfsc = ifscCode.toUpperCase()
        nextErrors.bankAccountNumber = `Bank account ${bankAccountNumber} with IFSC ${normalizedIfsc} is already registered to ${vendorDisplayLabel(duplicateBankVendor)}. Use the existing vendor to add the bill.`
        nextErrors.ifscCode = 'This bank account + IFSC already belongs to another vendor.'
      }
    }

    const bankName = values.bankName.trim()
    if (!bankName) {
      nextErrors.bankName = 'Please enter Bank name'
    } else if (bankName.length > 100) {
      nextErrors.bankName = 'Bank name must be 100 characters or fewer.'
    }

    const panNumber = values.panNumber.trim()
    if (panNumber) {
      if (!PAN_PATTERN.test(panNumber)) {
        nextErrors.panNumber = 'PAN number must look like ABCDE1234F.'
      } else if (
        otherVendors.some((vendor) => keyOf(vendor.panNumber) === keyOf(panNumber))
      ) {
        nextErrors.panNumber = 'This PAN number is already used by another vendor.'
      }
    }

    const gstNumber = values.gstNumber.trim()
    if (gstNumber) {
      if (!GST_PATTERN.test(gstNumber)) {
        nextErrors.gstNumber = 'GST number must be a valid 15-character GSTIN.'
      } else if (
        otherVendors.some((vendor) => keyOf(vendor.gstNumber) === keyOf(gstNumber))
      ) {
        nextErrors.gstNumber = 'This GST number is already used by another vendor.'
      }
    }

    const billAmount = parseMoneyValue(values.billAmount)
    if (values.billAmount.trim() && billAmount === null) {
      nextErrors.billAmount = 'Please enter a valid bill amount.'
    } else if (billAmount !== null && billAmount > 1_000_000_000_000) {
      nextErrors.billAmount = 'Bill amount is too large.'
    } else if (pendingBill && (!billAmount || billAmount <= 0)) {
      nextErrors.billAmount = 'Please enter the bill amount.'
    }

    return nextErrors
  }

  const handleSave = async (event) => {
    event?.preventDefault()
    if (saving) return

    const carryBill = { pendingBill, billAmount: values.billAmount }

    if (!isEdit) {
      const duplicateBankVendor = findDuplicateBankVendor()
      if (duplicateBankVendor) {
        const bankAccountNumber = values.bankAccountNumber.trim()
        const ifscCode = values.ifscCode.trim().toUpperCase()
        const label = vendorDisplayLabel(duplicateBankVendor)
        if (typeof onExistingVendor === 'function') {
          onExistingVendor(
            duplicateBankVendor,
            `Bank account ${bankAccountNumber} with IFSC ${ifscCode} already belongs to ${label}. Opened the existing vendor instead.`,
            carryBill,
          )
          return
        }
        const message = `Bank account ${bankAccountNumber} with IFSC ${ifscCode} is already registered to ${label}. Use the existing vendor to add the bill.`
        setErrors((current) => ({
          ...current,
          bankAccountNumber: message,
          ifscCode: 'This bank account + IFSC already belongs to another vendor.',
        }))
        setApiError(message)
        focusFirstError({ bankAccountNumber: message })
        return
      }
    }

    const nextErrors = validate()
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) {
      focusFirstError(nextErrors)
      return
    }

    const normalizedBillAmount = parseMoneyValue(values.billAmount)
    const newBills = pendingBill
      ? [{
          fileName: pendingBill.fileName,
          mimeType: pendingBill.mimeType,
          contentBase64: pendingBill.contentBase64,
          sizeBytes: pendingBill.sizeBytes,
          amount: normalizedBillAmount,
          uploadedAt: new Date().toISOString(),
        }]
      : []
    const payload = {
      vendorName: values.vendorName.trim(),
      serviceTypeName: values.serviceType.trim(),
      mobile: values.mobile.trim(),
      address: values.address.trim(),
      country: values.country.trim(),
      unit: values.unit.trim(),
      squad: values.squad.trim(),
      territory: values.territory.trim(),
      supplies: supplyTags,
      bankAccountNumber: values.bankAccountNumber.trim(),
      ifscCode: values.ifscCode.trim(),
      bankName: normalizeBankName(values.bankName) || values.bankName.trim().replace(/\s+/g, ' '),
      panNumber: values.panNumber.trim(),
      gstNumber: values.gstNumber.trim(),
      active: Boolean(values.active),
      billAmount: newBills.length ? null : (normalizedBillAmount > 0 ? normalizedBillAmount : null),
      newBills,
    }

    setSaving(true)
    setApiError(null)
    try {
      await onSubmit?.(payload)
    } catch (error) {
      const existingVendorId = error?.details?.existingVendorId
      if (!isEdit && existingVendorId != null && typeof onExistingVendor === 'function') {
        const existingVendor = (vendors || []).find(
          (vendor) => String(vendor?.id ?? '') === String(existingVendorId),
        )
        if (existingVendor) {
          const bankAccountNumber = values.bankAccountNumber.trim()
          const ifscCode = values.ifscCode.trim().toUpperCase()
          onExistingVendor(
            existingVendor,
            `Bank account ${bankAccountNumber} with IFSC ${ifscCode} already belongs to ${vendorDisplayLabel(existingVendor)}. Opened the existing vendor instead.`,
            carryBill,
          )
          return
        }
      }
      const message = error?.message || 'The vendor could not be saved.'
      const fieldErrors = {}
      if (/vendor name|vendor with this name/i.test(message)) {
        fieldErrors.vendorName = message
      } else if (/pan/i.test(message)) {
        fieldErrors.panNumber = message
      } else if (/gst/i.test(message)) {
        fieldErrors.gstNumber = message
      } else if (/already registered to/i.test(message) && /ifsc/i.test(message)) {
        fieldErrors.bankAccountNumber = message
        fieldErrors.ifscCode = 'This bank account + IFSC already belongs to another vendor.'
      } else if (/ifsc/i.test(message)) {
        fieldErrors.ifscCode = message
      } else if (/account/i.test(message)) {
        fieldErrors.bankAccountNumber = message
      } else if (/mobile/i.test(message)) {
        fieldErrors.mobile = message
      } else if (/service/i.test(message)) {
        fieldErrors.serviceType = message
      } else if (/bank name/i.test(message)) {
        fieldErrors.bankName = message
      } else if (/bill/i.test(message)) {
        fieldErrors.billAmount = message
      }
      if (Object.keys(fieldErrors).length > 0) {
        setErrors((current) => ({ ...current, ...fieldErrors }))
        focusFirstError(fieldErrors)
      }
      setApiError(message)
    } finally {
      setSaving(false)
    }
  }

  const active = Boolean(values.active)

  return createPortal(
    <div
      className="modal-backdrop vendors-modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !saving) onClose()
      }}
    >
      <section
        className="vendors-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="vendors-modal-title"
      >
        <header className="vendors-modal-head">
          <div className="vendors-modal-heading">
            <span className="vendors-modal-icon" aria-hidden="true">
              <Store size={20} />
            </span>
            <div>
              <h2 id="vendors-modal-title" className="vendors-modal-title">
                {isEdit ? 'Edit vendor' : 'Add vendor'}
              </h2>
              <p>Name, service, contact, location, supplies, bank and tax details</p>
            </div>
          </div>
          <button
            type="button"
            className="vendors-modal-close"
            onClick={onClose}
            disabled={saving}
            aria-label="Close"
          >
            <X size={20} aria-hidden="true" />
          </button>
        </header>

        <form className="vendors-form" onSubmit={handleSave} noValidate>
          <div className="vendors-form-body">
            {notice ? (
              <div className="vendors-redirect-banner" role="status" aria-live="polite">
                <strong>Existing vendor opened</strong>
                <span>{notice}</span>
              </div>
            ) : null}

            <div
              className={`vendors-bill ${billDragOver ? 'is-dragover' : ''} ${
                billReading ? 'is-busy' : ''
              }`}
              onDragOver={(event) => {
                if (!event.dataTransfer?.types?.includes('Files')) return
                event.preventDefault()
                if (!saving && !billReading) setBillDragOver(true)
              }}
              onDragLeave={() => setBillDragOver(false)}
              onDrop={handleBillDrop}
            >
              <span className="vendors-bill-icon" aria-hidden="true">
                {billReading ? (
                  <LoaderCircle size={19} className="is-spinning" />
                ) : (
                  <FileText size={19} />
                )}
              </span>
              <div className="vendors-bill-copy">
                <strong>
                  {billDragOver
                    ? 'Drop the bill to read it'
                    : billReading
                      ? 'Reading bill...'
                      : 'Fill from a bill'}
                </strong>
                <span>
                  GST invoice, quotation or work order (photo, PDF or Word). Detects
                  regional languages and fills empty fields in English only.
                </span>
              </div>
              <button
                type="button"
                className="vendors-bill-upload"
                onClick={() => billInputRef.current?.click()}
                disabled={saving || billReading}
              >
                {billReading ? (
                  <LoaderCircle size={15} className="is-spinning" aria-hidden="true" />
                ) : (
                  <Upload size={15} aria-hidden="true" />
                )}
                {billReading ? 'Reading...' : 'Upload bill'}
              </button>
              <input
                ref={billInputRef}
                type="file"
                accept={BILL_ACCEPT}
                className="vendors-bill-input"
                onChange={handleBillPicked}
                disabled={saving || billReading}
                tabIndex={-1}
                aria-hidden="true"
              />
            </div>

            {billReading ? (
              <div className="vendors-bill-progress" role="status" aria-live="polite">
                <div className="vendors-bill-progress-head">
                  <span>
                    <LoaderCircle size={14} className="is-spinning" aria-hidden="true" />
                    {billProgress?.label || 'Reading bill'}
                  </span>
                  {billProgress?.percent != null ? (
                    <strong>{billProgress.percent}%</strong>
                  ) : null}
                </div>
                <div className="vendors-bill-bar" aria-hidden="true">
                  <span
                    style={{
                      width: `${Math.max(4, Math.min(100, billProgress?.percent ?? 15))}%`,
                    }}
                  />
                </div>
              </div>
            ) : null}

            {billNotice ? (
              <div
                className={`vendors-bill-notice is-${billNotice.tone}`}
                role="status"
              >
                <div>
                  <strong>{billNotice.title}</strong>
                  <span>{billNotice.detail}</span>
                </div>
                <button
                  type="button"
                  onClick={() => setBillNotice(null)}
                  aria-label="Dismiss"
                >
                  <X size={14} aria-hidden="true" />
                </button>
              </div>
            ) : null}

            <div className="vendors-form-section vendors-bills-section">
              <div className="vendors-form-section-title">Bills and amount</div>
              <div className="vendors-bill-metrics">
                <div className="vendors-bill-metric">
                  <span>Current amount</span>
                  <strong>{formatCurrency(currentBillAmount)}</strong>
                </div>
                <div className="vendors-bill-metric is-total">
                  <span>Total amount</span>
                  <strong>{formatCurrency(totalBillAmount)}</strong>
                </div>
                <div className="vendors-bill-metric">
                  <span>Saved bills</span>
                  <strong>{savedBills.length}</strong>
                </div>
              </div>

              <div className="vendors-form-grid">
                <label
                  className={fieldClass('billAmount', errors.billAmount ? 'has-error' : '')}
                  htmlFor={FIELD_IDS.billAmount}
                >
                  <span className="vendors-field-label">
                    Bill amount{' '}
                    {pendingBill ? (
                      <em>*</em>
                    ) : (
                      <span className="vendors-label-optional">(optional)</span>
                    )}
                    {renderReviewBadge('billAmount')}
                  </span>
                  <input
                    id={FIELD_IDS.billAmount}
                    type="text"
                    inputMode="decimal"
                    maxLength={16}
                    autoComplete="off"
                    value={values.billAmount}
                    placeholder="e.g. 169920.00"
                    onChange={(event) =>
                      setValue('billAmount', sanitizeMoneyInput(event.target.value))
                    }
                    disabled={saving}
                  />
                  {errors.billAmount ? (
                    <span className="vendors-field-error">{errors.billAmount}</span>
                  ) : (
                    <span className="vendors-field-hint">
                      Current bill amount; the total updates automatically.
                    </span>
                  )}
                </label>

                <div className="vendors-field vendors-bill-uploaded">
                  <span className="vendors-field-label">Uploaded bill</span>
                  {pendingBill ? (
                    <div className="vendors-pending-bill">
                      <button
                        type="button"
                        className="vendors-pending-bill-open"
                        onClick={handleOpenPendingBill}
                        title="Open uploaded bill"
                      >
                        <span className="vendors-pending-bill-icon" aria-hidden="true">
                          <FileText size={16} />
                        </span>
                        <span className="vendors-pending-bill-copy">
                          <strong>{pendingBill.fileName}</strong>
                          <small>New bill · click to preview</small>
                        </span>
                      </button>
                      <button
                        type="button"
                        className="vendors-pending-bill-remove"
                        onClick={() => {
                          setPendingBill(null)
                          setValue('billAmount', '')
                        }}
                        aria-label="Remove uploaded bill"
                        title="Remove uploaded bill"
                        disabled={saving}
                      >
                        <X size={14} aria-hidden="true" />
                      </button>
                    </div>
                  ) : (
                    <p className="vendors-bill-empty">
                      Upload a bill above to attach it to this vendor.
                    </p>
                  )}
                </div>
              </div>

              <div className="vendors-bill-history">
                <div className="vendors-bill-history-head">
                  <span className="vendors-field-label">Vendor bills</span>
                  <span>{formatCurrency(savedBillsTotal)} saved</span>
                </div>
                {savedBills.length > 0 ? (
                  <div className="vendors-bill-list">
                    {savedBills.map((bill) => (
                      <div
                        key={bill.id}
                        className={`vendors-bill-row ${bill.hasFile ? '' : 'is-static'}`}
                      >
                        <span className="vendors-bill-row-icon" aria-hidden="true">
                          <FileText size={15} />
                        </span>
                        <span className="vendors-bill-row-copy">
                          <strong>{bill.fileName || 'Bill'}</strong>
                          <small>
                            {formatBillUploadedAt(bill.uploadedAt)}
                            {bill.hasFile ? ' · Click to open' : ' · Amount only'}
                          </small>
                        </span>
                        <span className="vendors-bill-row-amount">
                          {formatCurrency(bill.amount)}
                        </span>
                        {bill.hasFile ? (
                          <button
                            type="button"
                            className="vendors-bill-row-open"
                            onClick={() => handleOpenSavedBill(bill)}
                            disabled={billOpeningId === bill.id}
                          >
                            {billOpeningId === bill.id ? (
                              <LoaderCircle size={14} className="is-spinning" aria-hidden="true" />
                            ) : (
                              'Open'
                            )}
                          </button>
                        ) : (
                          <span className="vendors-bill-row-tag">Amount entry</span>
                        )}
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="vendors-bill-empty">No saved bills for this vendor yet.</p>
                )}
                {billOpenError ? (
                  <p className="vendors-field-error" role="alert">{billOpenError}</p>
                ) : null}
              </div>
            </div>

            <div className="vendors-form-grid">
              <label
                className={fieldClass('vendorName', errors.vendorName ? 'has-error' : '')}
                htmlFor={FIELD_IDS.vendorName}
              >
                <span className="vendors-field-label">
                  Vendor name <em>*</em>
                  {renderReviewBadge('vendorName')}
                </span>
                <input
                  ref={nameInputRef}
                  id={FIELD_IDS.vendorName}
                  type="text"
                  maxLength={150}
                  autoComplete="off"
                  value={values.vendorName}
                  placeholder="e.g. Annapurna Bhojanalay"
                  onChange={(event) => setValue('vendorName', event.target.value)}
                  disabled={saving}
                />
                {errors.vendorName ? (
                  <span className="vendors-field-error">{errors.vendorName}</span>
                ) : null}
              </label>

              <label
                className={fieldClass('serviceType', errors.serviceType ? 'has-error' : '')}
                htmlFor={FIELD_IDS.serviceType}
              >
                <span className="vendors-field-label">
                  Type of service <em>*</em>
                  {renderReviewBadge('serviceType')}
                </span>
                <select
                  id={FIELD_IDS.serviceType}
                  value={values.serviceType}
                  onChange={(event) => setValue('serviceType', event.target.value)}
                  disabled={saving}
                >
                  <option value="">Select service</option>
                  {serviceChoices.map((name) => (
                    <option key={name} value={name}>
                      {name}
                    </option>
                  ))}
                </select>
                {errors.serviceType ? (
                  <span className="vendors-field-error">{errors.serviceType}</span>
                ) : null}
              </label>
            </div>

            <div className="vendors-form-section">
              <div className="vendors-form-section-title">Contact</div>
              <div className="vendors-form-grid">
                <label
                  className={fieldClass('mobile', errors.mobile ? 'has-error' : '')}
                  htmlFor={FIELD_IDS.mobile}
                >
                  <span className="vendors-field-label">
                    Mobile <span className="vendors-label-optional">(optional)</span>
                    {renderReviewBadge('mobile')}
                  </span>
                  <input
                    id={FIELD_IDS.mobile}
                    type="text"
                    inputMode="numeric"
                    maxLength={10}
                    autoComplete="off"
                    value={values.mobile}
                    placeholder="10-digit mobile"
                    onChange={(event) => setValue('mobile', digitsOnly(event.target.value, 10))}
                    disabled={saving}
                  />
                  {errors.mobile ? (
                    <span className="vendors-field-error">{errors.mobile}</span>
                  ) : null}
                </label>

                <label
                  className={fieldClass('address', errors.address ? 'has-error' : '')}
                  htmlFor={FIELD_IDS.address}
                >
                  <span className="vendors-field-label">
                    Address <span className="vendors-label-optional">(optional)</span>
                    {renderReviewBadge('address')}
                  </span>
                  <input
                    id={FIELD_IDS.address}
                    type="text"
                    maxLength={500}
                    autoComplete="off"
                    value={values.address}
                    placeholder="e.g. Main Road, Tenali"
                    onChange={(event) => setValue('address', event.target.value)}
                    disabled={saving}
                  />
                  {errors.address ? (
                    <span className="vendors-field-error">{errors.address}</span>
                  ) : null}
                </label>
              </div>
            </div>

            <div className="vendors-form-section">
              <div className="vendors-form-section-title">Location</div>
              <div className="vendors-form-grid">
                <label className="vendors-field">
                  <span className="vendors-field-label">Country</span>
                  <select
                    value={values.country}
                    onChange={handleCountryChange}
                    disabled={saving || locationDisabled || countryLocked}
                    aria-label="Country"
                  >
                    <option value="">
                      {geoLoading ? 'Loading...' : 'Select country'}
                    </option>
                    {countryChoices.map((name) => (
                      <option key={name} value={name}>
                        {name}
                      </option>
                    ))}
                  </select>
                </label>

                <label className="vendors-field">
                  <span className="vendors-field-label">Unit</span>
                  <select
                    value={values.unit}
                    onChange={handleUnitChange}
                    disabled={
                      saving || locationDisabled || !values.country || unitLocked
                    }
                    aria-label="Unit"
                  >
                    <option value="">
                      {geoLoading ? 'Loading units...' : 'Select unit'}
                    </option>
                    {unitChoices.map((name) => (
                      <option key={name} value={name}>
                        {name}
                      </option>
                    ))}
                  </select>
                </label>

                <label className="vendors-field">
                  <span className="vendors-field-label">Squad</span>
                  <select
                    value={values.squad}
                    onChange={handleSquadChange}
                    disabled={
                      saving || locationDisabled || !values.unit || squadLocked
                    }
                    aria-label="Squad"
                  >
                    <option value="">
                      {geoLoading
                        ? 'Loading squads...'
                        : values.unit
                          ? 'Select squad'
                          : 'Choose unit first'}
                    </option>
                    {squadChoices.map((name) => (
                      <option key={name} value={name}>
                        {name}
                      </option>
                    ))}
                  </select>
                </label>

                <label className="vendors-field">
                  <span className="vendors-field-label">Territory</span>
                  <select
                    value={values.territory}
                    onChange={(event) => setValue('territory', event.target.value)}
                    disabled={
                      saving || locationDisabled || !values.squad || territoryLocked
                    }
                    aria-label="Territory"
                  >
                    <option value="">
                      {geoLoading
                        ? 'Loading territories...'
                        : values.squad
                          ? 'Select territory'
                          : 'Choose squad first'}
                    </option>
                    {territoryChoices.map((name) => (
                      <option key={name} value={name}>
                        {name}
                      </option>
                    ))}
                  </select>
                </label>
              </div>
              {applyScope &&
              (allowedUnitNames.length > 0 ||
                allowedSquadNames.length > 0 ||
                allowedTerritoryNames.length > 0) ? (
                <p className="vendors-scope-note">
                  Location is prefilled from your Operations Manager access.
                  {scopeUnit ? ` Unit: ${scopeUnit}.` : ''}
                  {scopeSquad ? ` Squad: ${scopeSquad}.` : ''}
                  {!scopeSquad && allowedSquadNames.length > 1
                    ? ' Choose one of your assigned squads.'
                    : ''}
                  {!scopeTerritory && allowedTerritoryNames.length > 1
                    ? ' Choose one of your assigned territories.'
                    : ''}
                </p>
              ) : null}
              {geoError ? (
                <div className="vendors-error-banner vendors-inline-error" role="alert">
                  <span>
                    Location options could not be loaded.{' '}
                    {geoError.message || 'Please try again.'}
                  </span>
                  {onRetryGeo ? (
                    <button type="button" onClick={onRetryGeo} disabled={saving}>
                      Retry
                    </button>
                  ) : null}
                </div>
              ) : null}
            </div>

            <div className="vendors-form-section">
              <div className="vendors-form-section-title">Supplies</div>
              <label
                className={fieldClass('suppliesText', `is-wide ${errors.supplies ? 'has-error' : ''}`)}
                htmlFor={FIELD_IDS.supplies}
              >
                <span className="vendors-field-label">
                  What they supply
                  {renderReviewBadge('suppliesText')}
                </span>
                <textarea
                  id={FIELD_IDS.supplies}
                  rows={2}
                  maxLength={500}
                  value={values.suppliesText}
                  placeholder="e.g. Meal, Snack, Tent, Sound"
                  onChange={(event) => setValue('suppliesText', event.target.value)}
                  disabled={saving}
                />
                <span className="vendors-field-hint">
                  Separate items with commas. Each item shows as a tag in the vendor
                  list.
                </span>
                {supplyTags.length > 0 ? (
                  <div className="vendors-tags vendors-form-tags">
                    {supplyTags.map((tag, index) => (
                      <span key={`${tag}-${index}`} className="vendors-tag">
                        {tag}
                      </span>
                    ))}
                  </div>
                ) : null}
                {errors.supplies ? (
                  <span className="vendors-field-error">{errors.supplies}</span>
                ) : null}
              </label>
            </div>

            <div className="vendors-form-section">
              <div className="vendors-form-section-title">Bank details</div>
              <div className="vendors-form-grid">
                <label
                  className={fieldClass(
                    'bankAccountNumber',
                    errors.bankAccountNumber ? 'has-error' : '',
                  )}
                  htmlFor={FIELD_IDS.bankAccountNumber}
                >
                  <span className="vendors-field-label">
                    Bank account number <em>*</em>
                    {renderReviewBadge('bankAccountNumber')}
                  </span>
                  <input
                    id={FIELD_IDS.bankAccountNumber}
                    type="text"
                    inputMode="numeric"
                    maxLength={18}
                    autoComplete="off"
                    value={values.bankAccountNumber}
                    placeholder="9 to 18 digits"
                    onChange={(event) =>
                      setValue(
                        'bankAccountNumber',
                        digitsOnly(event.target.value, 18),
                      )
                    }
                    disabled={saving}
                  />
                  {errors.bankAccountNumber ? (
                    <span className="vendors-field-error">
                      {errors.bankAccountNumber}
                    </span>
                  ) : null}
                </label>

                <label
                  className={fieldClass('ifscCode', errors.ifscCode ? 'has-error' : '')}
                  htmlFor={FIELD_IDS.ifscCode}
                >
                  <span className="vendors-field-label">
                    IFSC code <em>*</em>
                    {renderReviewBadge('ifscCode')}
                  </span>
                  <input
                    id={FIELD_IDS.ifscCode}
                    type="text"
                    maxLength={11}
                    autoComplete="off"
                    autoCapitalize="characters"
                    spellCheck={false}
                    value={values.ifscCode}
                    placeholder="e.g. SBIN0001234"
                    onChange={(event) =>
                      setValue(
                        'ifscCode',
                        upperAlphaNumeric(event.target.value, 11),
                      )
                    }
                    disabled={saving}
                  />
                  {errors.ifscCode ? (
                    <span className="vendors-field-error">{errors.ifscCode}</span>
                  ) : null}
                </label>

                <label
                  className={fieldClass('bankName', `is-wide ${errors.bankName ? 'has-error' : ''}`)}
                  htmlFor={FIELD_IDS.bankName}
                >
                  <span className="vendors-field-label">
                    Bank name <em>*</em>
                    {renderReviewBadge('bankName')}
                  </span>
                  <input
                    id={FIELD_IDS.bankName}
                    type="text"
                    maxLength={100}
                    autoComplete="off"
                    value={values.bankName}
                    placeholder="e.g. State Bank of India"
                    onChange={(event) => setValue('bankName', event.target.value)}
                    onBlur={() => {
                      const normalized =
                        normalizeBankName(values.bankName) ||
                        values.bankName.trim().replace(/\s+/g, ' ')
                      if (normalized !== values.bankName) setValue('bankName', normalized)
                    }}
                    disabled={saving}
                  />
                  {errors.bankName ? (
                    <span className="vendors-field-error">{errors.bankName}</span>
                  ) : null}
                </label>
              </div>
            </div>

            <div className="vendors-form-section">
              <div className="vendors-form-section-title">Tax details</div>
              <div className="vendors-form-grid">
                <label
                  className={fieldClass('panNumber', errors.panNumber ? 'has-error' : '')}
                  htmlFor={FIELD_IDS.panNumber}
                >
                  <span className="vendors-field-label">
                    PAN number <span className="vendors-label-optional">(optional)</span>
                    {renderReviewBadge('panNumber')}
                  </span>
                  <input
                    id={FIELD_IDS.panNumber}
                    type="text"
                    maxLength={10}
                    autoComplete="off"
                    autoCapitalize="characters"
                    spellCheck={false}
                    value={values.panNumber}
                    placeholder="e.g. ABCDE1234F"
                    onChange={(event) =>
                      setValue(
                        'panNumber',
                        upperAlphaNumeric(event.target.value, 10),
                      )
                    }
                    disabled={saving}
                  />
                  {errors.panNumber ? (
                    <span className="vendors-field-error">{errors.panNumber}</span>
                  ) : null}
                </label>

                <label
                  className={fieldClass('gstNumber', errors.gstNumber ? 'has-error' : '')}
                  htmlFor={FIELD_IDS.gstNumber}
                >
                  <span className="vendors-field-label">
                    GST number{' '}
                    <span className="vendors-label-optional">(if available)</span>
                    {renderReviewBadge('gstNumber')}
                  </span>
                  <input
                    id={FIELD_IDS.gstNumber}
                    type="text"
                    maxLength={15}
                    autoComplete="off"
                    autoCapitalize="characters"
                    spellCheck={false}
                    value={values.gstNumber}
                    placeholder="e.g. 36ABCDE1234F1Z5"
                    onChange={(event) =>
                      setValue(
                        'gstNumber',
                        upperAlphaNumeric(event.target.value, 15),
                      )
                    }
                    disabled={saving}
                  />
                  {errors.gstNumber ? (
                    <span className="vendors-field-error">{errors.gstNumber}</span>
                  ) : null}
                  {gstPanMismatch ? (
                    <span className="vendors-gst-warning">
                      This GST number does not contain the PAN entered
                    </span>
                  ) : null}
                </label>
              </div>
            </div>

            <div className="vendors-form-status">
              <button
                type="button"
                role="switch"
                aria-checked={active}
                aria-label="Active vendor"
                className={`vendors-toggle ${active ? 'is-on' : ''}`}
                onClick={() => !saving && setValue('active', !active)}
                disabled={saving}
              >
                <span className="vendors-toggle-knob" />
              </button>
              <div>
                <strong>{active ? 'Active' : 'Inactive'}</strong>
                <span>
                  Only active vendors can be picked in advances and head-office
                  supplies.
                </span>
              </div>
            </div>

            {apiError ? (
              <p className="vendors-error-banner" role="alert">
                {apiError}
              </p>
            ) : null}
          </div>

          <footer className="vendors-modal-actions">
            <button
              type="button"
              className="vendors-btn-secondary"
              onClick={onClose}
              disabled={saving}
            >
              Cancel
            </button>
            <button type="submit" className="vendors-btn-primary" disabled={saving}>
              {saving ? (
                'Saving\u2026'
              ) : (
                <>
                  <Check size={16} aria-hidden="true" />
                  {isEdit ? 'Save changes' : 'Add vendor'}
                </>
              )}
            </button>
          </footer>
        </form>
      </section>

      {billPreview ? (
        <div
          className="vendors-bill-preview-backdrop"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) closeBillPreview()
          }}
        >
          <section
            className="vendors-bill-preview"
            role="dialog"
            aria-modal="true"
            aria-label={`Bill preview: ${billPreview.fileName}`}
          >
            <header className="vendors-bill-preview-head">
              <div className="vendors-bill-preview-title">
                <strong>{billPreview.fileName}</strong>
                <span>
                  {formatCurrency(billPreview.amount || 0)}
                  {billPreview.mimeType ? ` · ${billPreview.mimeType}` : ''}
                </span>
              </div>
              <div className="vendors-bill-preview-actions">
                <a
                  href={billPreview.url}
                  target="_blank"
                  rel="noreferrer"
                  className="vendors-bill-preview-link"
                >
                  Open in new tab
                </a>
                <button
                  type="button"
                  className="vendors-modal-close"
                  onClick={closeBillPreview}
                  aria-label="Close bill preview"
                >
                  <X size={20} aria-hidden="true" />
                </button>
              </div>
            </header>
            <div className="vendors-bill-preview-body">
              {String(billPreview.mimeType || '').startsWith('image/') ? (
                <img src={billPreview.url} alt={billPreview.fileName} />
              ) : String(billPreview.mimeType || '').includes('pdf') ? (
                <iframe src={billPreview.url} title={billPreview.fileName} />
              ) : (
                <div className="vendors-bill-preview-fallback">
                  <FileText size={30} aria-hidden="true" />
                  <p>Preview is not available for this file type.</p>
                  <a href={billPreview.url} download={billPreview.fileName}>
                    Download bill
                  </a>
                </div>
              )}
            </div>
          </section>
        </div>
      ) : null}
    </div>,
    document.body,
  )
}

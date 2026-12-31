import { getAccessToken } from '../auth/session'

const configuredBase = import.meta.env.VITE_API_URL || 'http://localhost:8080/api'
export const API_BASE = configuredBase.replace(/\/+$/, '')

const API_ORIGIN = /\/api(?:\/|$)/.test(API_BASE)
  ? API_BASE.replace(/\/api(?:[/?].*)?$/, '')
  : API_BASE.replace(/\/+$/, '')

/**
 * Resolves media paths stored by the mobile backend (for example
 * `/api/mobile/farmer-meetings/photos/...`) against the API origin so image
 * tags do not request them from the Vite dev server or web frontend origin.
 */
export function resolveMediaUrl(value) {
  const url = typeof value === 'string' ? value.trim() : ''
  if (!url) return ''
  if (/^(https?:|data:|blob:)/i.test(url)) return url
  if (url.startsWith('//')) return `https:${url}`
  if (url.startsWith('/')) {
    // Bust any previously cached dark copies of mobile photos that were
    // reprocessed in place with corrected color.
    const separator = url.includes('?') ? '&' : '?'
    const version = url.startsWith('/api/mobile/') ? `${separator}v=2` : ''
    return `${API_ORIGIN}${url}${version}`
  }
  return url
}

// Reuse identical GET results during page navigation. This avoids rescanning
// the unindexed Azure heap when users switch between tabs and return within
// the freshness window. Successful writes invalidate the cache immediately.
const GET_CACHE_TTL_MS = 90_000
const GET_CACHE_MAX_ENTRIES = 100
const getCache = new Map()

export function clearApiGetCache() {
  getCache.clear()
}

function cacheGet(key) {
  const entry = getCache.get(key)
  if (!entry) return undefined
  if (entry.expiresAt <= Date.now()) {
    getCache.delete(key)
    return undefined
  }
  // LRU: refresh the insertion order for a cache hit.
  getCache.delete(key)
  getCache.set(key, entry)
  return entry.payload
}

function cacheSet(key, payload) {
  getCache.delete(key)
  getCache.set(key, { payload, expiresAt: Date.now() + GET_CACHE_TTL_MS })
  while (getCache.size > GET_CACHE_MAX_ENTRIES) {
    getCache.delete(getCache.keys().next().value)
  }
}

export class ApiError extends Error {
  constructor(message, status = 0, details = null) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.details = details
  }
}

function buildQuery(params = {}) {
  const searchParams = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value === null || value === undefined || value === '') return
    if (Array.isArray(value)) {
      value.forEach((item) => {
        if (item === null || item === undefined || item === '') return
        searchParams.append(key, String(item))
      })
      return
    }
    searchParams.set(key, String(value))
  })
  const query = searchParams.toString()
  return query ? `?${query}` : ''
}

async function request(path, { method = 'GET', body, signal, fresh = false } = {}) {
  const url = `${API_BASE}${path}`
  const isGet = method === 'GET'
  const cacheable = isGet && !fresh
  const accessToken =
    path === '/auth/login' || path === '/auth/sso/exchange'
      ? null
      : getAccessToken()
  // Never reuse a cached response across different signed-in sessions. The
  // URL alone is not unique to a user (e.g. after switching Field Officer -> Admin).
  const cacheKey = `${accessToken || 'anon'}|${url}`
  if (cacheable) {
    const cached = cacheGet(cacheKey)
    if (cached !== undefined) return cached
  }

  let response
  try {
    response = await fetch(url, {
      method,
      headers: {
        Accept: 'application/json',
        ...(body ? { 'Content-Type': 'application/json' } : {}),
        ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(
      'The attendance API could not be reached. Make sure the Spring Boot backend is running on port 8080.',
      0,
      error,
    )
  }

  let payload = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    try {
      payload = await response.json()
    } catch {
      payload = null
    }
  }

  if (!response.ok) {
    const detail = payload?.detail || payload?.message || payload?.title
    let message =
      detail || `The attendance API returned an error (HTTP ${response.status}).`
    if (response.status >= 500) {
      if (!(response.status === 503 && typeof detail === 'string' && detail.trim())) {
        message =
          'The database could not be reached — your internet IP may not be allowed by the Azure firewall. Add your current IP (api.ipify.org) on the Azure SQL server and try again.'
      }
    }
    throw new ApiError(message, response.status, payload)
  }

  if (cacheable) {
    cacheSet(cacheKey, payload)
  } else if (!isGet) {
    getCache.clear()
  }

  return payload
}

async function requestBlob(path, { signal } = {}) {
  const url = `${API_BASE}${path}`
  const accessToken = getAccessToken()
  let response
  try {
    response = await fetch(url, {
      headers: {
        Accept: '*/*',
        ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      },
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(
      'The attendance API could not be reached. Make sure the Spring Boot backend is running on port 8080.',
      0,
      error,
    )
  }
  if (!response.ok) {
    let payload = null
    try {
      payload = await response.json()
    } catch {
      payload = null
    }
    const detail = payload?.detail || payload?.message || payload?.title
    throw new ApiError(
      detail || `The file could not be opened (HTTP ${response.status}).`,
      response.status,
      payload,
    )
  }
  const blob = await response.blob()
  return {
    blob,
    contentType: response.headers.get('content-type') || blob.type || 'application/octet-stream',
  }
}

async function uploadRequest(path, { method = 'POST', formData, signal } = {}) {
  const url = `${API_BASE}${path}`
  const accessToken = getAccessToken()
  let response
  try {
    response = await fetch(url, {
      method,
      headers: {
        Accept: 'application/json',
        ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      },
      body: formData,
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(
      'The attendance API could not be reached. Make sure the Spring Boot backend is running on port 8080.',
      0,
      error,
    )
  }
  let payload = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    try {
      payload = await response.json()
    } catch {
      payload = null
    }
  }
  if (!response.ok) {
    const detail = payload?.detail || payload?.message || payload?.title
    let message = detail || `The request could not be completed (HTTP ${response.status}).`
    if (response.status >= 500) {
      if (!(response.status === 503 && typeof detail === 'string' && detail.trim())) {
        message =
          'The database could not be reached — your internet IP may not be allowed by the Azure firewall. Add your current IP (api.ipify.org) on the Azure SQL server and try again.'
      }
    }
    throw new ApiError(message, response.status, payload)
  }
  getCache.clear()
  return payload
}

export const authApi = {
  login({ username, password }, signal) {
    return request('/auth/login', {
      method: 'POST',
      body: { username, password },
      signal,
    })
  },
  ssoExchange({ code, codeVerifier, redirectUri }, signal) {
    return request('/auth/sso/exchange', {
      method: 'POST',
      body: { code, codeVerifier, redirectUri },
      signal,
    })
  },
  me(signal) {
    return request('/auth/me', { signal })
  },
  features(signal) {
    return request('/auth/features', { signal })
  },
  avatar(signal) {
    const accessToken = getAccessToken()
    return fetch(`${API_BASE}/auth/avatar`, {
      headers: {
        Accept: 'image/*',
        ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      },
      cache: 'no-store',
      signal,
    }).then((response) => {
      if (!response.ok) {
        throw new ApiError(
          `Employee photo is not available (HTTP ${response.status}).`,
          response.status,
        )
      }
      return response.blob()
    })
  },
}

function dateParams(startDate, endDate) {
  return { startDate, endDate }
}

export const attendanceApi = {
  meta(signal) {
    return request('/attendance/meta', { signal })
  },

  units({ startDate, endDate }, signal) {
    return request(`/attendance/units${buildQuery(dateParams(startDate, endDate))}`, {
      signal,
    })
  },

  squads({ unitId, startDate, endDate }, signal) {
    return request(
      `/attendance/squads${buildQuery({ unitId, ...dateParams(startDate, endDate) })}`,
      { signal },
    )
  },

  territories({ squadId, startDate, endDate }, signal) {
    return request(
      `/attendance/territories${buildQuery({ squadId, ...dateParams(startDate, endDate) })}`,
      { signal },
    )
  },

  records(
    {
      startDate,
      endDate,
      unitId,
      squadId,
      territoryId,
      blankHierarchy,
      status,
      search,
      page,
      size,
    },
    signal,
  ) {
    return request(
      `/attendance/records${buildQuery({
        startDate,
        endDate,
        unitId,
        squadId,
        territoryId,
        blankHierarchy,
        status,
        search,
        page,
        size,
      })}`,
      { signal },
    )
  },

  employeeStats({ startDate, endDate }, signal) {
    return request(
      `/attendance/employee-stats${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  hrSheet({ startDate, endDate }, signal) {
    return request(
      `/attendance/hr-sheet${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  users(signal) {
    return request('/attendance/users', { signal })
  },

  summary(
    { startDate, endDate, unitId, squadId, territoryId, status, search },
    signal,
  ) {
    return request(
      `/attendance/summary${buildQuery({
        startDate,
        endDate,
        unitId,
        squadId,
        territoryId,
        status,
        search,
      })}`,
      { signal },
    )
  },

  corrections(
    {
      squad,
      territory,
      fot,
      requestedBy,
      reason,
      correctionDate,
      approvedBy,
      status,
      page,
      size,
      fresh = false,
    },
    signal,
  ) {
    return request(
      `/attendance/corrections${buildQuery({
        squad,
        territory,
        fot,
        requestedBy,
        reason,
        correctionDate,
        approvedBy,
        status,
        page,
        size,
      })}`,
      { signal, fresh },
    )
  },

  leaves(
    {
      unit,
      squad,
      territory,
      fot,
      role,
      purpose,
      userId,
      employeeName,
      approvedBy,
      status,
      startDate,
      endDate,
      approvedDate,
      page,
      size,
      fresh = false,
    },
    signal,
  ) {
    return request(
      `/attendance/leaves${buildQuery({
        unit,
        squad,
        territory,
        fot,
        role,
        purpose,
        userId,
        employeeName,
        approvedBy,
        status,
        startDate,
        endDate,
        approvedDate,
        page,
        size,
      })}`,
      { signal, fresh },
    )
  },

  leaveNotifications(signal) {
    return request('/attendance/leaves/notifications', { signal, fresh: true })
  },

  nightHalt(
    {
      squad,
      territory,
      fot,
      userId,
      name,
      startDate,
      endDate,
      page,
      size,
    },
    signal,
  ) {
    return request(
      `/attendance/night-halt${buildQuery({
        squad,
        territory,
        fot,
        userId,
        name,
        startDate,
        endDate,
        page,
        size,
      })}`,
      { signal },
    )
  },
}

/**
 * Expense workspace over dbo.Expense and dbo.ExpenseTracker (read-only).
 */
export const expensesApi = {
  dashboard({ startDate, endDate } = {}, signal) {
    return request(
      `/expenses/dashboard${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  wallets({ startDate, endDate } = {}, signal) {
    return request(
      `/expenses/wallets${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  walletAnalytics({ startDate, endDate } = {}, signal) {
    return request(
      `/expenses/wallet-analytics${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  transactions(
    { startDate, endDate, splitStatus, search, page = 0, size = 25 } = {},
    signal,
  ) {
    return request(
      `/expenses/transactions${buildQuery({
        startDate, endDate, splitStatus, search, page, size,
      })}`,
      { signal },
    )
  },

  claims(
    { startDate, endDate, status, search, userId, page = 0, size = 25, fresh = false } = {},
    signal,
  ) {
    return request(
      `/expenses/claims${buildQuery({
        startDate, endDate, status, search, userId, page, size,
      })}`,
      { signal, fresh },
    )
  },

  mis({ startDate, endDate } = {}, signal) {
    return request(
      `/expenses/mis${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  analytics(
    {
      startDate, endDate, view, unit, squad, territory, fot, search,
      page = 0, size = 100,
    } = {},
    signal,
  ) {
    return request(
      `/expenses/analytics${buildQuery({
        startDate, endDate, view, unit, squad, territory, fot, search, page, size,
      })}`,
      { signal },
    )
  },

  report({ year, month, ytd = false } = {}, signal) {
    return request(
      `/expenses/report${buildQuery({ year, month, ytd })}`,
      { signal },
    )
  },
}

/**
 * Activities workspace over dbo.GeneralActivities (read-only GET endpoints).
 */
export const activitiesApi = {
  meta(signal) {
    return request('/activities/meta', { signal })
  },

  list(
    { startDate, endDate, unit, squad, territory, fot, activityTypes, page, size },
    signal,
  ) {
    return request(
      `/activities${buildQuery({
        startDate,
        endDate,
        unit,
        squad,
        territory,
        fot,
        activityTypes,
        page,
        size,
      })}`,
      { signal },
    )
  },

  summary({ startDate, endDate, unit, squad, territory, fot, activityTypes }, signal) {
    return request(
      `/activities/summary${buildQuery({
        startDate,
        endDate,
        unit,
        squad,
        territory,
        fot,
        activityTypes,
      })}`,
      { signal },
    )
  },

  map(
    {
      startDate,
      endDate,
      unit,
      squad,
      territory,
      fot,
      category,
      activityTypes,
      brands,
      crops,
    },
    signal,
  ) {
    return request(
      `/activities/map${buildQuery({
        startDate,
        endDate,
        unit,
        squad,
        territory,
        fot,
        category,
        activityTypes,
        brands,
        crops,
      })}`,
      { signal },
    )
  },
}

/**
 * Demo workspace over dbo.Demos and dbo.SeedDemos (read-only).
 */
export const demosApi = {
  summary(
    {
      startDate,
      endDate,
      source,
      unit,
      squad,
      territory,
      fot,
      brands,
      crops,
    },
    signal,
  ) {
    return request(
      `/demos/summary${buildQuery({
        startDate,
        endDate,
        source,
        unit,
        squad,
        territory,
        fot,
        brands,
        crops,
      })}`,
      { signal },
    )
  },
}

/**
 * Admin catalog endpoints (Products, Lookups, Geo) — small read-only tables
 * over dbo.Brand, dbo.LookupCategory, dbo.Lookup and dbo.L2-L5.
 */
export const adminApi = {
  brands(signal) {
    return request('/admin/brands', { signal })
  },

  productCategories(signal) {
    return request('/admin/product-categories', { signal })
  },

  lookupCategories(signal) {
    return request('/admin/lookup-categories', { signal })
  },

  lookupItems(signal) {
    return request('/admin/lookup-items', { signal })
  },

  geo(level, signal) {
    return request(`/admin/geo${buildQuery({ level })}`, { signal })
  },

  users(signal) {
    return request('/admin/users', { signal })
  },

  userRoles(signal) {
    return request('/admin/user-roles', { signal })
  },

  roles(signal) {
    return request('/admin/roles', { signal })
  },

  modules(signal) {
    return request('/admin/modules', { signal })
  },

  features(signal) {
    return request('/admin/features', { signal })
  },

  vendors(signal) {
    return request('/admin/vendors', { signal })
  },

  vendorContext(signal) {
    return request('/admin/vendors/context', { signal })
  },

  createBrand(payload) {
    return request('/admin/brands', { method: 'POST', body: payload })
  },
  updateBrand(id, payload) {
    return request(`/admin/brands/${encodeURIComponent(id)}`, { method: 'PUT', body: payload })
  },
  createGeo(level, payload) {
    return request(`/admin/geo/${level}`, { method: 'POST', body: payload })
  },
  updateGeo(level, id, payload) {
    return request(`/admin/geo/${level}/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: payload,
    })
  },
  createLookupCategory(payload) {
    return request('/admin/lookup-categories', { method: 'POST', body: payload })
  },
  updateLookupCategory(id, payload) {
    return request(`/admin/lookup-categories/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: payload,
    })
  },
  createLookupItem(payload) {
    return request('/admin/lookup-items', { method: 'POST', body: payload })
  },
  updateLookupItem(id, payload) {
    return request(`/admin/lookup-items/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: payload,
    })
  },
  createModule(payload) {
    return request('/admin/modules', { method: 'POST', body: payload })
  },
  updateModule(id, payload) {
    return request(`/admin/modules/${encodeURIComponent(id)}`, { method: 'PUT', body: payload })
  },
  createFeature(payload) {
    return request('/admin/features', { method: 'POST', body: payload })
  },
  updateFeature(id, payload) {
    return request(`/admin/features/${encodeURIComponent(id)}`, { method: 'PUT', body: payload })
  },
  roleFeatureCatalog(signal) {
    return request('/admin/role-features', { signal })
  },
  roleFeatures(roleId, signal) {
    return request(`/admin/role-features/${encodeURIComponent(roleId)}`, { signal })
  },
  saveRoleFeatures(roleId, payload) {
    return request(`/admin/role-features/${encodeURIComponent(roleId)}`, {
      method: 'PUT',
      body: payload,
    })
  },
  createVendor(payload) {
    return request('/admin/vendors', { method: 'POST', body: payload })
  },
  updateVendor(id, payload) {
    return request(`/admin/vendors/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: payload,
    })
  },
  vendorBillFile(vendorId, billId, signal) {
    return requestBlob(
      `/admin/vendors/${encodeURIComponent(vendorId)}/bills/${encodeURIComponent(billId)}/file`,
      { signal },
    )
  },
  createRole(payload) {
    return request('/admin/roles', { method: 'POST', body: payload })
  },
  updateRole(id, payload) {
    return request(`/admin/roles/${encodeURIComponent(id)}`, { method: 'PUT', body: payload })
  },
  createUser(payload) {
    return request('/admin/users', { method: 'POST', body: payload })
  },
  updateUser(id, payload) {
    return request(`/admin/users/${encodeURIComponent(id)}`, { method: 'PUT', body: payload })
  },
  resetUserPassword(id, password) {
    return request(`/admin/users/${encodeURIComponent(id)}/password`, {
      method: 'PUT',
      body: { password },
    })
  },
}

export const dashboardApi = {
  attendanceTrend({ startDate, endDate } = {}, signal) {
    return request(
      `/dashboard/attendance-trend${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },

  fieldOps({ startDate, endDate } = {}, signal) {
    return request(
      `/dashboard/field-ops${buildQuery({ startDate, endDate })}`,
      { signal },
    )
  },
}

export const supplyRequestsApi = {
  list({ search, fresh = false } = {}, signal) {
    return request(
      `/supply-requests${buildQuery({ search })}`,
      { signal, fresh },
    )
  },
  create(payload) {
    return request('/supply-requests', { method: 'POST', body: payload }).then((result) => {
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new Event('i2v:workflow-changed'))
      }
      return result
    })
  },
}

function advanceFormData(payload, files = []) {
  const formData = new FormData()
  formData.append('payload', JSON.stringify(payload))
  ;(files || []).forEach((file) => formData.append('files', file))
  return formData
}

function announceAdvanceChange() {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new Event('i2v:advances-changed'))
  }
}

function afterAdvanceChange(promise) {
  return promise.then((result) => {
    announceAdvanceChange()
    return result
  })
}

export const advancesApi = {
  counts(signal) {
    return request('/advances/counts', { signal })
  },
  notifications(signal) {
    return request('/advances/notifications', { signal, fresh: true })
  },
  locations(signal) {
    return request('/advances/locations', { signal })
  },
  vendors({ search } = {}, signal) {
    return request(`/advances/vendors${buildQuery({ search })}`, { signal })
  },
  list({ scope, statuses, fotId, fromDate, toDate, search, page, pageSize } = {}, signal) {
    return request(
      `/advances${buildQuery({ scope, status: statuses, fotId, fromDate, toDate, search, page, pageSize })}`,
      { signal },
    )
  },
  detail(id, signal) {
    return request(`/advances/${encodeURIComponent(id)}`, { signal })
  },
  activities(id, { search } = {}, signal) {
    return request(
      `/advances/${encodeURIComponent(id)}/activities${buildQuery({ search })}`,
      { signal },
    )
  },
  create({ payload, files }, signal) {
    return afterAdvanceChange(
      uploadRequest('/advances', {
        method: 'POST',
        formData: advanceFormData(payload, files),
        signal,
      }),
    )
  },
  update(id, { payload, files }, signal) {
    return afterAdvanceChange(
      uploadRequest(`/advances/${encodeURIComponent(id)}`, {
        method: 'PUT',
        formData: advanceFormData(payload, files),
        signal,
      }),
    )
  },
  submit(id) {
    return afterAdvanceChange(
      request(`/advances/${encodeURIComponent(id)}/submit`, { method: 'POST' }),
    )
  },
  remove(id) {
    return afterAdvanceChange(
      request(`/advances/${encodeURIComponent(id)}`, { method: 'DELETE' }),
    )
  },
  decide(id, payload) {
    return afterAdvanceChange(
      request(`/advances/${encodeURIComponent(id)}/decision`, {
        method: 'POST',
        body: payload,
      }),
    )
  },
  addDisbursement(id, payload) {
    return afterAdvanceChange(
      request(`/advances/${encodeURIComponent(id)}/disbursements`, {
        method: 'POST',
        body: payload,
      }),
    )
  },
  addVendorPayment(id, { payload, files }, signal) {
    return afterAdvanceChange(
      uploadRequest(`/advances/${encodeURIComponent(id)}/vendor-payments`, {
        method: 'POST',
        formData: advanceFormData(payload, files),
        signal,
      }),
    )
  },
  deleteVendorPayment(id, paymentId) {
    return afterAdvanceChange(
      request(
        `/advances/${encodeURIComponent(id)}/vendor-payments/${encodeURIComponent(paymentId)}`,
        { method: 'DELETE' },
      ),
    )
  },
  submitSettlement(id, payload) {
    return afterAdvanceChange(
      request(`/advances/${encodeURIComponent(id)}/settlement`, {
        method: 'POST',
        body: payload || {},
      }),
    )
  },
  close(id, payload) {
    return afterAdvanceChange(
      request(`/advances/${encodeURIComponent(id)}/close`, {
        method: 'POST',
        body: payload || {},
      }),
    )
  },
  async file(id, fileId, signal) {
    const accessToken = getAccessToken()
    const response = await fetch(
      `${API_BASE}/advances/${encodeURIComponent(id)}/files/${encodeURIComponent(fileId)}`,
      {
        headers: {
          Accept: '*/*',
          ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
        },
        cache: 'no-store',
        signal,
      },
    )
    if (!response.ok) {
      let detail = ''
      try {
        const payload = await response.json()
        detail = payload?.detail || payload?.message || payload?.title || ''
      } catch {
        detail = ''
      }
      throw new ApiError(
        detail || `The file could not be loaded (HTTP ${response.status}).`,
        response.status,
      )
    }
    return response.blob()
  },
}

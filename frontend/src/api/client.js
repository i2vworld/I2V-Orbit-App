import { getAccessToken } from '../auth/session'

const configuredBase = import.meta.env.VITE_API_URL || 'http://localhost:8080/api'
export const API_BASE = configuredBase.replace(/\/+$/, '')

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

async function request(path, { method = 'GET', body, signal } = {}) {
  const cacheKey = `${API_BASE}${path}`
  const cacheable = method === 'GET'
  if (cacheable) {
    const cached = cacheGet(cacheKey)
    if (cached !== undefined) return cached
  }

  let response
  try {
    const accessToken =
      path === '/auth/login' || path === '/auth/sso/exchange'
        ? null
        : getAccessToken()
    response = await fetch(cacheKey, {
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
      message =
        'The database could not be reached — your internet IP may not be allowed by the Azure firewall. Add your current IP (api.ipify.org) on the Azure SQL server and try again.'
    }
    throw new ApiError(message, response.status, payload)
  }

  if (cacheable) {
    cacheSet(cacheKey, payload)
  } else {
    getCache.clear()
  }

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
      { signal },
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
      { signal },
    )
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
    { startDate, endDate, status, search, page = 0, size = 25 } = {},
    signal,
  ) {
    return request(
      `/expenses/claims${buildQuery({ startDate, endDate, status, search, page, size })}`,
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

  modulesForTenant(tenantId, signal) {
    return request(`/admin/modules${buildQuery({ tenantId })}`, { signal })
  },

  features(signal) {
    return request('/admin/features', { signal })
  },

  tenants(signal) {
    return request('/admin/tenants', { signal })
  },

  roleFeatures(roleId, signal) {
    return request(`/admin/roles/${encodeURIComponent(roleId)}/features`, { signal })
  },

  saveRoleFeatures(roleId, featureIds, moduleId = null) {
    return request(`/admin/roles/${encodeURIComponent(roleId)}/features`, {
      method: 'PUT',
      body: { featureIds, moduleId },
    })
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

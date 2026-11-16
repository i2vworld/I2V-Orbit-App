const configuredBase = import.meta.env.VITE_API_URL || 'http://localhost:8080/api'
export const API_BASE = configuredBase.replace(/\/+$/, '')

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
    searchParams.set(key, String(value))
  })
  const query = searchParams.toString()
  return query ? `?${query}` : ''
}

async function request(path, { signal } = {}) {
  let response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: 'GET',
      headers: { Accept: 'application/json' },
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
    const message =
      detail || `The attendance API returned an error (HTTP ${response.status}).`
    throw new ApiError(message, response.status, payload)
  }

  return payload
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

export function isAdminRole(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return normalized === 'admin' || normalized === 'administrator'
}

export function isManagerRole(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return (
    isAdminRole(normalized) ||
    normalized === 'operations manager' ||
    normalized === 'supervisor'
  )
}

const FIELD_ROLE_ALIASES = new Set(['fo', 'fo cp', 't2t'])

/**
 * Activities, Demo and Expense are field-team modules. Field officers, their
 * managers and administrators use them; Head Office and other non-field roles
 * do not.
 */
export function canViewFieldModules(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return (
    isManagerRole(normalized) ||
    normalized.includes('field') ||
    FIELD_ROLE_ALIASES.has(normalized)
  )
}

/** Event advances are approved by the Project Manager or Operations Manager. */
export function isAdvanceApproverRole(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return normalized === 'operations manager' || normalized === 'project manager'
}

/** Finance disburses approved advances and closes submitted settlements. */
export function isFinanceRole(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return normalized === 'finance' || normalized.startsWith('finance ')
}

/** Advances module: Finance, Project Manager/Operations Manager, Supervisors, Field Officers and Admin. */
export function canViewAdvances(role) {
  return (
    canViewFieldModules(role) ||
    isAdvanceApproverRole(role) ||
    isFinanceRole(role)
  )
}

/** Event advances are raised only by Operations Managers. */
export function canCreateAdvances(role) {
  return isOperationsManagerRole(role)
}

export function isOperationsManagerRole(role) {
  return String(role || '').trim().toLowerCase() === 'operations manager'
}

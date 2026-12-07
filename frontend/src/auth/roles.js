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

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

const EXPENSE_FEATURES = [
  'EXPENSE',
  'EXPENSES',
  'EXPENSEDASHBOARD',
  'EXPENSEREPORT',
  'EXPENSEREVIEW',
  'EXPENSESUMMARY',
  'SPENDAPPROVALS',
  'CASHBOOKWALLETS',
  'CASHBOOK',
  'WALLET',
]

const ACTIVITY_FEATURES = [
  'ACTIVITIES',
  'ACTIVITIESCARD',
  'ADDACTIVITY',
  'GENERALACTIVITIES',
  'ACTIVITYANALYSIS',
  'ACTIVITYPLANNER',
]

const DEMO_FEATURES = [
  'CPDEMO',
  'SEEDDEMO',
  'DEMOS',
  'GENERALACTIVITIES',
]

const ADVANCE_FEATURES = [
  'ADVANCE',
  'VIEWADVANCE',
  'ADDADVANCE',
  'CREATEADVANCEEEVENT',
  'CREATEADVANCEEVENT',
  'ADVANCEAGAINSTACTIVITY',
  'ADDVENDORADVANCES',
  'ADDEVENT',
]

/** True when the signed-in role's feature list includes the given alias. */
export function hasFeature(features, alias) {
  const target = String(alias || '').trim().toUpperCase()
  if (!target || !Array.isArray(features)) return false
  return features.some((value) => String(value || '').trim().toUpperCase() === target)
}

export function hasAnyFeature(features, aliases) {
  if (!Array.isArray(features)) return false
  const wanted = new Set(
    (aliases || []).map((value) => String(value || '').trim().toUpperCase()).filter(Boolean),
  )
  return features.some((value) => wanted.has(String(value || '').trim().toUpperCase()))
}

function hasLegacyFieldAccess(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return (
    isManagerRole(normalized) ||
    normalized.includes('field') ||
    FIELD_ROLE_ALIASES.has(normalized)
  )
}

export function canViewExpenses(role, features) {
  return hasLegacyFieldAccess(role) || hasAnyFeature(features, EXPENSE_FEATURES)
}

export function canViewActivities(role, features) {
  return hasLegacyFieldAccess(role) || hasAnyFeature(features, ACTIVITY_FEATURES)
}

export function canViewDemo(role, features) {
  return hasLegacyFieldAccess(role) || hasAnyFeature(features, DEMO_FEATURES)
}

/**
 * Activities, Demo and Expense are field-team modules. Field officers, their
 * managers and administrators use them; Head Office and other non-field roles
 * do not unless their role has one of the mapped features.
 */
export function canViewFieldModules(role, features) {
  return (
    canViewExpenses(role, features) ||
    canViewActivities(role, features) ||
    canViewDemo(role, features)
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

/**
 * Advances module: Finance, Project Manager/Operations Manager, Supervisors and
 * Admin, or any role explicitly granted an ADVANCE feature. Field Officers do
 * not receive implicit access through legacy field-role fallback.
 */
export function canViewAdvances(role, features) {
  return (
    isAdminRole(role) ||
    isManagerRole(role) ||
    isAdvanceApproverRole(role) ||
    isFinanceRole(role) ||
    hasAnyFeature(features, ADVANCE_FEATURES)
  )
}

/** Event advances are raised only by Operations Managers. */
export function canCreateAdvances(role) {
  return isOperationsManagerRole(role)
}

export function isOperationsManagerRole(role) {
  return String(role || '').trim().toLowerCase() === 'operations manager'
}

/** Attendance reports are open to managers and roles with FIELDFORCE enabled. */
export function canViewAttendanceReports(role, features) {
  return isManagerRole(role) || hasFeature(features, 'FIELDFORCE')
}

export function canViewNightHalt(role, features) {
  return (
    isManagerRole(role) ||
    (hasFeature(features, 'FIELDFORCE') && hasFeature(features, 'NIGHTHALT'))
  )
}

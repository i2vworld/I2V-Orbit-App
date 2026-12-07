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

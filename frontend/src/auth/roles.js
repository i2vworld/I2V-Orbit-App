export function isAdminRole(role) {
  const normalized = String(role || '').trim().toLowerCase()
  return normalized === 'admin' || normalized === 'administrator'
}

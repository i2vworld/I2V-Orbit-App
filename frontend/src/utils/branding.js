export const APP_NAME = 'I2V Orbit'
export const APP_TAGLINE = 'One Platform. Complete Operations.'

const PAGE_TITLES = {
  '/attendance': 'Attendance',
  '/attendance/corrections': 'Attendance Corrections',
  '/attendance/leaves': 'Leaves',
  '/attendance/night-halt': 'Night Halt',
  '/expense': 'Expense',
  '/advances': 'Advances',
  '/hr-supplies': 'HO Supplies',
  '/activities': 'Activities',
  '/demo': 'Demo',
  '/map': 'Maps',
  '/admin': 'Admin',
  '/admin/vendors': 'Vendors',
}

export function currentPageTitle(pathname) {
  if (pathname === '/') return 'Dashboard'
  if (pathname === '/advances' || pathname.startsWith('/advances/')) return 'Advances'
  return PAGE_TITLES[pathname] || 'Workspace'
}

export function documentTitleFor(pathname) {
  return `${currentPageTitle(pathname)} | ${APP_NAME}`
}

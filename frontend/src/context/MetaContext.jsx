import { createContext, useContext } from 'react'
import { useLocation } from 'react-router-dom'
import { attendanceApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'

const MetaContext = createContext(null)

export function MetaProvider({ children }) {
  const { pathname } = useLocation()
  const route = pathname.replace(/\/+$/, '') || '/'
  // Attendance metadata scans a large, unindexed table. Only fetch it on
  // screens that actually need its date range; don't make every module,
  // placeholder and Admin catalog wait for it during app boot.
  const needsMeta =
    route === '/' ||
    route === '/attendance' ||
    route === '/attendance/night-halt'
  const query = useApiQuery((signal) => attendanceApi.meta(signal), [], {
    enabled: needsMeta,
    // Let pages render their own loading states instead of holding the whole
    // shell behind a full-screen overlay while the legacy heap is scanned.
    globalLoading: false,
  })

  return (
    <MetaContext.Provider value={{ ...query, meta: query.data }}>
      {children}
    </MetaContext.Provider>
  )
}

export function useMeta() {
  const context = useContext(MetaContext)
  if (!context) {
    throw new Error('useMeta must be used inside MetaProvider')
  }
  return context
}

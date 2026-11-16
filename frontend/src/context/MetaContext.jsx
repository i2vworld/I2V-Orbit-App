import { createContext, useContext } from 'react'
import { attendanceApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'

const MetaContext = createContext(null)

export function MetaProvider({ children }) {
  const query = useApiQuery((signal) => attendanceApi.meta(signal), [])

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

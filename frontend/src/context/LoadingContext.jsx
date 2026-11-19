import { createContext, useCallback, useContext, useMemo, useState } from 'react'

const LoadingContext = createContext(null)
const EMPTY_PENDING = new Set()

/**
 * Tracks only API requests that explicitly opt into the shared blocking
 * overlay. Most pages use local skeletons so one slow query cannot hide the
 * entire workspace.
 */
export function LoadingProvider({ children }) {
  const [pendingIds, setPendingIds] = useState(EMPTY_PENDING)

  const update = useCallback((id, active) => {
    if (!id) return
    setPendingIds((current) => {
      const has = current.has(id)
      if (active && !has) {
        const next = new Set(current)
        next.add(id)
        return next
      }
      if (!active && has) {
        const next = new Set(current)
        next.delete(id)
        return next
      }
      return current
    })
  }, [])

  const value = useMemo(
    () => ({
      isLoading: pendingIds.size > 0,
      pendingIds,
      update,
    }),
    [pendingIds, update],
  )

  return <LoadingContext.Provider value={value}>{children}</LoadingContext.Provider>
}

export function useLoadingState() {
  return (
    useContext(LoadingContext) || {
      isLoading: false,
      pendingIds: EMPTY_PENDING,
      update: () => {},
    }
  )
}

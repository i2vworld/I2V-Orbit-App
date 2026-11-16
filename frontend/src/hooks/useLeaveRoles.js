import { useCallback, useEffect, useRef, useState } from 'react'
import { attendanceApi } from '../api/client'
import { useLoadingState } from '../context/LoadingContext'

const PAGE_SIZE = 200
const MAX_PAGES = 10

/**
 * The attendance table has no role column, so roles are enriched from the
 * leave register (dbo.Leaves.RoleName) — the only place this database stores
 * an employee role. Employees without a leave record have no known role.
 */
export default function useLeaveRoles(enabled = true) {
  const [state, setState] = useState({
    roles: new Map(),
    loading: Boolean(enabled),
    error: null,
  })
  const [reloadToken, setReloadToken] = useState(0)
  const loadingIdRef = useRef(null)
  if (loadingIdRef.current === null) {
    loadingIdRef.current = `leave-roles-${Math.random().toString(36).slice(2)}`
  }
  const { update: updateGlobalLoading } = useLoadingState()

  useEffect(() => {
    updateGlobalLoading(loadingIdRef.current, Boolean(enabled && state.loading))
  }, [enabled, state.loading, updateGlobalLoading])

  useEffect(
    () => () => {
      updateGlobalLoading(loadingIdRef.current, false)
    },
    [updateGlobalLoading],
  )

  useEffect(() => {
    if (!enabled) {
      setState({ roles: new Map(), loading: false, error: null })
      return undefined
    }

    const controller = new AbortController()
    let cancelled = false
    setState({ roles: new Map(), loading: true, error: null })

    ;(async () => {
      try {
        const first = await attendanceApi.leaves(
          { page: 0, size: PAGE_SIZE },
          controller.signal,
        )
        const rows = [...(first.content || [])]
        const pages = Math.min(first.totalPages || 1, MAX_PAGES)
        for (let pageNo = 1; pageNo < pages; pageNo += 1) {
          const next = await attendanceApi.leaves(
            { page: pageNo, size: PAGE_SIZE },
            controller.signal,
          )
          rows.push(...(next.content || []))
        }

        const roles = new Map()
        rows.forEach((row) => {
          const key = String(row.userId || '').trim().toLowerCase()
          const role = String(row.roleName || '').trim()
          if (key && role && !roles.has(key)) {
            roles.set(key, role)
          }
        })

        if (!cancelled) setState({ roles, loading: false, error: null })
      } catch (error) {
        if (cancelled || error.name === 'AbortError') return
        setState({ roles: new Map(), loading: false, error })
      }
    })()

    return () => {
      cancelled = true
      controller.abort()
    }
  }, [enabled, reloadToken])

  const reload = useCallback(() => setReloadToken((token) => token + 1), [])

  return { ...state, reload }
}

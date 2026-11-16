import { useCallback, useEffect, useRef, useState } from 'react'
import { attendanceApi } from '../api/client'
import { useLoadingState } from '../context/LoadingContext'

const PAGE_SIZE = 200
const MAX_PAGES = 10
const APPROVED_STATUSES = new Set([1, 2, 3])

/**
 * Loads the leave register for a period and derives, per employee:
 *  - role: the only place this database stores a role (dbo.Leaves.RoleName)
 *  - approvedLeaveDays: days of approved leave (status 1/2/3) inside the period
 * Used by the HR view for its ROLE and APPROVED LEAVES columns.
 */
export default function useLeaveStats(startDate, endDate, enabled = true) {
  const [state, setState] = useState({
    roles: new Map(),
    approvedDays: new Map(),
    loading: Boolean(enabled && startDate && endDate),
    error: null,
  })
  const [reloadToken, setReloadToken] = useState(0)
  const loadingIdRef = useRef(null)
  if (loadingIdRef.current === null) {
    loadingIdRef.current = `leave-stats-${Math.random().toString(36).slice(2)}`
  }
  const { update: updateGlobalLoading } = useLoadingState()
  const active = Boolean(enabled && startDate && endDate)

  useEffect(() => {
    updateGlobalLoading(loadingIdRef.current, active && state.loading)
  }, [active, state.loading, updateGlobalLoading])

  useEffect(
    () => () => {
      updateGlobalLoading(loadingIdRef.current, false)
    },
    [updateGlobalLoading],
  )

  useEffect(() => {
    if (!active) {
      setState({ roles: new Map(), approvedDays: new Map(), loading: false, error: null })
      return undefined
    }

    const controller = new AbortController()
    let cancelled = false
    setState({ roles: new Map(), approvedDays: new Map(), loading: true, error: null })

    ;(async () => {
      try {
        const first = await attendanceApi.leaves(
          { startDate, endDate, page: 0, size: PAGE_SIZE },
          controller.signal,
        )
        const rows = [...(first.content || [])]
        const pages = Math.min(first.totalPages || 1, MAX_PAGES)
        for (let pageNo = 1; pageNo < pages; pageNo += 1) {
          const next = await attendanceApi.leaves(
            { startDate, endDate, page: pageNo, size: PAGE_SIZE },
            controller.signal,
          )
          rows.push(...(next.content || []))
        }

        const roles = new Map()
        const approvedDays = new Map()
        rows.forEach((row) => {
          const key = String(row.userId || '').trim().toLowerCase()
          if (!key) return

          const role = String(row.roleName || '').trim()
          if (role && !roles.has(key)) roles.set(key, role)

          if (APPROVED_STATUSES.has(Number(row.statusCode)) && Number(row.leaveDays) > 0) {
            approvedDays.set(key, (approvedDays.get(key) || 0) + Number(row.leaveDays))
          }
        })

        if (!cancelled) setState({ roles, approvedDays, loading: false, error: null })
      } catch (error) {
        if (cancelled || error.name === 'AbortError') return
        setState({ roles: new Map(), approvedDays: new Map(), loading: false, error })
      }
    })()

    return () => {
      cancelled = true
      controller.abort()
    }
  }, [active, startDate, endDate, reloadToken])

  const reload = useCallback(() => setReloadToken((token) => token + 1), [])

  return { ...state, reload }
}

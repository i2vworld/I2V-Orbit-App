import { useCallback, useEffect, useRef, useState } from 'react'
import { attendanceApi } from '../api/client'
import { useLoadingState } from '../context/LoadingContext'

const PAGE_SIZE = 200
const MAX_PAGES = 25

/**
 * Loads every attendance row for a single date so the All employees view can
 * filter, paginate, export to Excel and plot locations entirely client-side.
 * Requests are read-only GETs, capped at MAX_PAGES * PAGE_SIZE rows.
 */
export default function useAllDayRecords(date, enabled = true) {
  const [state, setState] = useState({
    records: [],
    total: 0,
    loading: Boolean(enabled && date),
    error: null,
  })
  const [reloadToken, setReloadToken] = useState(0)
  const loadingIdRef = useRef(null)
  if (loadingIdRef.current === null) {
    loadingIdRef.current = `all-day-${Math.random().toString(36).slice(2)}`
  }
  const { update: updateGlobalLoading } = useLoadingState()
  const active = Boolean(enabled && date)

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
      setState({ records: [], total: 0, loading: false, error: null })
      return undefined
    }

    const controller = new AbortController()
    let cancelled = false
    setState({ records: [], total: 0, loading: true, error: null })

    ;(async () => {
      try {
        const first = await attendanceApi.records(
          { startDate: date, endDate: date, page: 0, size: PAGE_SIZE },
          controller.signal,
        )
        const rows = [...(first.content || [])]
        const pages = Math.min(first.totalPages || 1, MAX_PAGES)
        for (let pageNo = 1; pageNo < pages; pageNo += 1) {
          const next = await attendanceApi.records(
            { startDate: date, endDate: date, page: pageNo, size: PAGE_SIZE },
            controller.signal,
          )
          rows.push(...(next.content || []))
        }
        if (!cancelled) {
          setState({
            records: rows,
            total: first.totalElements ?? rows.length,
            loading: false,
            error: null,
          })
        }
      } catch (error) {
        if (cancelled || error.name === 'AbortError') return
        setState({ records: [], total: 0, loading: false, error })
      }
    })()

    return () => {
      cancelled = true
      controller.abort()
    }
  }, [active, date, reloadToken])

  const reload = useCallback(() => setReloadToken((token) => token + 1), [])

  return { ...state, reload }
}

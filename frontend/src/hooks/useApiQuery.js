import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useLoadingState } from '../context/LoadingContext'

/**
 * Small data-fetching hook with request cancellation. Every dependency change
 * aborts the previous request and hides stale data immediately, so a slow
 * response can never be shown against newer filters.
 */
export function useApiQuery(loader, dependencies, options = {}) {
  const { enabled = true, globalLoading = true, keepPreviousData = false } = options
  const requestKey = useMemo(
    () => `${JSON.stringify(dependencies)}|${enabled}`,
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [...dependencies, enabled],
  )
  const [state, setState] = useState({
    key: null,
    data: null,
    error: null,
    loading: enabled,
  })
  const [reloadToken, setReloadToken] = useState(0)
  const loaderRef = useRef(loader)
  loaderRef.current = loader
  const loadingIdRef = useRef(null)
  if (loadingIdRef.current === null) {
    loadingIdRef.current = `api-${Math.random().toString(36).slice(2)}`
  }
  const { update: updateGlobalLoading } = useLoadingState()

  useEffect(() => {
    updateGlobalLoading(
      loadingIdRef.current,
      globalLoading && enabled ? state.loading : false,
    )
  }, [enabled, globalLoading, state.loading, updateGlobalLoading])

  useEffect(
    () => () => {
      updateGlobalLoading(loadingIdRef.current, false)
    },
    [updateGlobalLoading],
  )

  useEffect(() => {
    if (!enabled) {
      setState({ key: requestKey, data: null, error: null, loading: false })
      return undefined
    }

    const controller = new AbortController()
    setState((previous) => ({
      key: requestKey,
      data: keepPreviousData && previous.key === requestKey ? previous.data : null,
      error: null,
      loading: true,
    }))

    loaderRef
      .current(controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return
        setState({ key: requestKey, data, error: null, loading: false })
      })
      .catch((error) => {
        if (controller.signal.aborted || error.name === 'AbortError') return
        setState((previous) => ({
          key: requestKey,
          data: keepPreviousData && previous.key === requestKey ? previous.data : null,
          error,
          loading: false,
        }))
      })

    return () => controller.abort()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requestKey, reloadToken])

  const reload = useCallback(() => {
    setReloadToken((token) => token + 1)
  }, [])

  const isCurrent = state.key === requestKey
  return {
    data: isCurrent ? state.data : null,
    error: isCurrent ? state.error : null,
    loading: enabled ? state.loading || !isCurrent : false,
    reload,
  }
}

import { useEffect, useState } from 'react'

/**
 * Holds a value back until the user has stopped typing. Objects are supported
 * because the hook stores the complete value, not only primitives.
 */
export function useDebouncedValue(value, delay = 350) {
  const [debounced, setDebounced] = useState(value)

  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(value), delay)
    return () => window.clearTimeout(timer)
  }, [value, delay])

  return debounced
}

import { useEffect, useState } from 'react'

/**
 * Keeps a portal/menu/panel mounted briefly while its closing CSS animation
 * plays. The component remains driven entirely by the caller's open state.
 */
export function usePresence(open, duration = 170) {
  const [mounted, setMounted] = useState(open)

  useEffect(() => {
    if (open) {
      setMounted(true)
      return undefined
    }
    if (!mounted) return undefined
    const timer = window.setTimeout(() => setMounted(false), duration)
    return () => window.clearTimeout(timer)
  }, [duration, mounted, open])

  return {
    mounted: open || mounted,
    closing: !open && mounted,
  }
}

import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { useLoadingState } from '../context/LoadingContext'

function useDelayedFlag(active, delay = 140) {
  const [visible, setVisible] = useState(false)

  useEffect(() => {
    if (!active) {
      setVisible(false)
      return undefined
    }
    const timer = window.setTimeout(() => setVisible(true), delay)
    return () => window.clearTimeout(timer)
  }, [active, delay])

  return visible
}

export default function LoadingOverlay() {
  const { isLoading } = useLoadingState()
  const visible = useDelayedFlag(isLoading, 140)
  const [booting, setBooting] = useState(true)

  useEffect(() => {
    const timer = window.setTimeout(() => setBooting(false), 450)
    return () => window.clearTimeout(timer)
  }, [])

  if (!booting && !visible) return null

  return createPortal(
    <div
      className="global-loading-overlay"
      role="status"
      aria-live="polite"
      aria-label="Loading data"
      aria-busy="true"
    >
      <div className="global-loading-card">
        <img src="/i2v-logo.png" alt="" />
        <span>Loading..</span>
      </div>
    </div>,
    document.body,
  )
}

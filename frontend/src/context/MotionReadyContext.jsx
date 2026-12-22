import { createContext, useContext } from 'react'

/**
 * Shared motion gate. A page becomes "motion ready" once the blocking loading
 * overlay has cleared, so entrance animations are visible instead of playing
 * behind the overlay. Reduced-motion users receive ready immediately.
 */
const MotionReadyContext = createContext(true)

export function MotionReadyProvider({ ready, children }) {
  return (
    <MotionReadyContext.Provider value={ready}>
      {children}
    </MotionReadyContext.Provider>
  )
}

export function useMotionReady() {
  return useContext(MotionReadyContext)
}

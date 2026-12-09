import { createContext, useContext } from 'react'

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

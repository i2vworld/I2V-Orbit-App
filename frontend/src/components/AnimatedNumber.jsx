import { useEffect, useRef, useState } from 'react'
import { useMotionReady } from '../context/MotionReadyContext'

const easeOutCubic = (progress) => 1 - (1 - progress) ** 3

function reducedMotionPreferred() {
  return (
    typeof window !== 'undefined' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  )
}

/**
 * Lightweight KPI counter. It starts at zero on mount, then settles on the
 * supplied value with a short ease-out curve. Later value changes animate from
 * the previous rendered number instead of restarting at zero.
 */
export default function AnimatedNumber({
  value,
  format = (number) => String(Math.round(number)),
  duration = 650,
  className,
  round = true,
}) {
  const numericValue = Number(value)
  const hasValue = Number.isFinite(numericValue)
  const motionReady = useMotionReady()
  const previousValue = useRef(hasValue ? 0 : null)
  const [displayValue, setDisplayValue] = useState(() => {
    if (!hasValue) return null
    return motionReady && reducedMotionPreferred() ? numericValue : 0
  })

  useEffect(() => {
    if (!hasValue) {
      setDisplayValue(null)
      previousValue.current = null
      return undefined
    }

    if (!motionReady) {
      setDisplayValue(0)
      previousValue.current = 0
      return undefined
    }

    if (reducedMotionPreferred() || duration <= 0) {
      setDisplayValue(numericValue)
      previousValue.current = numericValue
      return undefined
    }

    const from = Number.isFinite(previousValue.current) ? previousValue.current : 0
    const startedAt = performance.now()
    let frameId = 0

    const tick = (now) => {
      const progress = Math.min(1, (now - startedAt) / duration)
      const next = from + (numericValue - from) * easeOutCubic(progress)
      setDisplayValue(next)
      previousValue.current = next
      if (progress < 1) {
        frameId = window.requestAnimationFrame(tick)
      } else {
        previousValue.current = numericValue
      }
    }

    frameId = window.requestAnimationFrame(tick)
    return () => window.cancelAnimationFrame(frameId)
  }, [duration, hasValue, motionReady, numericValue])

  if (!hasValue) return <span className={className}>-</span>

  const renderedValue = displayValue ?? 0
  return (
    <span className={className}>
      {format(round ? Math.round(renderedValue) : renderedValue)}
    </span>
  )
}

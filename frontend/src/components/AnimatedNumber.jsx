import { useEffect, useRef, useState } from 'react'

const defaultFormat = (number) => String(Math.round(number))

function prefersReducedMotion() {
  return (
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches
  )
}

/**
 * Formats a numeric KPI and counts up once when it becomes visible.
 * Off-screen values remain settled/readable until scrolled into view, then
 * animate from zero. Reduced-motion users see the final value immediately.
 */
export default function AnimatedNumber({
  value,
  format = defaultFormat,
  duration = 700,
  className,
  round = true,
  startOnView = true,
}) {
  const numericValue = Number(value)
  const hasValue =
    value !== null &&
    value !== undefined &&
    value !== '' &&
    Number.isFinite(numericValue)
  const target = hasValue ? numericValue : 0
  const elementRef = useRef(null)
  const displayedRef = useRef(0)
  const hasBeenVisibleRef = useRef(false)
  const [display, setDisplay] = useState(() =>
    prefersReducedMotion() ? target : 0,
  )

  useEffect(() => {
    if (!hasValue) return undefined
    const reduced = prefersReducedMotion()
    const formatNumber = (current) => (round ? Math.round(current) : current)
    const finish = () => {
      displayedRef.current = target
      setDisplay(target)
    }

    if (reduced || duration <= 0) {
      hasBeenVisibleRef.current = true
      finish()
      return undefined
    }

    let rafId = 0
    let observer = null

    const startAnimation = (from) => {
      displayedRef.current = from
      setDisplay(formatNumber(from))
      const delta = target - from
      if (delta === 0) {
        finish()
        return
      }
      const startedAt = performance.now()
      const step = (now) => {
        const t = Math.min(1, (now - startedAt) / duration)
        const eased = 1 - Math.pow(1 - t, 3)
        const current = from + delta * eased
        displayedRef.current = current
        setDisplay(formatNumber(current))
        if (t < 1) {
          rafId = requestAnimationFrame(step)
        } else {
          finish()
        }
      }
      rafId = requestAnimationFrame(step)
    }

    if (!startOnView || typeof IntersectionObserver === 'undefined') {
      hasBeenVisibleRef.current = true
      startAnimation(0)
    } else if (elementRef.current) {
      observer = new IntersectionObserver(
        (entries) => {
          const visible = entries.some((entry) => entry.isIntersecting)
          if (visible) {
            observer?.disconnect()
            observer = null
            const from = hasBeenVisibleRef.current ? displayedRef.current : 0
            hasBeenVisibleRef.current = true
            startAnimation(from)
          } else if (!hasBeenVisibleRef.current && displayedRef.current !== target) {
            // Keep off-screen KPIs settled so they are always readable and
            // print/screenshot cleanly until the user scrolls them into view.
            displayedRef.current = target
            setDisplay(target)
          }
        },
        { threshold: 0.2 },
      )
      observer.observe(elementRef.current)
    } else {
      hasBeenVisibleRef.current = true
      startAnimation(0)
    }

    return () => {
      if (observer) observer.disconnect()
      if (rafId) cancelAnimationFrame(rafId)
    }
  }, [duration, hasValue, round, startOnView, target])

  if (!hasValue) return <span className={className}>-</span>

  const rendered = round ? Math.round(display) : display
  return (
    <span ref={elementRef} className={className} data-animated-number="true">
      {format(rendered)}
    </span>
  )
}

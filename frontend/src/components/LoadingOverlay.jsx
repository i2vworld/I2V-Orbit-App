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

function LoadingCorner({ side }) {
  const suffix = side === 'bottom' ? 'Br' : 'Tl'

  return (
    <svg
      className={`global-loading-corner global-loading-corner-${side}`}
      viewBox="0 0 560 470"
      fill="none"
      aria-hidden="true"
      focusable="false"
    >
      <defs>
        <radialGradient
          id={`globalLoadingCornerCore${suffix}`}
          cx="0"
          cy="0"
          r="1"
          gradientUnits="userSpaceOnUse"
          gradientTransform="translate(46 24) rotate(52) scale(300 252)"
        >
          <stop offset="0" stopColor="#f39aa7" stopOpacity="0.82" />
          <stop offset="0.48" stopColor="#f9c4cc" stopOpacity="0.56" />
          <stop offset="1" stopColor="#ffffff" stopOpacity="0" />
        </radialGradient>
        <radialGradient
          id={`globalLoadingCornerBand${suffix}`}
          cx="0"
          cy="0"
          r="1"
          gradientUnits="userSpaceOnUse"
          gradientTransform="translate(22 -2) rotate(48) scale(430 380)"
        >
          <stop offset="0" stopColor="#fbd2d9" stopOpacity="0.62" />
          <stop offset="0.58" stopColor="#fce5e8" stopOpacity="0.44" />
          <stop offset="1" stopColor="#ffffff" stopOpacity="0" />
        </radialGradient>
        <linearGradient
          id={`globalLoadingCornerLine${suffix}`}
          x1="46"
          y1="430"
          x2="458"
          y2="14"
          gradientUnits="userSpaceOnUse"
        >
          <stop offset="0" stopColor="#f5b5bf" stopOpacity="0.1" />
          <stop offset="0.46" stopColor="#f07887" stopOpacity="0.54" />
          <stop offset="1" stopColor="#e60012" stopOpacity="0.64" />
        </linearGradient>
      </defs>

      <circle cx="8" cy="-18" r="266" fill={`url(#globalLoadingCornerCore${suffix})`} />
      <circle
        cx="8"
        cy="-18"
        r="340"
        stroke={`url(#globalLoadingCornerBand${suffix})`}
        strokeWidth="98"
      />
      <g className="global-loading-corner-lines">
        <circle
          cx="-6"
          cy="-62"
          r="470"
          stroke={`url(#globalLoadingCornerLine${suffix})`}
          strokeWidth="1.8"
        />
        <circle
          cx="-6"
          cy="-62"
          r="438"
          stroke="#f6b1bc"
          strokeOpacity="0.22"
          strokeWidth="1"
        />
      </g>
    </svg>
  )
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
      aria-label="Loading I2V Orbit"
      aria-busy="true"
    >
      <div className="global-loading-decor" aria-hidden="true">
        <LoadingCorner side="top" />
        <LoadingCorner side="bottom" />
      </div>

      <div className="global-loading-main">
        <div className="global-loading-brand" role="img" aria-label="I2V Orbit">
          <span className="global-loading-lockup" aria-hidden="true">
            <img
              className="global-loading-mark"
              src="/i2v-logo.png"
              alt=""
              width="370"
              height="276"
              draggable="false"
            />
            <span className="global-loading-orbit-word">
              <svg
                className="global-loading-orbit-accent"
                viewBox="0 0 440 260"
                fill="none"
                aria-hidden="true"
                focusable="false"
              >
                <defs>
                  <linearGradient
                    id="globalLoadingOrbitStrokeTop"
                    x1="34"
                    y1="96"
                    x2="270"
                    y2="38"
                    gradientUnits="userSpaceOnUse"
                  >
                    <stop offset="0" stopColor="#f5b4be" stopOpacity="0" />
                    <stop offset="0.28" stopColor="#f28b99" stopOpacity="0.55" />
                    <stop offset="0.7" stopColor="#e60012" stopOpacity="0.88" />
                    <stop offset="1" stopColor="#ff3348" stopOpacity="0.95" />
                  </linearGradient>
                  <linearGradient
                    id="globalLoadingOrbitStrokeBottom"
                    x1="278"
                    y1="58"
                    x2="28"
                    y2="158"
                    gradientUnits="userSpaceOnUse"
                  >
                    <stop offset="0" stopColor="#ff2f44" stopOpacity="0.95" />
                    <stop offset="0.45" stopColor="#e60012" stopOpacity="0.82" />
                    <stop offset="0.78" stopColor="#ef7282" stopOpacity="0.45" />
                    <stop offset="1" stopColor="#f4b3bd" stopOpacity="0" />
                  </linearGradient>
                  <radialGradient
                    id="globalLoadingOrbitDot"
                    cx="0"
                    cy="0"
                    r="1"
                    gradientUnits="userSpaceOnUse"
                    gradientTransform="translate(257 48) rotate(48) scale(23 22)"
                  >
                    <stop offset="0" stopColor="#ff7c87" />
                    <stop offset="0.45" stopColor="#f10a20" />
                    <stop offset="1" stopColor="#c70012" />
                  </radialGradient>
                </defs>

                <g className="global-loading-orbit-accent-inner">
                  <path
                    d="M 39 76 A 160 78 0 0 1 262 56"
                    stroke="url(#globalLoadingOrbitStrokeTop)"
                    strokeWidth="4.2"
                    strokeLinecap="round"
                  />
                  <path
                    d="M 262 56 A 160 78 0 1 1 31 159"
                    stroke="url(#globalLoadingOrbitStrokeBottom)"
                    strokeWidth="4.2"
                    strokeLinecap="round"
                  />
                  <circle cx="262" cy="54" r="16.5" fill="url(#globalLoadingOrbitDot)" />
                  <ellipse
                    cx="257"
                    cy="47"
                    rx="4.8"
                    ry="3.4"
                    fill="#ffffff"
                    fillOpacity="0.32"
                    transform="rotate(-24 257 47)"
                  />
                </g>
              </svg>
              <span className="global-loading-wordmark">Orbit</span>
            </span>
          </span>
        </div>

        <p className="global-loading-tagline">One Platform. Complete Operations.</p>

        <div className="global-loading-progress-group">
          <p className="global-loading-text">Loading your workspace...</p>
          <div
            className="global-loading-progress"
            role="progressbar"
            aria-label="Loading your workspace"
          >
            <span className="global-loading-progress-fill" />
          </div>
        </div>
      </div>

      <footer className="global-loading-footer">
        <span className="global-loading-footer-line" aria-hidden="true" />
        <span className="global-loading-footer-text">
          Powered by <strong>I2V</strong>
        </span>
        <span className="global-loading-footer-line" aria-hidden="true" />
      </footer>
    </div>,
    document.body,
  )
}

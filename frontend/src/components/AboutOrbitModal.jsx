import { useEffect, useRef } from 'react'
import { createPortal } from 'react-dom'
import { X } from 'lucide-react'

export default function AboutOrbitModal({ open, onClose }) {
  const closeRef = useRef(null)

  useEffect(() => {
    if (!open) return undefined
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', handleKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    closeRef.current?.focus()
    return () => {
      document.removeEventListener('keydown', handleKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [open, onClose])

  if (!open) return null

  return createPortal(
    <div
      className="about-orbit-overlay"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="about-orbit-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="about-orbit-title"
        aria-describedby="about-orbit-description"
      >
        <button
          ref={closeRef}
          type="button"
          className="about-orbit-close"
          onClick={onClose}
          aria-label="Close About I2V Orbit"
        >
          <X size={18} aria-hidden="true" />
        </button>

        <div className="about-orbit-mark" aria-hidden="true">
          <img src="/i2v-logo.png" alt="" draggable="false" />
        </div>
        <span className="about-orbit-kicker">About</span>
        <h2 id="about-orbit-title">I2V Orbit</h2>
        <p className="about-orbit-tagline">One Platform. Complete Operations.</p>
        <p className="about-orbit-copy" id="about-orbit-description">
          I2V Orbit brings attendance, field activities, expense visibility, mapping and
          administrative workflows into one connected workspace for I2V teams.
        </p>

        <div className="about-orbit-meta">
          <div>
            <span>Product</span>
            <strong>I2V Orbit</strong>
          </div>
          <div>
            <span>Workspace</span>
            <strong>Field Operations</strong>
          </div>
          <div>
            <span>Experience</span>
            <strong>Enterprise workspace</strong>
          </div>
        </div>

        <p className="about-orbit-footnote">
          © {new Date().getFullYear()} I2V. All rights reserved.
        </p>
      </section>
    </div>,
    document.body,
  )
}

import { useEffect } from 'react'

/**
 * Gives portaled and inline modals a smooth visual exit without changing
 * any modal's state ownership or close behavior.
 *
 * When React removes a `.modal-backdrop`, a non-interactive visual copy is
 * briefly faded out over the page. The real modal has already unmounted, so
 * form data, focus handling and business functions are untouched.
 */
export default function MotionExitGhosts() {
  useEffect(() => {
    if (typeof MutationObserver === 'undefined' || typeof document === 'undefined') {
      return undefined
    }

    const observer = new MutationObserver((mutations) => {
      if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
      for (const mutation of mutations) {
        for (const node of mutation.removedNodes) {
          if (
            !(node instanceof HTMLElement) ||
            !node.classList.contains('modal-backdrop') ||
            node.classList.contains('motion-ghost') ||
            node.dataset.motionGhost === 'true'
          ) {
            continue
          }

          const ghost = node.cloneNode(true)
          ghost.classList.add('motion-ghost')
          ghost.dataset.motionGhost = 'true'
          ghost.setAttribute('aria-hidden', 'true')
          ghost.setAttribute('inert', '')
          ghost.style.pointerEvents = 'none'

          // Avoid duplicate IDs and mirror live field values for a seamless fade.
          ghost.querySelectorAll('[id]').forEach((element) => element.removeAttribute('id'))
          const liveInputs = Array.from(node.querySelectorAll('input, textarea, select'))
          const ghostFields = Array.from(ghost.querySelectorAll('input, textarea, select'))
          ghostFields.forEach((field, index) => {
            const live = liveInputs[index]
            if (!live) return
            if (field instanceof HTMLInputElement && live instanceof HTMLInputElement) {
              if (field.type === 'checkbox' || field.type === 'radio') {
                field.checked = live.checked
              } else {
                field.value = live.value
              }
            } else if (
              field instanceof HTMLTextAreaElement &&
              live instanceof HTMLTextAreaElement
            ) {
              field.value = live.value
            } else if (
              field instanceof HTMLSelectElement &&
              live instanceof HTMLSelectElement
            ) {
              field.selectedIndex = live.selectedIndex
            }
          })

          document.body.appendChild(ghost)
          window.setTimeout(() => ghost.remove(), 220)
        }
      }
    })

    observer.observe(document.body, { childList: true, subtree: true })
    return () => observer.disconnect()
  }, [])

  return null
}

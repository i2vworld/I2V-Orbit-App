import { Component } from 'react'

/**
 * Top-level error boundary: a render error in any page must never leave the
 * workspace as a blank white screen. Shows the message and a reload action.
 */
export default class AppErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { error: null }
  }

  static getDerivedStateFromError(error) {
    return { error }
  }

  componentDidCatch(error, info) {
    console.error('Workspace render error:', error, info)
  }

  render() {
    const { error } = this.state
    if (!error) {
      return this.props.children
    }

    return (
      <div style={{ padding: '40px 32px', fontFamily: 'Inter, system-ui, sans-serif', color: '#151923' }}>
        <h1 style={{ fontSize: 22, margin: '0 0 6px' }}>Something went wrong</h1>
        <p style={{ color: '#697386', margin: '0 0 18px' }}>
          The I2V Orbit workspace hit an unexpected error. Reload the page to try again.
        </p>
        <pre
          style={{
            maxHeight: 320,
            overflow: 'auto',
            padding: 16,
            borderRadius: 10,
            background: '#f6f7fa',
            border: '1px solid #e7e9ef',
            fontSize: 12,
            lineHeight: 1.5,
          }}
        >
          {String(error?.stack || error)}
        </pre>
        <button
          type="button"
          onClick={() => window.location.reload()}
          style={{
            marginTop: 18,
            padding: '11px 20px',
            border: 0,
            borderRadius: 9,
            background: '#e31837',
            color: '#ffffff',
            fontSize: 14,
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          Reload
        </button>
      </div>
    )
  }
}

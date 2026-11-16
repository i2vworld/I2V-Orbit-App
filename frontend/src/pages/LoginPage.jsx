import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

function LoginLandscape() {
  return (
    <svg
      className="login-landscape"
      viewBox="0 0 1920 966"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
      focusable="false"
    >
      <defs>
        <linearGradient id="login-sky" x1="0" y1="0" x2="0.9" y2="0.45">
          <stop offset="0%" stopColor="#e8f4ea" />
          <stop offset="50%" stopColor="#f0f3e2" />
          <stop offset="100%" stopColor="#f8f1d4" />
        </linearGradient>
        <linearGradient id="login-hill-one" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#cae8c8" />
          <stop offset="100%" stopColor="#b7dfb9" />
        </linearGradient>
        <linearGradient id="login-hill-two" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#abe0ac" />
          <stop offset="100%" stopColor="#90cf98" />
        </linearGradient>
        <linearGradient id="login-hill-three" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#69c276" />
          <stop offset="100%" stopColor="#4bab5f" />
        </linearGradient>
        <linearGradient id="login-hill-four" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#359d49" />
          <stop offset="100%" stopColor="#2b8b3e" />
        </linearGradient>
        <linearGradient id="login-hill-five" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor="#217d33" />
          <stop offset="100%" stopColor="#186d2a" />
        </linearGradient>
        <filter id="login-sun-blur" x="-30%" y="-30%" width="160%" height="160%">
          <feGaussianBlur stdDeviation="2" />
        </filter>
        <g id="login-sprout">
          <path d="M0 0 C0 -17 0 -34 0 -57" />
          <path d="M0 -27 C-12 -33 -20 -46 -19 -58 C-7 -57 -1 -43 0 -30" />
          <path d="M0 -36 C11 -43 18 -55 17 -66 C5 -65 0 -53 0 -40" />
        </g>
      </defs>

      <rect width="1920" height="966" fill="url(#login-sky)" />
      <circle
        cx="1573"
        cy="112"
        r="91"
        fill="#fbedb6"
        opacity="0.9"
        filter="url(#login-sun-blur)"
      />

      <path
        d="M0 548 C160 512 306 490 500 497 C710 505 858 531 1072 507 C1270 484 1420 477 1606 503 C1742 522 1840 531 1920 514 L1920 966 L0 966 Z"
        fill="url(#login-hill-one)"
      />
      <path
        d="M0 659 C157 630 330 606 527 616 C722 626 874 664 1088 647 C1284 631 1456 603 1640 618 C1780 630 1862 654 1920 674 L1920 966 L0 966 Z"
        fill="url(#login-hill-two)"
      />
      <path
        d="M0 812 C204 774 407 748 620 774 C821 798 1007 806 1208 786 C1396 767 1568 752 1735 772 C1816 782 1880 795 1920 798 L1920 966 L0 966 Z"
        fill="url(#login-hill-three)"
      />
      <path
        d="M0 875 C197 853 388 843 602 859 C823 875 1006 862 1210 846 C1404 831 1595 828 1762 846 C1836 854 1888 860 1920 856 L1920 966 L0 966 Z"
        fill="url(#login-hill-four)"
      />
      <path
        d="M0 900 C242 884 495 912 762 906 C1049 899 1298 879 1555 892 C1712 900 1837 900 1920 893 L1920 966 L0 966 Z"
        fill="url(#login-hill-five)"
      />

      <line
        x1="0"
        y1="900"
        x2="1920"
        y2="900"
        stroke="#7bc486"
        strokeWidth="1.5"
        opacity="0.35"
      />

      <g fill="none" stroke="#1d6e2f" strokeWidth="3.2" strokeLinecap="round" opacity="0.52">
        <use href="#login-sprout" transform="translate(170 942) scale(0.86)" />
        <use href="#login-sprout" transform="translate(542 946) scale(0.86)" />
        <use href="#login-sprout" transform="translate(955 948) scale(0.86)" />
        <use href="#login-sprout" transform="translate(1323 946) scale(0.86)" />
        <use href="#login-sprout" transform="translate(1704 942) scale(0.86)" />
      </g>
    </svg>
  )
}

export default function LoginPage() {
  const { isAuthenticated, login } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [username, setUsername] = useState('Admin')
  const [password, setPassword] = useState('AdminI$V')
  const [error, setError] = useState('')

  const requestedPath = location.state?.from
  const destination =
    typeof requestedPath === 'string' &&
    requestedPath.startsWith('/') &&
    requestedPath !== '/login'
      ? requestedPath
      : '/'

  if (isAuthenticated) {
    return <Navigate to={destination} replace />
  }

  const handleSubmit = (event) => {
    event.preventDefault()
    setError('')

    if (!username.trim() || !password) {
      setError('Enter your username and password.')
      return
    }

    if (!login(username, password)) {
      setError('Invalid username or password.')
      setPassword('')
      return
    }

    navigate(destination, { replace: true })
  }

  return (
    <div className="login-page">
      <LoginLandscape />

      <main className="login-card">
        <div className="login-lockup" aria-label="i2v GroundOps">
          <img src="/i2v-logo.png" alt="i2v" />
          <span className="login-lockup-divider" aria-hidden="true" />
          <span className="login-lockup-title">GroundOps</span>
        </div>

        <h1>
          Welcome Back <span aria-hidden="true">👋</span>
        </h1>
        <p className="login-subtitle">Login to continue</p>

        <form className="login-form" onSubmit={handleSubmit} noValidate>
          <div className={`login-field ${error ? 'has-error' : ''}`}>
            <label htmlFor="login-username">Username <span>*</span></label>
            <input
              id="login-username"
              name="username"
              type="text"
              autoComplete="username"
              autoCapitalize="none"
              spellCheck="false"
              value={username}
              onChange={(event) => {
                setUsername(event.target.value)
                if (error) setError('')
              }}
            />
          </div>

          <div className={`login-field ${error ? 'has-error' : ''}`}>
            <label htmlFor="login-password">Password <span>*</span></label>
            <input
              id="login-password"
              name="password"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(event) => {
                setPassword(event.target.value)
                if (error) setError('')
              }}
            />
          </div>

          {error ? (
            <p className="login-error" role="alert" aria-live="polite">
              {error}
            </p>
          ) : null}

          <button type="submit" className="login-button">
            Login
          </button>
        </form>
      </main>
    </div>
  )
}

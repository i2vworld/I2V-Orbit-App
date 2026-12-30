import { useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowRight,
  CalendarDays,
  ChartNoAxesCombined,
  ClipboardCheck,
  Clock3,
  FileBarChart2,
  Layers3,
  LayoutDashboard,
  Leaf,
  LineChart,
  List,
  ListChecks,
  Package,
  Plus,
  Receipt,
  Search,
  Settings,
  ShieldCheck,
  Sprout,
  Store,
  Users as UsersIcon,
  Wallet,
} from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import {
  canCreateAdvances,
  canViewActivities,
  canViewAdvances,
  canViewAttendanceReports,
  canViewDemo,
  canViewExpenses,
  canViewNightHalt,
  isAdminRole,
  isAdvanceApproverRole,
  isOperationsManagerRole,
} from '../auth/roles'
import { useAuth } from '../context/AuthContext'
import { usePresence } from '../hooks/usePresence'
import { navigationItems } from './Sidebar'

const WORKSPACE_ACTIONS = [
  {
    label: 'Attendance Corrections',
    to: '/attendance/corrections',
    icon: ClipboardCheck,
    category: 'Attendance',
    managerOnly: true,
  },
  {
    label: 'Leaves',
    to: '/attendance/leaves',
    icon: CalendarDays,
    category: 'Attendance',
    managerOnly: true,
  },
  {
    label: 'Night Halt',
    to: '/attendance/night-halt',
    icon: Clock3,
    category: 'Attendance',
    managerOnly: true,
  },
]

const EXPENSE_VIEWS = [
  {
    label: 'Expense dashboard',
    to: '/expense?view=dashboard',
    icon: LayoutDashboard,
    category: 'Expense',
    keywords: 'expense pulse dashboard overview spend summary kpi reimbursement claims awaiting approval finance approved',
  },
  {
    label: 'Cashbook wallets',
    to: '/expense?view=wallets',
    icon: Wallet,
    category: 'Expense',
    keywords: 'cashbook wallets wallet balance balances supervisor wallets opening balance available balance cash my wallet team wallets',
  },
  {
    label: 'Cashbook spends',
    to: '/expense?view=spend-approvals',
    icon: Receipt,
    category: 'Expense',
    keywords: 'cashbook spends spend card spends transactions merchant expense status my card spends team card spends',
  },
  {
    label: 'Expense review & approval',
    to: '/expense?view=expense-review',
    icon: ClipboardCheck,
    category: 'Expense',
    keywords: 'expense review approval claims claim pending submitted approved rejected review approve reject receipts supporting documents my claims',
  },
  {
    label: 'Expense analysis',
    to: '/expense?view=analysis',
    icon: ChartNoAxesCombined,
    category: 'Expense',
    keywords: 'expense analysis analytics trends categories report comparisons spend analysis',
    adminOnly: true,
  },
  {
    label: 'Spend report',
    to: '/expense?view=report',
    icon: FileBarChart2,
    category: 'Expense',
    keywords: 'expense report spend report financial summary mis download export report',
    adminOnly: true,
  },
]

const ACTIVITY_VIEWS = [
  {
    label: 'Activity analysis',
    to: '/activities?tab=analysis',
    icon: ChartNoAxesCombined,
    category: 'Activities',
    keywords: 'activity analysis analytics charts reports trends month comparison activities summary',
    fieldOnly: true,
  },
]

const DEMO_VIEWS = [
  {
    label: 'Demo summary',
    to: '/demo?tab=demos&view=summary',
    icon: LineChart,
    category: 'Demo',
    keywords: 'demo summary demos overview field trials performance portfolio',
    fieldOnly: true,
  },
  {
    label: 'Demo cards',
    to: '/demo?tab=demos&view=demos',
    icon: ListChecks,
    category: 'Demo',
    keywords: 'demo cards demos list demos view crops efficacy',
    fieldOnly: true,
  },
  {
    label: 'Growers list',
    to: '/demo?tab=growers',
    icon: UsersIcon,
    category: 'Demo',
    keywords: 'growers list farmers growers demo farmers village mobile',
    fieldOnly: true,
  },
  {
    label: 'Crops',
    to: '/demo?tab=crops',
    icon: Leaf,
    category: 'Demo',
    keywords: 'crops crop demo crops list',
    fieldOnly: true,
  },
]

const SUPPLY_VIEWS = [
  {
    label: 'Request Supplies',
    to: '/hr-supplies?tab=requests',
    icon: Package,
    category: 'HO Supplies',
    keywords: 'request supplies supply requests ho supplies supplies order add request supplies',
  },
  {
    label: 'HO Supplies Inventory',
    to: '/hr-supplies?tab=inventory',
    icon: Package,
    category: 'HO Supplies',
    keywords: 'inventory stock supplies ho supplies inventory',
  },
]

const ADMIN_VIEWS = [
  {
    label: 'Users',
    to: '/admin?tab=management&section=users',
    icon: UsersIcon,
    category: 'Admin',
    keywords: 'user management users employees accounts add user edit user reset password roles status',
    adminOnly: true,
  },
  {
    label: 'Roles',
    to: '/admin?tab=management&section=roles',
    icon: ShieldCheck,
    category: 'Admin',
    keywords: 'role management roles permissions access geo level',
    adminOnly: true,
  },
  {
    label: 'Modules',
    to: '/admin?tab=management&section=modules',
    icon: Layers3,
    category: 'Admin',
    keywords: 'modules module management access active inactive',
    adminOnly: true,
  },
  {
    label: 'Features',
    to: '/admin?tab=management&section=features',
    icon: Settings,
    category: 'Admin',
    keywords: 'features feature list role features alias feature id module name',
    adminOnly: true,
  },
  {
    label: 'Role features',
    to: '/admin?tab=management&section=roleFeatures',
    icon: List,
    category: 'Admin',
    keywords: 'role features role-feature mapping permissions',
    adminOnly: true,
  },
  {
    label: 'User directory',
    to: '/admin?tab=directory',
    icon: UsersIcon,
    category: 'Admin',
    keywords: 'user directory employee directory contacts mobile roles user list',
    adminOnly: true,
  },
  {
    label: 'Products',
    to: '/admin?tab=products',
    icon: Package,
    category: 'Admin',
    keywords: 'products brands brand categories product segment',
    adminOnly: true,
  },
  {
    label: 'Geo',
    to: '/admin?tab=geo',
    icon: Sprout,
    category: 'Admin',
    keywords: 'geo units squads territories fots geography hierarchy',
    adminOnly: true,
  },
  {
    label: 'Lookups',
    to: '/admin?tab=lookups',
    icon: List,
    category: 'Admin',
    keywords: 'lookups lookup categories lookup values master data items',
    adminOnly: true,
  },
]

const VENDOR_VIEWS = [
  {
    label: 'Vendors',
    to: '/admin/vendors',
    icon: Store,
    category: 'Vendors',
    keywords:
      'vendors vendor master suppliers supplies service squad territory add vendor edit vendor',
  },
]

/**
 * Global topbar search. Searches every available module, subview and workflow
 * action and jumps to the selected destination with keyboard or pointer
 * navigation. Results are permission-aware for the signed-in role.
 */
export default function GlobalSearch() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [query, setQuery] = useState('')
  const [open, setOpen] = useState(false)
  const [activeIndex, setActiveIndex] = useState(0)
  const presence = usePresence(open, 140)
  const rootRef = useRef(null)
  const inputRef = useRef(null)
  const isMacPlatform =
    typeof navigator !== 'undefined' &&
    /mac|iphone|ipad|ipod/i.test(`${navigator.platform || ''} ${navigator.userAgent || ''}`)
  const searchShortcutLabel = isMacPlatform ? '\u2318K' : 'Ctrl K'

  const accessibleItems = useMemo(() => {
    const role = user?.role
    const features = user?.features
    const canExpense = canViewExpenses(role, features)
    const canActivities = canViewActivities(role, features)
    const canDemoPage = canViewDemo(role, features)
    const isAdmin = isAdminRole(role)
    const isOperationsManager = isOperationsManagerRole(role)
    const visibleNav = navigationItems
      .filter((item) => {
        if (item.vendorManagerOnly) return isOperationsManager
        if (item.to === '/admin') return isAdmin
        if (item.to === '/advances') return canViewAdvances(role, features)
        if (item.to === '/expense') return canExpense
        if (item.to === '/activities') return canActivities
        if (item.to === '/demo') return canDemoPage
        return true
      })
      .map((item) => ({
        label: item.label,
        to: item.to,
        icon: item.icon,
        category: item.to === '/' ? 'Overview' : 'Workspace',
        keywords: item.to === '/' ? 'dashboard home overview' : item.label,
        primary: true,
      }))
    const canReports = canViewAttendanceReports(role, features)
    const canNight = canViewNightHalt(role, features)
    const actions = WORKSPACE_ACTIONS
      .filter((item) => {
        if (item.to === '/attendance/night-halt') return canNight
        return canReports
      })
      .map(({ managerOnly, ...item }) => ({ ...item, primary: true }))
    const expenseViews = canExpense
      ? EXPENSE_VIEWS.filter((item) => !item.adminOnly || isAdmin).map((item) => ({
          ...item,
          primary: false,
        }))
      : []
    const activityViews = canActivities
      ? ACTIVITY_VIEWS.map((item) => ({ ...item, primary: false }))
      : []
    const demoViews = canDemoPage
      ? DEMO_VIEWS.map((item) => ({ ...item, primary: false }))
      : []
    const supplyViews = SUPPLY_VIEWS.map((item) => ({ ...item, primary: false }))
    const advanceViews = [
      ...(canCreateAdvances(role)
        ? [
            {
              label: 'New advance event',
              to: '/advances/new',
              icon: Plus,
              category: 'Advances',
              keywords: 'new advance event raise advance request cash advance event',
              primary: false,
            },
          ]
        : []),
      ...(isAdvanceApproverRole(role)
        ? [
            {
              label: 'Advance approvals',
              to: '/advances',
              icon: Wallet,
              category: 'Advances',
              keywords: 'advance approvals pending my approval approve events advances to approve',
              primary: false,
            },
          ]
        : []),
    ]
    const adminViews = isAdmin
      ? ADMIN_VIEWS.map((item) => ({ ...item, primary: false }))
      : []
    const vendorViews = isAdmin
      ? VENDOR_VIEWS.map((item) => ({ ...item, primary: false }))
      : []
    return [
      ...visibleNav,
      ...actions,
      ...expenseViews,
      ...activityViews,
      ...demoViews,
      ...supplyViews,
      ...advanceViews,
      ...vendorViews,
      ...adminViews,
    ]
  }, [user?.role, user?.features])

  const results = useMemo(() => {
    const term = query.trim().toLowerCase()
    if (!term) return accessibleItems.filter((item) => item.primary)
    const tokens = term.split(/\s+/).filter(Boolean)
    const score = (item) => {
      const label = item.label.toLowerCase()
      if (label === term) return 0
      if (label.startsWith(term)) return 1
      if (tokens.every((token) => label.includes(token))) return 2
      return 3
    }
    return accessibleItems
      .filter((item) => {
        const haystack = `${item.label} ${item.category} ${item.keywords || ''}`.toLowerCase()
        return tokens.every((token) => haystack.includes(token))
      })
      .sort((a, b) => score(a) - score(b) || a.label.localeCompare(b.label))
  }, [accessibleItems, query])

  useEffect(() => {
    setActiveIndex(0)
  }, [query, open])

  useEffect(() => {
    if (!open) return undefined
    const handlePointerDown = (event) => {
      if (!rootRef.current?.contains(event.target)) setOpen(false)
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        event.stopPropagation()
        setOpen(false)
        inputRef.current?.blur()
      }
    }
    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open])

  useEffect(() => {
    const handleShortcut = (event) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        inputRef.current?.focus()
        setOpen(true)
      }
    }
    window.addEventListener('keydown', handleShortcut)
    return () => window.removeEventListener('keydown', handleShortcut)
  }, [])

  const choose = (item) => {
    if (!item) return
    setOpen(false)
    setQuery('')
    inputRef.current?.blur()
    navigate(item.to)
  }

  const handleInputKeyDown = (event) => {
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setOpen(true)
      setActiveIndex((index) =>
        results.length ? (index + 1) % results.length : 0,
      )
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setOpen(true)
      setActiveIndex((index) =>
        results.length ? (index - 1 + results.length) % results.length : 0,
      )
    } else if (event.key === 'Enter') {
      event.preventDefault()
      if (open && results[activeIndex]) choose(results[activeIndex])
    } else if (event.key === 'Escape') {
      event.stopPropagation()
      setOpen(false)
      inputRef.current?.blur()
    }
  }

  return (
    <div className="topbar-search" ref={rootRef}>
      <div className={`global-search ${open ? 'is-open' : ''}`}>
        <Search size={16} className="global-search-icon" aria-hidden="true" />
        <input
          ref={inputRef}
          type="search"
          className="global-search-input"
          placeholder="Search pages, views & workflows..."
          value={query}
          onChange={(event) => {
            setQuery(event.target.value)
            setOpen(true)
          }}
          onFocus={() => setOpen(true)}
          onKeyDown={handleInputKeyDown}
          role="combobox"
          aria-label="Global search"
          aria-autocomplete="list"
          aria-expanded={open}
          aria-controls="global-search-results"
          autoComplete="off"
          spellCheck="false"
        />
        <kbd
          className="global-search-kbd"
          aria-hidden="true"
          title={isMacPlatform ? 'Press \u2318K to focus search' : 'Press Ctrl+K to focus search'}
        >
          {searchShortcutLabel}
        </kbd>
      </div>

      {presence.mounted ? (
        <div
          className={`global-search-panel ${presence.closing ? 'is-closing' : ''}`}
          id="global-search-results"
          role="listbox"
          aria-label="Search results"
        >
          <div className="global-search-panel-head">
            <span>{query.trim() ? 'Results' : 'Jump to'}</span>
            <small>{results.length}</small>
          </div>
          {results.length ? (
            <div className="global-search-list">
              {results.map((item, index) => {
                const Icon = item.icon
                return (
                  <button
                    key={`${item.to}-${item.label}`}
                    type="button"
                    role="option"
                    aria-selected={index === activeIndex}
                    className={`global-search-item ${index === activeIndex ? 'is-active' : ''}`}
                    onMouseEnter={() => setActiveIndex(index)}
                    onClick={() => choose(item)}
                  >
                    <span className="global-search-item-icon" aria-hidden="true">
                      <Icon size={16} />
                    </span>
                    <span className="global-search-item-copy">
                      <strong>{item.label}</strong>
                      <small>{item.category}</small>
                    </span>
                    <ArrowRight size={15} aria-hidden="true" />
                  </button>
                )
              })}
            </div>
          ) : (
            <div className="global-search-empty">
              No matching pages, views or workflows for &quot;{query.trim()}&quot;.</div>
          )}
        </div>
      ) : null}
    </div>
  )
}

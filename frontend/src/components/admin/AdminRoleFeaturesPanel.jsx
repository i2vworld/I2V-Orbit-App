import { useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowLeft,
  Check,
  ChevronRight,
  LoaderCircle,
  Search,
  ShieldCheck,
} from 'lucide-react'
import ErrorState from '../ErrorState'
import { adminApi } from '../../api/client'

function normalizeText(value) {
  return String(value || '').trim().toLowerCase()
}

function normalizeFeatureId(value) {
  return String(value || '').trim().toUpperCase()
}

function featureMatches(feature, moduleName, query) {
  if (!query) return true
  const needle = normalizeText(query)
  return [feature.aliasFeatureId, feature.featureName, feature.featureId, moduleName]
    .filter(Boolean)
    .some((value) => normalizeText(value).includes(needle))
}

function sameSet(left, right) {
  if (left.size !== right.size) return false
  for (const value of left) {
    if (!right.has(value)) return false
  }
  return true
}

function ModuleCheckbox({ checked, indeterminate, onChange, label }) {
  const ref = useRef(null)
  useEffect(() => {
    if (ref.current) ref.current.indeterminate = Boolean(indeterminate)
  }, [indeterminate])
  return (
    <input
      ref={ref}
      type="checkbox"
      checked={checked}
      onChange={(event) => onChange(event.target.checked)}
      aria-label={label}
    />
  )
}

export default function AdminRoleFeaturesPanel() {
  const [catalog, setCatalog] = useState(null)
  const [catalogLoading, setCatalogLoading] = useState(true)
  const [catalogError, setCatalogError] = useState(null)
  const [reloadToken, setReloadToken] = useState(0)
  const [selectedRoleId, setSelectedRoleId] = useState('')
  const [roleState, setRoleState] = useState(null)
  const [roleLoading, setRoleLoading] = useState(false)
  const [roleError, setRoleError] = useState(null)
  const [activeFeatureIds, setActiveFeatureIds] = useState(() => new Set())
  const [initialFeatureIds, setInitialFeatureIds] = useState(() => new Set())
  const [query, setQuery] = useState('')
  const [activeModuleId, setActiveModuleId] = useState('')
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState(null)
  const [notice, setNotice] = useState(null)
  const featureAreaRef = useRef(null)

  useEffect(() => {
    const controller = new AbortController()
    setCatalogLoading(true)
    setCatalogError(null)
    adminApi
      .roleFeatureCatalog(controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return
        setCatalog(data)
        const roles = data?.roles || []
        setSelectedRoleId((current) =>
          current && roles.some((role) => role.roleId === current) ? current : '',
        )
        setActiveModuleId((current) => current || data?.modules?.[0]?.moduleId || '')
      })
      .catch((error) => {
        if (error?.name === 'AbortError') return
        setCatalogError(error)
      })
      .finally(() => {
        if (!controller.signal.aborted) setCatalogLoading(false)
      })
    return () => controller.abort()
  }, [reloadToken])

  useEffect(() => {
    if (!selectedRoleId) {
      setRoleState(null)
      setRoleError(null)
      setActiveFeatureIds(new Set())
      setInitialFeatureIds(new Set())
      return undefined
    }
    const controller = new AbortController()
    setRoleLoading(true)
    setRoleError(null)
    setSaveError(null)
    setNotice(null)
    adminApi
      .roleFeatures(selectedRoleId, controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return
        const ids = new Set((data?.activeFeatureIds || []).map(normalizeFeatureId))
        setRoleState(data)
        setActiveFeatureIds(new Set(ids))
        setInitialFeatureIds(new Set(ids))
      })
      .catch((error) => {
        if (error?.name === 'AbortError') return
        setRoleError(error)
        setRoleState(null)
        setActiveFeatureIds(new Set())
        setInitialFeatureIds(new Set())
      })
      .finally(() => {
        if (!controller.signal.aborted) setRoleLoading(false)
      })
    return () => controller.abort()
  }, [selectedRoleId, reloadToken])

  const roles = catalog?.roles || []
  const modules = catalog?.modules || []
  const allFeatures = useMemo(
    () => modules.flatMap((module) => module.features || []),
    [modules],
  )
  const knownFeatureIds = useMemo(
    () => new Set(allFeatures.map((feature) => normalizeFeatureId(feature.featureId))),
    [allFeatures],
  )

  const selectedRole = useMemo(
    () => roles.find((role) => role.roleId === selectedRoleId) || null,
    [roles, selectedRoleId],
  )

  const visibleModules = useMemo(() => {
    return modules
      .map((module) => ({
        ...module,
        features: (module.features || []).filter((feature) =>
          featureMatches(feature, module.moduleName, query),
        ),
      }))
      .filter((module) => module.features.length > 0)
  }, [modules, query])

  const activeModule = useMemo(
    () => modules.find((module) => module.moduleId === activeModuleId) || modules[0] || null,
    [modules, activeModuleId],
  )

  useEffect(() => {
    if (!modules.length) return
    if (!activeModuleId || !modules.some((module) => module.moduleId === activeModuleId)) {
      setActiveModuleId(modules[0].moduleId)
    }
  }, [modules, activeModuleId])

  useEffect(() => {
    if (!query.trim() || !visibleModules.length) return
    if (!visibleModules.some((module) => module.moduleId === activeModuleId)) {
      setActiveModuleId(visibleModules[0].moduleId)
    }
  }, [query, visibleModules, activeModuleId])

  const activeModuleFeatures = activeModule?.features || []
  const visibleActiveFeatures = useMemo(
    () =>
      activeModuleFeatures.filter((feature) =>
        featureMatches(feature, activeModule?.moduleName, query),
      ),
    [activeModuleFeatures, activeModule?.moduleName, query],
  )

  const checkedCount = useMemo(() => {
    let count = 0
    allFeatures.forEach((feature) => {
      if (activeFeatureIds.has(normalizeFeatureId(feature.featureId))) count += 1
    })
    return count
  }, [activeFeatureIds, allFeatures])

  const dirty = useMemo(() => !sameSet(activeFeatureIds, initialFeatureIds), [
    activeFeatureIds,
    initialFeatureIds,
  ])
  const selectedRoleName = selectedRole?.roleName || roleState?.roleName || ''

  useEffect(() => {
    if (!dirty) return undefined
    const handler = (event) => {
      event.preventDefault()
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', handler)
    return () => window.removeEventListener('beforeunload', handler)
  }, [dirty])

  const openRole = (roleId) => {
    setNotice(null)
    setSaveError(null)
    setQuery('')
    setSelectedRoleId(roleId)
    setActiveModuleId('')
  }

  const backToRoles = () => {
    if (
      dirty &&
      !window.confirm(
        `There are unsaved permission changes${
          selectedRoleName ? ` for ${selectedRoleName}` : ''
        }. Leave without saving?`,
      )
    ) {
      return
    }
    setSelectedRoleId('')
    setRoleState(null)
    setRoleError(null)
    setNotice(null)
    setSaveError(null)
    setQuery('')
    setActiveFeatureIds(new Set())
    setInitialFeatureIds(new Set())
  }

  const toggleFeature = (featureId, checked) => {
    const key = normalizeFeatureId(featureId)
    if (!key) return
    setNotice(null)
    setSaveError(null)
    setActiveFeatureIds((current) => {
      const next = new Set(current)
      if (checked) next.add(key)
      else next.delete(key)
      return next
    })
  }

  const toggleModule = (module, checked) => {
    setNotice(null)
    setSaveError(null)
    setActiveFeatureIds((current) => {
      const next = new Set(current)
      ;(module.features || []).forEach((feature) => {
        const key = normalizeFeatureId(feature.featureId)
        if (!key) return
        if (checked) next.add(key)
        else next.delete(key)
      })
      return next
    })
  }

  const selectAll = () => {
    setNotice(null)
    setSaveError(null)
    setActiveFeatureIds(new Set(allFeatures.map((feature) => normalizeFeatureId(feature.featureId))))
  }

  const clearAll = () => {
    setNotice(null)
    setSaveError(null)
    setActiveFeatureIds(new Set())
  }

  const discardChanges = () => {
    setActiveFeatureIds(new Set(initialFeatureIds))
    setNotice(null)
    setSaveError(null)
  }

  const selectModule = (moduleId) => {
    setActiveModuleId(moduleId)
    if (featureAreaRef.current) {
      featureAreaRef.current.scrollTop = 0
    }
  }

  const handleSave = async () => {
    if (!selectedRoleId || saving || roleLoading) return
    setSaving(true)
    setSaveError(null)
    setNotice(null)
    try {
      const payloadIds = [...activeFeatureIds]
        .filter((featureId) => knownFeatureIds.has(featureId))
        .sort()
      const saved = await adminApi.saveRoleFeatures(selectedRoleId, {
        activeFeatureIds: payloadIds,
      })
      const ids = new Set((saved?.activeFeatureIds || payloadIds).map(normalizeFeatureId))
      setRoleState(saved || roleState)
      setActiveFeatureIds(new Set(ids))
      setInitialFeatureIds(new Set(ids))
      setNotice({
        title: 'Permissions saved',
        detail: `${selectedRoleName || 'This role'} now has ${ids.size} active feature${
          ids.size === 1 ? '' : 's'
        }. Users with this role receive the change at their next sign-in.`,
      })
    } catch (error) {
      setSaveError(error?.message || 'Could not save role permissions.')
    } finally {
      setSaving(false)
    }
  }

  if (catalogError) {
    return (
      <ErrorState
        error={catalogError}
        onRetry={() => setReloadToken((value) => value + 1)}
        title="Unable to load role features"
      />
    )
  }

  if (catalogLoading && !catalog) {
    return (
      <div className="admin-panel">
        <div className="all-emp-loading" aria-label="Loading role features">
          <LoaderCircle size={20} className="is-spinning" />
          <span>Reading roles and features from the database…</span>
        </div>
      </div>
    )
  }

  if (roles.length === 0) {
    return (
      <div className="admin-panel">
        <div className="rf-empty">
          <ShieldCheck size={28} aria-hidden="true" />
          <strong>No active roles found</strong>
          <span>Add or activate a role under User management → Roles first.</span>
        </div>
      </div>
    )
  }

  if (!selectedRoleId) {
    return (
      <section
        className="admin-panel role-features-panel rf-landing"
        aria-label="Role permissions"
      >
        <div className="rf-topbar">
          <div className="rf-title-block">
            <span className="rf-kicker">Access control</span>
            <h2>Role Permissions</h2>
            <p>
              Select a role to view and assign its module features. Permissions are shared
              with the GroundOps workspace and apply to users when they next sign in.
            </p>
          </div>
          <span className="rf-pill">
            <ShieldCheck size={14} aria-hidden="true" />
            {roles.length} active role{roles.length === 1 ? '' : 's'}
          </span>
        </div>

        <div className="rf-landing-body">
          <div className="rf-role-grid">
            {roles.map((role) => (
              <button
                key={role.roleId}
                type="button"
                className="rf-role-card"
                onClick={() => openRole(role.roleId)}
                aria-label={`Open permissions for ${role.roleName}`}
              >
                <span className="rf-role-icon" aria-hidden="true">
                  <ShieldCheck size={18} />
                </span>
                <span className="rf-role-copy">
                  <strong>{role.roleName}</strong>
                  <small>
                    {role.roleId} · {role.userCount} user{role.userCount === 1 ? '' : 's'}
                  </small>
                </span>
                <ChevronRight size={17} className="rf-role-chevron" aria-hidden="true" />
              </button>
            ))}
          </div>
        </div>
      </section>
    )
  }

  return (
    <section className="admin-panel role-features-panel" aria-label="Role features">
      <div className="rf-topbar">
        <div className="rf-title-block">
          <button type="button" className="rf-back-button" onClick={backToRoles}>
            <ArrowLeft size={15} aria-hidden="true" />
            All roles
          </button>
          <span className="rf-kicker">Role Permissions</span>
          <h2>{selectedRoleName}</h2>
          <p>
            {selectedRole
              ? `${selectedRole.roleId} · ${selectedRole.userCount} user${
                  selectedRole.userCount === 1 ? '' : 's'
                } · assign module features below.`
              : 'Assign module features for this role.'}
          </p>
        </div>
        <span className="rf-pill">
          <ShieldCheck size={14} aria-hidden="true" />
          {checkedCount} of {allFeatures.length} granted
        </span>
      </div>

      <div className="rf-toolbar">
        <label className="rf-search">
          <Search size={16} aria-hidden="true" />
          <input
            type="search"
            value={query}
            placeholder="Search module, feature or code…"
            aria-label="Search role features"
            onChange={(event) => setQuery(event.target.value)}
          />
        </label>

        <div className="rf-toolbar-actions">
          <button
            type="button"
            className="rf-btn rf-btn-ghost"
            onClick={selectAll}
            disabled={roleLoading || saving || allFeatures.length === 0}
          >
            Select all
          </button>
          <button
            type="button"
            className="rf-btn rf-btn-ghost"
            onClick={clearAll}
            disabled={roleLoading || saving || activeFeatureIds.size === 0}
          >
            Clear all
          </button>
          <button
            type="button"
            className="rf-btn rf-btn-outline"
            onClick={discardChanges}
            disabled={!dirty || saving}
          >
            Discard
          </button>
          <button
            type="button"
            className="rf-btn rf-btn-primary"
            onClick={handleSave}
            disabled={!dirty || saving || roleLoading || !selectedRoleId}
          >
            {saving ? (
              <LoaderCircle size={15} className="is-spinning" aria-hidden="true" />
            ) : (
              <Check size={15} aria-hidden="true" />
            )}
            {saving ? 'Saving…' : 'Save permissions'}
          </button>
        </div>
      </div>

      {selectedRole && (
        <div className="rf-summary">
          <div>
            <strong>{selectedRole.roleName}</strong>
            <span>
              {selectedRole.roleId} · {selectedRole.userCount} user
              {selectedRole.userCount === 1 ? '' : 's'}
            </span>
          </div>
          <span className={`rf-progress ${dirty ? 'is-dirty' : ''}`}>
            {checkedCount} of {allFeatures.length} features granted
            {dirty ? ' · Unsaved changes' : ''}
          </span>
        </div>
      )}

      {notice ? (
        <div className="rf-banner is-success" role="status">
          <strong>{notice.title}</strong>
          <span>{notice.detail}</span>
        </div>
      ) : null}
      {saveError ? (
        <div className="rf-banner is-error" role="alert">
          <strong>Could not save permissions</strong>
          <span>{saveError}</span>
        </div>
      ) : null}
      {roleError ? (
        <div className="rf-banner is-error" role="alert">
          <strong>Could not load this role</strong>
          <span>{roleError.message || 'Try selecting the role again.'}</span>
        </div>
      ) : null}

      {roleLoading ? (
        <div className="rf-loading" role="status">
          <LoaderCircle size={18} className="is-spinning" aria-hidden="true" />
          Loading permissions…
        </div>
      ) : (
        <div className="rf-body">
          <aside className="rf-module-rail" aria-label="Feature modules">
            {modules.map((module) => {
              const enabledInModule = (module.features || []).filter((feature) =>
                activeFeatureIds.has(normalizeFeatureId(feature.featureId)),
              ).length
              const totalInModule = (module.features || []).length
              const matching = visibleModules.some((item) => item.moduleId === module.moduleId)
              return (
                <button
                  key={module.moduleId}
                  type="button"
                  className={`rf-module-link ${activeModule?.moduleId === module.moduleId ? 'is-active' : ''} ${
                    query && !matching ? 'is-dimmed' : ''
                  }`}
                  onClick={() => selectModule(module.moduleId)}
                >
                  <span className="rf-module-name">{module.moduleName}</span>
                  <span className="rf-module-count">
                    {enabledInModule}/{totalInModule}
                  </span>
                </button>
              )
            })}
          </aside>

          <div className="rf-feature-area" ref={featureAreaRef}>
            {!activeModule || visibleActiveFeatures.length === 0 ? (
              <div className="rf-empty rf-empty-compact">
                <strong>
                  {query.trim()
                    ? `No features in ${activeModule?.moduleName || 'this module'} match “${query.trim()}”`
                    : 'No features available'}
                </strong>
                <span>Choose another module on the left or search another feature name.</span>
              </div>
            ) : (
              (() => {
                const features = activeModuleFeatures
                const checkedInModule = features.filter((feature) =>
                  activeFeatureIds.has(normalizeFeatureId(feature.featureId)),
                ).length
                const allChecked = features.length > 0 && checkedInModule === features.length
                const partial = checkedInModule > 0 && !allChecked
                return (
                  <section
                    id={`role-feature-module-${activeModule.moduleId}`}
                    className="rf-module-card"
                    aria-labelledby={`rf-module-title-${activeModule.moduleId}`}
                  >
                    <header className="rf-module-card-head">
                      <div>
                        <h3 id={`rf-module-title-${activeModule.moduleId}`}>
                          {activeModule.moduleName}
                        </h3>
                        <span>
                          {checkedInModule} of {features.length} enabled · {activeModule.moduleId}
                        </span>
                      </div>
                      <label className="rf-module-toggle">
                        <ModuleCheckbox
                          checked={allChecked}
                          indeterminate={partial}
                          onChange={(checked) => toggleModule(activeModule, checked)}
                          label={`Toggle all ${activeModule.moduleName} features`}
                        />
                        <span>{allChecked ? 'Module enabled' : 'Enable module'}</span>
                      </label>
                    </header>

                    <div className="rf-feature-grid">
                      {visibleActiveFeatures.map((feature) => {
                        const key = normalizeFeatureId(feature.featureId)
                        const checked = activeFeatureIds.has(key)
                        return (
                          <label
                            key={feature.featureId}
                            className={`rf-feature-card ${checked ? 'is-checked' : ''}`}
                          >
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={(event) =>
                                toggleFeature(feature.featureId, event.target.checked)
                              }
                            />
                            <span className="rf-feature-copy">
                              <strong>{feature.featureName}</strong>
                              <small>
                                {feature.aliasFeatureId || 'No alias'} · {feature.featureId}
                              </small>
                            </span>
                          </label>
                        )
                      })}
                    </div>
                  </section>
                )
              })()
            )}
          </div>
        </div>
      )}
    </section>
  )
}

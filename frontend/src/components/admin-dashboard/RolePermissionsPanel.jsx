import { useEffect, useMemo, useRef, useState } from 'react'
import {
  ArrowLeft,
  Check,
  ChevronRight,
  LoaderCircle,
  Save,
  Search,
  UserRound,
  UsersRound,
} from 'lucide-react'
import { adminApi } from '../../api/client'

function collectGranted(data) {
  const selected = new Set()
  for (const module of data?.modules || []) {
    for (const feature of module.features || []) {
      if (feature.active && feature.granted) {
        selected.add(feature.featureId)
      }
    }
  }
  return selected
}

function matchesFeature(feature, needle) {
  if (!needle) return true
  const value = needle.toLowerCase()
  return (
    String(feature.featureName || '').toLowerCase().includes(value) ||
    String(feature.aliasFeatureId || '').toLowerCase().includes(value) ||
    String(feature.moduleName || '').toLowerCase().includes(value)
  )
}

export default function RolePermissionsPanel({ roles = [], rolesLoading = false, rolesError = null }) {
  const activeRoles = useMemo(() => roles.filter((role) => role.active), [roles])
  const [selectedRoleId, setSelectedRoleId] = useState(null)
  const [view, setView] = useState('list')
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(false)
  const [loadError, setLoadError] = useState(null)
  const [selectedModuleId, setSelectedModuleId] = useState(null)
  const [selectedFeatures, setSelectedFeatures] = useState(() => new Set())
  const [search, setSearch] = useState('')
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState(null)
  const [notice, setNotice] = useState('')
  const selectAllRef = useRef(null)

  useEffect(() => {
    if (!selectedRoleId) {
      setData(null)
      setLoadError(null)
      setLoading(false)
      return undefined
    }
    const controller = new AbortController()
    setLoading(true)
    setLoadError(null)
    setSaveError(null)
    setNotice('')
    adminApi
      .roleFeatures(selectedRoleId, controller.signal)
      .then((response) => {
        if (controller.signal.aborted) return
        setData(response)
        setSelectedFeatures(collectGranted(response))
        setSelectedModuleId(response.modules?.[0]?.moduleId || null)
        setSearch('')
      })
      .catch((error) => {
        if (controller.signal.aborted || error.name === 'AbortError') return
        setLoadError(error)
        setData(null)
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [selectedRoleId])

  const activeModules = useMemo(
    () => (data?.modules || []).filter((module) => module.moduleId),
    [data],
  )
  const currentModule = useMemo(
    () => activeModules.find((module) => module.moduleId === selectedModuleId) || null,
    [activeModules, selectedModuleId],
  )
  const visibleFeatures = useMemo(
    () => (currentModule?.features || []).filter((feature) => matchesFeature(feature, search)),
    [currentModule, search],
  )
  const moduleEligibleFeatures = useMemo(
    () => (currentModule?.features || []).filter((feature) => feature.active),
    [currentModule],
  )
  const allEligibleSelected =
    moduleEligibleFeatures.length > 0 &&
    moduleEligibleFeatures.every((feature) => selectedFeatures.has(feature.featureId))
  const someEligibleSelected = moduleEligibleFeatures.some((feature) =>
    selectedFeatures.has(feature.featureId),
  )

  useEffect(() => {
    if (selectAllRef.current) {
      selectAllRef.current.indeterminate =
        someEligibleSelected && !allEligibleSelected
    }
  }, [allEligibleSelected, someEligibleSelected])

  const selectedCount = selectedFeatures.size
  const totalFeatures = data?.totalFeatures ?? 0

  const moduleGrantedCount = (module) =>
    (module.features || []).filter(
      (feature) => feature.active && selectedFeatures.has(feature.featureId),
    ).length

  const toggleFeature = (feature) => {
    if (!feature.active || saving) return
    setNotice('')
    setSaveError(null)
    setSelectedFeatures((current) => {
      const next = new Set(current)
      if (next.has(feature.featureId)) {
        next.delete(feature.featureId)
      } else {
        next.add(feature.featureId)
      }
      return next
    })
  }

  const toggleAllInModule = () => {
    if (!currentModule || saving) return
    setNotice('')
    setSaveError(null)
    setSelectedFeatures((current) => {
      const next = new Set(current)
      const eligible = (currentModule.features || []).filter((feature) => feature.active)
      if (eligible.length > 0 && eligible.every((feature) => next.has(feature.featureId))) {
        eligible.forEach((feature) => next.delete(feature.featureId))
      } else {
        eligible.forEach((feature) => next.add(feature.featureId))
      }
      return next
    })
  }

  const save = async () => {
    if (!selectedRoleId || saving) return
    setSaving(true)
    setSaveError(null)
    setNotice('')
    try {
      const response = await adminApi.saveRoleFeatures(
        selectedRoleId,
        Array.from(selectedFeatures),
        null,
      )
      setData(response)
      setSelectedFeatures(collectGranted(response))
      setSelectedModuleId((current) => {
        if (response.modules?.some((module) => module.moduleId === current)) return current
        return response.modules?.[0]?.moduleId || null
      })
      setNotice('Role permissions saved.')
    } catch (error) {
      setSaveError(error)
    } finally {
      setSaving(false)
    }
  }

  if (view === 'list') {
    return (
      <section className="ga-panel ga-role-permissions" aria-labelledby="role-permissions-title">
        <header className="ga-panel-header ga-role-list-header">
          <span className="ga-round-icon" aria-hidden="true">
            <UsersRound size={19} />
          </span>
          <div className="ga-panel-title-group">
            <h1 id="role-permissions-title">Role Permissions</h1>
            <span>{activeRoles.length} active roles</span>
          </div>
        </header>
        <div className="ga-role-list-intro">
          Pick a role to view and change what it can use.
        </div>

        {rolesLoading ? (
          <div className="ga-loading">
            <LoaderCircle size={20} className="is-spinning" />
            <span>Loading roles...</span>
          </div>
        ) : rolesError ? (
          <div className="ga-inline-error" role="alert">
            {rolesError.message || 'Roles could not be loaded.'}
          </div>
        ) : activeRoles.length === 0 ? (
          <div className="ga-empty">No active roles found.</div>
        ) : (
          <div className="ga-role-grid">
            {activeRoles.map((role) => (
              <button
                key={role.roleId}
                type="button"
                className={`ga-role-card ${
                  selectedRoleId === role.roleId ? 'is-selected' : ''
                }`}
                onClick={() => {
                  setSelectedRoleId(role.roleId)
                  setView('assignment')
                }}
              >
                <span className="ga-role-card-icon" aria-hidden="true">
                  <UserRound size={17} />
                </span>
                <span className="ga-role-card-name" title={role.name}>
                  {role.name}
                </span>
                <ChevronRight size={17} className="ga-role-card-chevron" aria-hidden="true" />
              </button>
            ))}
          </div>
        )}
      </section>
    )
  }

  const selectedRole = activeRoles.find((role) => role.roleId === selectedRoleId)

  return (
    <section className="ga-panel ga-role-assignment" aria-labelledby="role-assignment-title">
      <header className="ga-assignment-toolbar">
        <button
          type="button"
          className="ga-back-button"
          onClick={() => setView('list')}
          aria-label="Back to roles"
        >
          <ArrowLeft size={17} />
        </button>
        <span className="ga-role-label">ROLE</span>
        <select
          className="ga-role-select"
          value={selectedRoleId}
          onChange={(event) => setSelectedRoleId(event.target.value)}
          aria-label="Selected role"
        >
          {activeRoles.map((role) => (
            <option key={role.roleId} value={role.roleId}>
              {role.name}
            </option>
          ))}
        </select>
        <span className="ga-granted-summary">
          {selectedCount} of {totalFeatures} granted
        </span>
        <label className="ga-feature-search">
          <Search size={17} aria-hidden="true" />
          <input
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search features..."
            aria-label="Search features"
          />
        </label>
        <button
          type="button"
          className="ga-save-button"
          onClick={save}
          disabled={saving || loading || !data}
        >
          {saving ? <LoaderCircle size={17} className="is-spinning" /> : <Save size={17} />}
          <span>{saving ? 'Saving...' : 'Save'}</span>
        </button>
      </header>

      <h1 className="ga-visually-hidden" id="role-assignment-title">
        {selectedRole?.name || 'Role'} permissions
      </h1>

      {loadError ? (
        <div className="ga-inline-error" role="alert">
          {loadError.message || 'Role permissions could not be loaded.'}
        </div>
      ) : null}
      {saveError ? (
        <div className="ga-inline-error" role="alert">
          {saveError.message || 'Role permissions could not be saved.'}
        </div>
      ) : null}
      {notice ? (
        <div className="ga-inline-success" role="status">
          <Check size={16} />
          {notice}
        </div>
      ) : null}

      {loading ? (
        <div className="ga-loading">
          <LoaderCircle size={20} className="is-spinning" />
          <span>Loading role permissions...</span>
        </div>
      ) : data ? (
        <div className="ga-permission-layout">
          <aside className="ga-module-list" aria-label="Feature modules">
            {activeModules.map((module) => (
              <button
                key={module.moduleId}
                type="button"
                className={`ga-module-item ${
                  module.moduleId === selectedModuleId ? 'is-active' : ''
                }`}
                onClick={() => setSelectedModuleId(module.moduleId)}
              >
                <span className="ga-module-name">{module.moduleName}</span>
                <span className="ga-module-count">
                  {moduleGrantedCount(module)}/{module.totalFeatures}
                </span>
              </button>
            ))}
          </aside>

          <div className="ga-feature-panel">
            <header className="ga-feature-panel-header">
              <div className="ga-module-heading">
                <strong>{currentModule?.moduleName || 'Select a module'}</strong>
                <span>
                  {currentModule ? moduleGrantedCount(currentModule) : 0} of{' '}
                  {currentModule?.totalFeatures ?? 0}
                </span>
              </div>
              <label className="ga-select-all">
                <input
                  ref={selectAllRef}
                  type="checkbox"
                  checked={allEligibleSelected}
                  onChange={toggleAllInModule}
                  disabled={!currentModule || moduleEligibleFeatures.length === 0 || saving}
                />
                <span>Select all</span>
              </label>
            </header>

            {visibleFeatures.length === 0 ? (
              <div className="ga-empty ga-feature-empty">No features match this search.</div>
            ) : (
              <div className="ga-feature-grid">
                {visibleFeatures.map((feature) => {
                  const checked = selectedFeatures.has(feature.featureId)
                  const disabled = !feature.active || saving
                  return (
                    <label
                      key={feature.featureId}
                      className={`ga-feature-option ${
                        disabled ? 'is-disabled' : ''
                      } ${checked ? 'is-granted' : ''}`}
                      title={feature.featureName || ''}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        disabled={disabled}
                        onChange={() => toggleFeature(feature)}
                      />
                      <span className="ga-feature-alias">
                        {String(feature.aliasFeatureId || feature.featureName || '').toUpperCase()}
                      </span>
                    </label>
                  )
                })}
              </div>
            )}
          </div>
        </div>
      ) : null}
    </section>
  )
}

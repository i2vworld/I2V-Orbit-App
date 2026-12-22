import { useEffect, useMemo, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import {
  ChevronRight,
  LoaderCircle,
  Package,
  Plus,
  Search,
} from 'lucide-react'
import ErrorState from '../components/ErrorState'
import SupplyRequestModal, { SupplyRequestDetailModal } from '../components/SupplyRequestModal'
import { supplyRequestsApi } from '../api/client'
import { useApiQuery } from '../hooks/useApiQuery'
import { formatDate } from '../utils/format'
import '../styles-supplies.css'

const TABS = [
  { key: 'requests', label: 'Request Supplies' },
  { key: 'inventory', label: 'Inventory' },
]

export default function HrSuppliesPage() {
  const [searchParams] = useSearchParams()
  const location = useLocation()
  const requestedTab = searchParams.get('tab')
  const [activeTab, setActiveTab] = useState(() =>
    requestedTab === 'inventory' ? 'inventory' : 'requests',
  )
  const [search, setSearch] = useState('')
  const [addOpen, setAddOpen] = useState(false)
  const [viewingRequest, setViewingRequest] = useState(null)

  useEffect(() => {
    if (requestedTab === 'inventory' || requestedTab === 'requests') {
      setActiveTab(requestedTab)
    }
  }, [requestedTab, location.key])

  const query = useApiQuery(
    (signal) => supplyRequestsApi.list({}, signal),
    [],
    { enabled: activeTab === 'requests' },
  )

  const requests = query.data || []
  const filteredRequests = useMemo(() => {
    const needle = search.trim().toLowerCase()
    if (!needle) return requests
    return requests.filter((request) =>
      [request.squad, request.suppliesType, request.brand]
        .filter(Boolean)
        .some((value) => String(value).toLowerCase().includes(needle)))
  }, [requests, search])

  const handleCreate = async (payload) => {
    await supplyRequestsApi.create(payload)
    query.reload()
  }

  return (
    <div className="supplies-page">
      <nav className="sub-tabs supplies-tabs" aria-label="HO Supplies sections">
        {TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            className={`sub-tab ${activeTab === tab.key ? 'is-active' : ''}`}
            aria-pressed={activeTab === tab.key}
            onClick={() => setActiveTab(tab.key)}
          >
            {tab.label}
          </button>
        ))}
      </nav>

      {activeTab === 'requests' ? (
        <section className="supplies-card supplies-table-card" aria-labelledby="request-supplies-title">
          <header className="supplies-head">
            <div className="supplies-title-wrap">
              <h1 id="request-supplies-title">Request Supplies</h1>
              <span className="supplies-count">{filteredRequests.length}</span>
            </div>
            <div className="supplies-head-actions">
              <label className="supplies-search">
                <Search size={18} aria-hidden="true" />
                <input
                  type="search"
                  value={search}
                  onChange={(event) => setSearch(event.target.value)}
                  placeholder="Search squad, supplies, brand..."
                  aria-label="Search supply requests"
                />
              </label>
              <button
                type="button"
                className="button button-primary supplies-add-button"
                onClick={() => setAddOpen(true)}
              >
                <Plus size={17} aria-hidden="true" />
                Add Request Supplies
              </button>
            </div>
          </header>

          {query.error ? (
            <ErrorState
              error={query.error}
              onRetry={query.reload}
              title="Unable to load supply requests"
            />
          ) : query.loading && !query.data ? (
            <div className="supplies-loading">
              <LoaderCircle size={19} className="is-spinning" />
              Loading supply requests...
            </div>
          ) : (
            <div className="supplies-table-wrap">
              <table className="supplies-table">
                <thead>
                  <tr>
                    <th className="is-number">#</th>
                    <th>Date</th>
                    <th>Squad</th>
                    <th>Supplies type</th>
                    <th>Brand</th>
                    <th className="is-number">Total qty</th>
                    <th className="is-actions">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredRequests.map((request, index) => (
                    <tr key={request.id}>
                      <td className="is-number">{index + 1}</td>
                      <td>{formatDate(request.requestDate)}</td>
                      <td className="supplies-primary">{request.squad}</td>
                      <td>{request.suppliesType}</td>
                      <td>{request.brand || '—'}</td>
                      <td className="is-number">{request.totalQty} qty</td>
                      <td className="is-actions">
                        <button
                          type="button"
                          className="supplies-row-action"
                          onClick={() => setViewingRequest(request)}
                          aria-label={`View request for ${request.suppliesType}`}
                          title="View request"
                        >
                          <ChevronRight size={17} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {filteredRequests.length === 0 ? (
                <div className="supplies-empty">
                  <Package size={34} aria-hidden="true" />
                  <strong>
                    {search.trim() ? 'No requests match your search' : 'No supplies requests available'}
                  </strong>
                  <span>
                    {search.trim()
                      ? 'Try a different squad, supplies type or brand.'
                      : 'Use Add Request Supplies to create the first request.'}
                  </span>
                </div>
              ) : null}
            </div>
          )}
        </section>
      ) : (
        <section className="supplies-card supplies-inventory-placeholder">
          <Package size={36} aria-hidden="true" />
          <h1>Inventory</h1>
          <p>
            Inventory data is not connected to this workspace yet. Request Supplies
            is ready for new requests.
          </p>
          <button
            type="button"
            className="button button-secondary"
            onClick={() => setActiveTab('requests')}
          >
            Go to Request Supplies
          </button>
        </section>
      )}

      {addOpen ? (
        <SupplyRequestModal
          onClose={() => setAddOpen(false)}
          onSubmit={handleCreate}
        />
      ) : null}

      {viewingRequest ? (
        <SupplyRequestDetailModal
          request={viewingRequest}
          onClose={() => setViewingRequest(null)}
        />
      ) : null}
    </div>
  )
}

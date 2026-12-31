import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import {
  AlignLeft,
  ChevronLeft,
  ChevronRight,
  MapPin,
  Tag,
  Tractor,
  Users,
  X,
  ZoomIn,
  ZoomOut,
  RotateCcw,
} from 'lucide-react'
import { resolveMediaUrl } from '../../api/client'
import {
  formatFeedTime,
  formatFullDate,
  parseActivityDate,
} from '../../data/activities'
import { StarRating } from './ActivityCard'

export default function ActivityDetailModal({
  activity,
  index,
  total,
  onPrev,
  onNext,
  onClose,
  rating,
  onRate,
}) {
  const [scale, setScale] = useState(1)
  const [photoIndex, setPhotoIndex] = useState(0)
  const [imageFailed, setImageFailed] = useState(false)

  const photos = activity.photos || []
  const brands = activity.brands || []
  const crops = activity.crops || []
  const when = parseActivityDate(activity.activityDate)
  const createdAt = parseActivityDate(activity.createdDate) || when
  const officerLabel = activity.officerName || activity.officerId || '—'
  const place = [activity.address, activity.village].filter(Boolean).join(', ')

  useEffect(() => {
    setScale(1)
    setPhotoIndex(0)
    setImageFailed(false)
  }, [activity.id])

  useEffect(() => {
    setImageFailed(false)
  }, [photoIndex])

  useEffect(() => {
    const onKeyDown = (event) => {
      if (event.key === 'Escape') onClose()
      if (event.key === 'ArrowLeft') onPrev()
      if (event.key === 'ArrowRight') onNext()
    }
    window.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [onClose, onPrev, onNext])

  const photo = photos[photoIndex]

  return createPortal(
    <div
      className="modal-backdrop act-detail-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className="act-detail"
        role="dialog"
        aria-modal="true"
        aria-labelledby="act-detail-title"
      >
        <header className="act-detail-header">
          <span className="act-detail-icon"><Tractor size={18} /></span>
          <div className="act-detail-heading">
            <h2 id="act-detail-title">{activity.kind || 'Activity'}</h2>
            <p>
              {when && (
                <>
                  {formatFullDate(when)} <i>·</i> {formatFeedTime(createdAt)}
                  <span className="act-detail-sep" />
                </>
              )}
              <MapPin size={12} />
              {activity.unit && <b>{activity.unit}</b>}
              {activity.unit && activity.squad && <i>›</i>}
              {activity.squad && <span>{activity.squad}</span>}
              {activity.squad && activity.territory && <i>›</i>}
              {activity.territory && <span>{activity.territory}</span>}
            </p>
          </div>

          <div className="act-detail-nav">
            <span className="act-detail-count">
              Activity <b>{index + 1}</b> of {total}
            </span>
            <button
              type="button"
              className="icon-button"
              onClick={onPrev}
              disabled={index === 0}
              aria-label="Previous activity"
            >
              <ChevronLeft size={17} />
            </button>
            <button
              type="button"
              className="icon-button"
              onClick={onNext}
              disabled={index === total - 1}
              aria-label="Next activity"
            >
              <ChevronRight size={17} />
            </button>
            <button
              type="button"
              className="icon-button"
              onClick={onClose}
              aria-label="Close activity"
            >
              <X size={17} />
            </button>
          </div>
        </header>

        <div className="act-detail-body">
          <div className="act-detail-media">
            <div className="act-detail-photo">
              {!photo || imageFailed ? (
                <div className="act-card-fallback is-large" aria-hidden="true">
                  <MapPin size={44} />
                </div>
              ) : (
                <img
                  src={resolveMediaUrl(photo)}
                  alt={activity.kind || 'Activity photo'}
                  style={{ transform: `scale(${scale})` }}
                  onError={() => setImageFailed(true)}
                />
              )}

              {(activity.latitude || activity.longitude || place || when) && (
                <div className="act-detail-gps">
                  {activity.latitude && activity.longitude && (
                    <p className="act-detail-coords">
                      <span className="act-pin-dot" />
                      Lat: {activity.latitude}, Lng: {activity.longitude}
                    </p>
                  )}
                  {place && <p>{place}</p>}
                  {when && (
                    <p>{formatFullDate(when)}, {formatFeedTime(when)}</p>
                  )}
                </div>
              )}

              {photos.length > 1 && (
                <>
                  <button
                    type="button"
                    className="act-photo-nav is-prev"
                    aria-label="Previous photo"
                    onClick={() =>
                      setPhotoIndex((value) =>
                        value === 0 ? photos.length - 1 : value - 1,
                      )
                    }
                  >
                    <ChevronLeft size={16} />
                  </button>
                  <button
                    type="button"
                    className="act-photo-nav is-next"
                    aria-label="Next photo"
                    onClick={() =>
                      setPhotoIndex((value) =>
                        value === photos.length - 1 ? 0 : value + 1,
                      )
                    }
                  >
                    <ChevronRight size={16} />
                  </button>
                  <span className="act-photo-count">
                    {photoIndex + 1}/{photos.length}
                  </span>
                </>
              )}
            </div>

            <div className="act-zoom-controls">
              <button
                type="button"
                aria-label="Reset zoom"
                onClick={() => setScale(1)}
                disabled={scale === 1}
              >
                <RotateCcw size={15} />
              </button>
              <button
                type="button"
                aria-label="Zoom out"
                onClick={() => setScale((value) => Math.max(0.5, Number((value - 0.25).toFixed(2))))}
                disabled={scale <= 0.5}
              >
                <ZoomOut size={15} />
              </button>
              <button
                type="button"
                aria-label="Zoom in"
                onClick={() => setScale((value) => Math.min(3, Number((value + 0.25).toFixed(2))))}
                disabled={scale >= 3}
              >
                <ZoomIn size={15} />
              </button>
            </div>
          </div>

          <div className="act-detail-info">
            <section className="act-detail-section">
              <h3><Tag size={14} /> Brand &amp; crop</h3>
              <div className="act-detail-tags">
                {brands.length === 0 && crops.length === 0 ? (
                  <span className="act-detail-none">
                    Not captured for this activity
                  </span>
                ) : (
                  <>
                    {brands.map((brand) => (
                      <span key={brand} className="act-badge is-brand">{brand}</span>
                    ))}
                    {crops.map((crop) => (
                      <span key={crop} className="act-badge is-crop">{crop}</span>
                    ))}
                  </>
                )}
              </div>
            </section>

            <section className="act-detail-section">
              <h3><Users size={14} /> Attendance &amp; place</h3>
              <div className="act-detail-stat">
                <span className="act-detail-stat-icon"><Users size={16} /></span>
                <div>
                  <span className="act-detail-stat-label">Growers</span>
                  <strong>{activity.growers > 0 ? activity.growers : '—'}</strong>
                </div>
              </div>
              <div className="act-detail-stat is-geo">
                <span className="act-detail-stat-icon"><MapPin size={16} /></span>
                <div>
                  <span className="act-detail-stat-label">Location</span>
                  <strong>
                    {[activity.unit, activity.squad, activity.territory]
                      .filter(Boolean)
                      .join(' › ') || '—'}
                  </strong>
                  {activity.fot && <em>{activity.fot}</em>}
                </div>
              </div>
            </section>

            <section className="act-detail-section">
              <h3><AlignLeft size={14} /> Remarks</h3>
              <div className="act-detail-remarks">
                {activity.remarks || '—'}
              </div>
            </section>
          </div>
        </div>

        <footer className="act-detail-footer">
          <StarRating value={rating} onRate={onRate} caption="Rate this activity" />
          <span className="act-detail-logged">
            <span className="act-avatar is-lg">
              {officerLabel.slice(0, 2).toUpperCase()}
            </span>
            <span>
              <strong>{officerLabel}</strong>
              <em>Logged by</em>
            </span>
          </span>
        </footer>
      </section>
    </div>,
    document.body,
  )
}

import { useState } from 'react'
import {
  AlignLeft,
  Bike,
  MapPin,
  Megaphone,
  Star,
  Store,
  Tractor,
  Users,
} from 'lucide-react'
import { resolveMediaUrl } from '../../api/client'
import {
  formatFeedDate,
  formatFeedTime,
  parseActivityDate,
} from '../../data/activities'

function kindIcon(kind) {
  const value = String(kind || '').toLowerCase()
  if (value.includes('retailer') || value.includes('dealer')) return Store
  if (value.includes('training') || value.includes('review')) return Megaphone
  if (value.includes('advertising')) return Bike
  return Tractor
}

export function StarRating({ value, onRate, compact = false, caption }) {
  const [hovered, setHovered] = useState(0)
  const shown = hovered || value
  return (
    <div className={`act-stars ${compact ? 'is-compact' : ''}`}>
      {[1, 2, 3, 4, 5].map((star) => (
        <button
          key={star}
          type="button"
          className={star <= shown ? 'is-filled' : ''}
          aria-label={`Rate ${star} star${star > 1 ? 's' : ''}`}
          onMouseEnter={() => setHovered(star)}
          onMouseLeave={() => setHovered(0)}
          onClick={(event) => {
            event.stopPropagation()
            onRate(star === value ? 0 : star)
          }}
        >
          <Star size={compact ? 15 : 17} fill={star <= shown ? 'currentColor' : 'none'} />
        </button>
      ))}
      {caption && <span className="act-stars-caption">{caption}</span>}
    </div>
  )
}

export default function ActivityCard({ activity, onOpen, rating, onRate }) {
  const [imageFailed, setImageFailed] = useState(false)
  const Icon = kindIcon(activity.kind)
  const photo = activity.photos && activity.photos.length > 0 ? activity.photos[0] : null
  const photoSrc = resolveMediaUrl(photo)
  const brands = activity.brands || []
  const crops = activity.crops || []
  const when = parseActivityDate(activity.activityDate)
  const createdAt = parseActivityDate(activity.createdDate) || when
  const officerLabel = activity.officerName || activity.officerId || '—'

  return (
    <article
      className="act-card"
      role="button"
      tabIndex={0}
      onClick={() => onOpen(activity.id)}
      onKeyDown={(event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault()
          onOpen(activity.id)
        }
      }}
    >
      <div className="act-card-media">
        {!photo || imageFailed ? (
          <div className="act-card-fallback" aria-hidden="true">
            <Tractor size={44} />
          </div>
        ) : (
          <img
            src={photoSrc}
            alt={activity.kind || 'Activity photo'}
            loading="lazy"
            onError={() => setImageFailed(true)}
          />
        )}

        {(brands.length > 0 || crops.length > 0) && (
          <div className="act-card-badges">
            {brands.map((brand) => (
              <span key={brand} className="act-badge is-brand">{brand}</span>
            ))}
            {crops.map((crop) => (
              <span key={crop} className="act-badge is-crop">{crop}</span>
            ))}
          </div>
        )}

        {activity.photos.length > 1 && (
          <span className="act-card-more">+{activity.photos.length - 1}</span>
        )}
      </div>

      <div className="act-card-body">
        <div className="act-card-title">
          <span className="act-card-icon"><Icon size={17} /></span>
          <h3>{activity.kind || 'Activity'}</h3>
        </div>

        {(activity.unit || activity.squad || activity.territory) && (
          <p className="act-card-location">
            <MapPin size={13} />
            {activity.unit && <span>{activity.unit}</span>}
            {activity.unit && activity.squad && <b>›</b>}
            {activity.squad && <span>{activity.squad}</span>}
            {activity.squad && activity.territory && <b>›</b>}
            {activity.territory && <span>{activity.territory}</span>}
          </p>
        )}

        <div className="act-card-chips">
          {when && (
            <span className="act-chip">
              {formatFeedDate(when)} <i>·</i> {formatFeedTime(createdAt)}
            </span>
          )}
          {activity.growers > 0 && (
            <span className="act-chip">
              <Users size={13} /> {activity.growers} growers
            </span>
          )}
        </div>

        {activity.remarks && (
          <p className="act-card-remarks">
            <AlignLeft size={13} />
            {activity.remarks}
          </p>
        )}
      </div>

      <footer className="act-card-footer">
        <StarRating
          value={rating}
          onRate={onRate}
          compact
          caption={rating > 0 ? `${rating}.0/5` : 'Rate this'}
        />
        <span className="act-card-author">
          <span className="act-avatar">
            {officerLabel.slice(0, 2).toUpperCase()}
          </span>
          <span className="act-author-copy">
            <strong>{officerLabel}</strong>
            {activity.officerName && activity.officerId && (
              <em>({activity.officerId})</em>
            )}
          </span>
        </span>
      </footer>
    </article>
  )
}

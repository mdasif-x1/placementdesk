import { useId } from 'react';
import './BrandLogo.css';

/**
 * PlacementDesk Unified Brand Emblem Mark
 * Combines Academic Mortarboard Diamond + Foundation Pillar + Ascending Placement Steps
 */
export function BrandEmblemMark({ className = '' }) {
  const uid = useId().replace(/:/g, '');
  const bgId = `pdLogoBg-${uid}`;
  const capId = `pdCapGrad-${uid}`;

  return (
    <svg
      viewBox="0 0 32 32"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={`brand-logo__svg ${className}`}
      aria-hidden="true"
    >
      <defs>
        <linearGradient id={bgId} x1="2" y1="2" x2="30" y2="30" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#350A20" />
          <stop offset="55%" stopColor="#590D2B" />
          <stop offset="100%" stopColor="#812C4B" />
        </linearGradient>
        <linearGradient id={capId} x1="16" y1="5.8" x2="16" y2="16.2" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#ffffff" />
          <stop offset="100%" stopColor="#fcedf2" />
        </linearGradient>
      </defs>

      {/* Squircle Container */}
      <rect x="2" y="2" width="28" height="28" rx="7" fill={`url(#${bgId})`} />
      <rect x="2.5" y="2.5" width="27" height="27" rx="6.5" stroke="rgba(255, 255, 255, 0.2)" strokeWidth="1" />

      {/* Academic Mortarboard Diamond */}
      <path d="M16 5.8 L26.2 11 L16 16.2 L5.8 11 Z" fill={`url(#${capId})`} />

      {/* Cap Under-Rim Ribbon Accent */}
      <path
        d="M10 13.2 L16 16.5 L22 13.2"
        stroke="rgba(255, 255, 255, 0.75)"
        strokeWidth="1.2"
        strokeLinecap="round"
        fill="none"
      />

      {/* Grounding Foundation Pillar (Collegiate Anchor / Desk) */}
      <rect x="7" y="14.5" width="3.5" height="11.5" rx="1.5" fill="#ffffff" />

      {/* Ascending Career Progression Steps (Placement Milestone Surge) */}
      <rect x="12" y="20.5" width="3" height="5.5" rx="1" fill="#ffffff" />
      <rect x="16.5" y="17.5" width="3" height="8.5" rx="1" fill="#ffffff" />
      <rect x="21" y="13.5" width="3.5" height="12.5" rx="1.5" fill="#ffffff" />

      {/* Cap Tassel with Prestige Pearl */}
      <path d="M6 11.5 V18" stroke="#e8a2b6" strokeWidth="1.3" strokeLinecap="round" />
      <circle cx="6" cy="18.5" r="1" fill="#ffffff" />
    </svg>
  );
}

/**
 * BrandLogo — PlacementDesk Main Brand Component
 * @param {'full' | 'icon' | 'compact'} variant - 'full' (with roleTag), 'compact' (wordmark only), 'icon' (badge only)
 * @param {'xs' | 'sm' | 'md' | 'lg' | 'xl'} size - size scale
 * @param {string} roleTag - optional subtitle/context label (e.g., 'TPO Workspace', 'Student Portal')
 * @param {string} className - extra CSS classes
 * @param {string} ariaLabel - accessible description (defaults to 'PlacementDesk')
 */
export default function BrandLogo({
  variant = 'full',
  size = 'md',
  roleTag,
  className = '',
  ariaLabel = 'PlacementDesk',
  ...rest
}) {
  const isIconOnly = variant === 'icon';

  return (
    <div
      className={`brand-logo brand-logo--${size} brand-logo--${variant} ${className}`.trim()}
      role="img"
      aria-label={roleTag ? `${ariaLabel} — ${roleTag}` : ariaLabel}
      {...rest}
    >
      <div className="brand-logo__badge" aria-hidden="true">
        <BrandEmblemMark />
      </div>

      {!isIconOnly && (
        <div className="brand-logo__info">
          <span className="brand-logo__title">
            <span className="brand-logo__title-main">Placement</span>
            <span className="brand-logo__title-accent">Desk</span>
          </span>
          {roleTag && <span className="brand-logo__tag">{roleTag}</span>}
        </div>
      )}
    </div>
  );
}

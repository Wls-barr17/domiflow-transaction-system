import { useState } from 'react';

export default function SmartImage({ src, alt, className = '', fallback = '🍽️', ...props }) {
  const [failed, setFailed] = useState(false);
  // Only HTTPS images (the API enforces the same rule); blocks javascript:/data: tricks and mixed content.
  const safe = typeof src === 'string' && /^https:\/\//i.test(src);
  if (!safe || failed) return <span className={`grid place-items-center bg-gradient-to-br from-brand-50 to-amber-100 ${className}`} role="img" aria-label={alt}>{fallback}</span>;
  return <img src={src} alt={alt} loading="lazy" decoding="async" referrerPolicy="no-referrer" className={className} onError={() => setFailed(true)} {...props} />;
}

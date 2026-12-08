import { THEMES } from './themes.generated.js';

export { THEMES };
export const THEME_STORAGE_KEY = 'domiflow.theme';
export const SYSTEM = 'system';
export const DEFAULT_LIGHT = 'coral';
export const DEFAULT_DARK = 'noche';

const isKnown = (id) => id === SYSTEM || THEMES.some((t) => t.id === id);

export function readPreference() {
  try {
    const stored = localStorage.getItem(THEME_STORAGE_KEY);
    return isKnown(stored) ? stored : SYSTEM;
  } catch {
    return SYSTEM;
  }
}

export function savePreference(id) {
  try { localStorage.setItem(THEME_STORAGE_KEY, id); } catch { /* private mode: keep in memory only */ }
}

export const prefersDark = () => typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches;

export function resolveTheme(preference) {
  if (preference !== SYSTEM && isKnown(preference)) return preference;
  return prefersDark() ? DEFAULT_DARK : DEFAULT_LIGHT;
}

export function applyTheme(themeId) {
  const theme = THEMES.find((t) => t.id === themeId) || THEMES[0];
  const root = document.documentElement;
  root.dataset.theme = theme.id;
  root.dataset.mode = theme.dark ? 'dark' : 'light';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme.swatch[0]);
  return theme;
}

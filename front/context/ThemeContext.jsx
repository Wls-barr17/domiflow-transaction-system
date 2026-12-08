import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { SYSTEM, THEMES, applyTheme, readPreference, resolveTheme, savePreference } from '../lib/theme';

const Ctx = createContext(null);
export const useTheme = () => useContext(Ctx);

export function ThemeProvider({ children }) {
  const [preference, setPreference] = useState(readPreference);
  const [systemTick, setSystemTick] = useState(0);

  // Follow the OS setting live while the preference is "system".
  useEffect(() => {
    const media = window.matchMedia?.('(prefers-color-scheme: dark)');
    if (!media) return undefined;
    const onChange = () => setSystemTick((n) => n + 1);
    media.addEventListener('change', onChange);
    return () => media.removeEventListener('change', onChange);
  }, []);

  // Keep several open tabs in sync.
  useEffect(() => {
    const onStorage = () => setPreference(readPreference());
    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, []);

  const resolved = useMemo(() => resolveTheme(preference), [preference, systemTick]);
  useEffect(() => { applyTheme(resolved); }, [resolved]);

  const setTheme = useCallback((id) => { savePreference(id); setPreference(id); }, []);
  const value = useMemo(() => ({
    preference, theme: THEMES.find((t) => t.id === resolved), themes: THEMES, setTheme, isSystem: preference === SYSTEM,
  }), [preference, resolved, setTheme]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

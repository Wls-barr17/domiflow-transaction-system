import { useEffect, useId, useRef, useState } from 'react';
import { Check, Monitor, Palette } from 'lucide-react';
import { useTheme } from '../../context/ThemeContext';
import { SYSTEM } from '../../lib/theme';

function Swatch({ colors, className = '' }) {
  return (
    <span className={`flex h-8 w-12 shrink-0 overflow-hidden rounded-lg border border-slate-200 ${className}`} aria-hidden="true">
      {colors.map((c) => <span key={c} className="flex-1" style={{ background: c }} />)}
    </span>
  );
}

/** List of selectable themes. Used inside the header popover and the profile page. */
export function ThemeOptions({ onPick, layout = 'list' }) {
  const { preference, themes, setTheme } = useTheme();
  const options = [{ id: SYSTEM, name: 'Sistema', description: 'Sigue el modo claro/oscuro del dispositivo', system: true }, ...themes];
  const pick = (id) => { setTheme(id); onPick?.(id); };
  return (
    <div role="radiogroup" aria-label="Tema de la interfaz" className={layout === 'grid' ? 'grid gap-3 sm:grid-cols-2 lg:grid-cols-3' : 'flex flex-col gap-1'}>
      {options.map((option) => {
        const active = preference === option.id;
        return (
          <button key={option.id} type="button" role="radio" aria-checked={active} onClick={() => pick(option.id)} data-testid={`theme-${option.id}`}
            className={`flex items-center gap-3 rounded-xl border px-3 py-2.5 text-left transition ${active ? 'border-brand-500 bg-brand-50' : 'border-transparent hover:bg-slate-100'} ${layout === 'grid' ? 'border-slate-200' : ''}`}>
            {option.system
              ? <span className="grid h-8 w-12 shrink-0 place-items-center rounded-lg border border-slate-200 bg-slate-100 text-slate-700" aria-hidden="true"><Monitor className="h-4 w-4" /></span>
              : <Swatch colors={option.swatch} />}
            <span className="min-w-0 flex-1">
              <span className="block text-sm font-bold text-slate-900">{option.name}{option.dark ? ' · oscuro' : ''}</span>
              <span className="block truncate text-xs text-slate-600">{option.description}</span>
            </span>
            {active && <Check className="h-4 w-4 shrink-0 text-brand-700" aria-hidden="true" />}
          </button>
        );
      })}
    </div>
  );
}

/** Header button + popover. Closes on outside click and Escape. */
/** Pass a positioning class (e.g. "absolute right-4 top-4") to override the default `relative`. */
export default function ThemeSwitcher({ className = '' }) {
  const [open, setOpen] = useState(false);
  const { theme } = useTheme();
  const ref = useRef(null);
  const panelId = useId();

  useEffect(() => {
    if (!open) return undefined;
    const onDown = (e) => { if (!ref.current?.contains(e.target)) setOpen(false); };
    const onKey = (e) => { if (e.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', onDown);
    document.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onDown); document.removeEventListener('keydown', onKey); };
  }, [open]);

  return (
    <div ref={ref} className={className || 'relative'}>
      <button type="button" onClick={() => setOpen((v) => !v)} aria-expanded={open} aria-controls={panelId}
        aria-label={`Cambiar tema, actual: ${theme?.name}`} data-testid="theme-switcher"
        className="rounded-full p-2.5 text-slate-800 hover:bg-slate-100">
        <Palette className="h-5 w-5" aria-hidden="true" />
      </button>
      {open && (
        <div id={panelId} className="absolute right-0 top-full z-50 mt-2 w-80 max-w-[calc(100vw-2rem)] rounded-2xl border border-slate-200 bg-white p-2 shadow-xl">
          <p className="px-3 pb-2 pt-1 text-xs font-bold uppercase tracking-wider text-slate-500">Apariencia</p>
          <ThemeOptions onPick={() => setOpen(false)} />
        </div>
      )}
    </div>
  );
}

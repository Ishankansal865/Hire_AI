import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import Icon from '../components/Icon.jsx';

const UiContext = createContext(null);
const THEME_KEY = 'hireai.theme';

function readTheme() {
  try { return localStorage.getItem(THEME_KEY) || 'system'; } catch { return 'system'; }
}

function applyTheme(theme) {
  const root = document.documentElement;
  if (theme === 'system') root.removeAttribute('data-theme');
  else root.setAttribute('data-theme', theme);
}

const systemDark = () => window.matchMedia?.('(prefers-color-scheme: dark)').matches;

/**
 * App-wide UI services: toasts, confirm dialogs, theme and the Ctrl+K command palette.
 *   const { toast, confirm, theme, toggleTheme, openPalette } = useUi();
 *   toast.success('Saved');  if (await confirm({ title: 'Reject?', danger: true })) …
 */
export function UiProvider({ children }) {
  // ---------- toasts ----------
  const [toasts, setToasts] = useState([]);
  const idRef = useRef(0);
  const dismiss = useCallback(id => setToasts(t => t.filter(x => x.id !== id)), []);
  const push = useCallback((kind, title, message) => {
    const id = ++idRef.current;
    setToasts(t => [...t.slice(-3), { id, kind, title, message }]);
    setTimeout(() => dismiss(id), kind === 'error' ? 6500 : 4200);
  }, [dismiss]);
  const toastRef = useRef(null);
  if (!toastRef.current) toastRef.current = {};
  toastRef.current.success = (t, m) => push('success', t, m);
  toastRef.current.error = (t, m) => push('error', t, m);
  toastRef.current.info = (t, m) => push('info', t, m);

  // ---------- confirm dialog ----------
  const [dialog, setDialog] = useState(null);
  const confirm = useCallback(opts => new Promise(resolve => setDialog({ ...opts, resolve })), []);
  const closeDialog = useCallback(answer => {
    setDialog(d => { d?.resolve(answer); return null; });
  }, []);
  useEffect(() => {
    if (!dialog) return;
    const onKey = e => { if (e.key === 'Escape') closeDialog(false); if (e.key === 'Enter') closeDialog(true); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [dialog, closeDialog]);

  // ---------- theme ----------
  const [theme, setTheme] = useState(readTheme);
  useEffect(() => {
    applyTheme(theme);
    try { localStorage.setItem(THEME_KEY, theme); } catch { /* ignore */ }
  }, [theme]);
  const isDark = theme === 'dark' || (theme === 'system' && systemDark());
  const toggleTheme = useCallback(() => setTheme(isDark ? 'light' : 'dark'), [isDark]);

  // ---------- command palette ----------
  const [paletteOpen, setPaletteOpen] = useState(false);
  useEffect(() => {
    const onKey = e => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); setPaletteOpen(o => !o); }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  const value = {
    toast: toastRef.current, confirm, theme, isDark, toggleTheme,
    paletteOpen, openPalette: () => setPaletteOpen(true), closePalette: () => setPaletteOpen(false),
  };

  return (
    <UiContext.Provider value={value}>
      {children}

      <div className="toasts" aria-live="polite">
        {toasts.map(t => (
          <div key={t.id} className={`toast toast-${t.kind}`} role="status">
            <span className="toast-icon"><Icon name={t.kind === 'error' ? 'x' : t.kind === 'success' ? 'check' : 'sparkles'} size={16} /></span>
            <div className="toast-body">
              <strong>{t.title}</strong>
              {t.message && <span>{t.message}</span>}
            </div>
            <button className="toast-close" aria-label="Dismiss" onClick={() => dismiss(t.id)}><Icon name="x" size={14} /></button>
          </div>
        ))}
      </div>

      {dialog && (
        <div className="modal-backdrop" onMouseDown={() => closeDialog(false)}>
          <div className="modal" role="alertdialog" aria-modal="true" aria-labelledby="dlg-title" onMouseDown={e => e.stopPropagation()}>
            <span className={`modal-icon ${dialog.danger ? 'modal-icon-danger' : ''}`}><Icon name={dialog.icon ?? (dialog.danger ? 'x' : 'sparkles')} size={22} /></span>
            <h2 id="dlg-title">{dialog.title}</h2>
            {dialog.message && <p className="muted">{dialog.message}</p>}
            <div className="modal-actions">
              <button className="btn" onClick={() => closeDialog(false)}>{dialog.cancelLabel ?? 'Cancel'}</button>
              <button className={`btn ${dialog.danger ? 'btn-danger-solid' : 'btn-primary'}`} autoFocus onClick={() => closeDialog(true)}>
                {dialog.confirmLabel ?? 'Confirm'}
              </button>
            </div>
          </div>
        </div>
      )}
    </UiContext.Provider>
  );
}

export function useUi() {
  return useContext(UiContext);
}

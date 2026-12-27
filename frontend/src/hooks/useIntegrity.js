import { useCallback, useEffect, useRef } from 'react';

const fresh = () => ({ pasteCount: 0, pastedChars: 0, leaveCount: 0, awayMs: 0, voiceUsed: false, hiddenAt: null });

/**
 * Notes how the current interview answer is given: pasted text, leaving the page, voice use.
 * Only counts and durations are kept, never what was pasted or which page was opened.
 * The candidate is told about this on the interview page.
 *
 * Counts are kept in sessionStorage so that reloading the page does not clear them.
 */
export function useIntegrity(interviewId, questionNumber) {
  const data = useRef(fresh());
  const cut = useRef('');
  const key = questionNumber ? `hireai.integrity.${interviewId}.${questionNumber}` : null;
  const keyRef = useRef(key);
  keyRef.current = key;

  const save = useCallback(() => {
    if (!keyRef.current) return;
    try { sessionStorage.setItem(keyRef.current, JSON.stringify(data.current)); } catch { /* storage unavailable */ }
  }, []);

  useEffect(() => {
    if (!key) return;
    try { data.current = { ...fresh(), ...JSON.parse(sessionStorage.getItem(key)) }; } catch { data.current = fresh(); }

    const update = () => {
      const d = data.current;
      if (document.hidden && !d.hiddenAt) {
        d.leaveCount += 1;
        d.hiddenAt = Date.now();
      } else if (!document.hidden && d.hiddenAt) {
        d.awayMs += Math.max(0, Date.now() - d.hiddenAt);
        d.hiddenAt = null;
      }
      save();
    };
    update(); // the page may have been reloaded after being left
    document.addEventListener('visibilitychange', update);
    return () => document.removeEventListener('visibilitychange', update);
  }, [key, save]);

  const added = useCallback((text, current) => {
    // Moving their own words around is ordinary editing.
    if (!text || current.includes(text.trim()) || text === cut.current) return;
    data.current.pasteCount += 1;
    data.current.pastedChars += text.length;
    save();
  }, [save]);

  /** Spread onto the answer <textarea>. */
  const inputProps = {
    onPaste: e => added(e.clipboardData.getData('text'), e.currentTarget.value),
    onDrop: e => added(e.dataTransfer.getData('text'), e.currentTarget.value),
    onCut: e => { const t = e.currentTarget; cut.current = t.value.slice(t.selectionStart, t.selectionEnd); },
  };

  const markVoice = useCallback(() => {
    data.current.voiceUsed = true;
    save();
  }, [save]);

  /** The values sent to the backend with the answer. */
  const snapshot = useCallback(() => {
    const { pasteCount, pastedChars, leaveCount, awayMs, voiceUsed } = data.current;
    return { pasteCount, pastedChars, leaveCount, awaySeconds: Math.round(awayMs / 1000), voiceUsed };
  }, []);

  return { inputProps, markVoice, snapshot };
}

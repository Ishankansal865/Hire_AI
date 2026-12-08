import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Loads data with `fn` and re-runs it every `interval` ms while `shouldPoll(data)` is true.
 * Returns { data, error, loading, reload, setData }.
 */
export function useLoad(fn, deps = [], { interval = 0, shouldPoll } = {}) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const fnRef = useRef(fn);
  fnRef.current = fn;

  const reload = useCallback(async (silent = false) => {
    if (!silent) setLoading(true);
    try {
      const d = await fnRef.current();
      setData(d);
      setError(null);
      return d;
    } catch (e) {
      setError(e);
    } finally {
      if (!silent) setLoading(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  useEffect(() => { reload(); }, [reload]);

  const poll = interval > 0 && data != null && (shouldPoll ? shouldPoll(data) : true);
  useEffect(() => {
    if (!poll) return;
    const t = setInterval(() => reload(true), interval);
    return () => clearInterval(t);
  }, [poll, interval, reload]);

  return { data, error, loading, reload, setData };
}

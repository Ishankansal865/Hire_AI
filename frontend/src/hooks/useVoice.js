import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Voice support for the AI interview, using the browser's built-in Web Speech API.
 * No audio is sent to the HireAI backend: it only ever receives the text the candidate submits.
 *
 *   useSpeaker()    reads questions aloud
 *   useDictation()  turns speech into text
 */

const synth = typeof window !== 'undefined' ? window.speechSynthesis : undefined;
const Recognition = typeof window !== 'undefined'
  ? window.SpeechRecognition ?? window.webkitSpeechRecognition : undefined;
const isAndroid = typeof navigator !== 'undefined' && /android/i.test(navigator.userAgent);

export const VOICE_LANGUAGES = [
  { value: 'en-IN', label: 'English (India)' },
  { value: 'en-US', label: 'English (US)' },
  { value: 'en-GB', label: 'English (UK)' },
];

function pickVoice(lang) {
  const norm = v => v.lang.replace('_', '-');
  const voices = synth.getVoices();
  return voices.find(v => norm(v) === lang) ?? voices.find(v => norm(v).startsWith('en'));
}

/** Chrome can cut off long utterances, so read one sentence at a time. */
const sentences = text => text.match(/[^.!?]+[.!?]*\s*/g)?.map(s => s.trim()).filter(Boolean) ?? [];

export function useSpeaker() {
  const [speaking, setSpeaking] = useState(false);
  const run = useRef(0); // identifies the current reading, so events from a cancelled one are ignored

  const stop = useCallback(() => {
    run.current++;
    synth?.cancel();
    setSpeaking(false);
  }, []);

  const speak = useCallback((text, lang) => {
    if (!synth) return;
    stop();
    const parts = sentences(text);
    if (!parts.length) return;
    const id = run.current;
    const voice = pickVoice(lang);
    const done = () => { if (run.current === id) setSpeaking(false); };
    parts.forEach((part, i) => {
      const u = new SpeechSynthesisUtterance(part);
      u.lang = voice?.lang ?? lang;
      if (voice) u.voice = voice;
      u.onstart = () => { if (run.current === id) setSpeaking(true); };
      u.onerror = done;
      if (i === parts.length - 1) u.onend = done;
      synth.speak(u);
    });
  }, [stop]);

  useEffect(() => {
    synth?.getVoices(); // starts loading the voice list, which some browsers do in the background
    return () => { run.current++; synth?.cancel(); };
  }, []);

  return { supported: !!synth, speaking, speak, stop };
}

const ERRORS = {
  'not-allowed': 'Microphone access is blocked. Allow it in your browser settings, or type your answer.',
  'service-not-allowed': 'Voice typing is turned off in this browser. Please type your answer.',
  'audio-capture': 'No microphone was found. Connect one, or type your answer.',
  network: 'Voice typing could not reach the speech service. Check your connection, or type your answer.',
  'language-not-supported': 'This accent is not supported by your browser. Choose another one, or type your answer.',
};

/** `onText` receives each finished phrase. `interim` is the phrase still being recognised. */
export function useDictation({ lang, onText }) {
  const [listening, setListening] = useState(false);
  const [interim, setInterim] = useState('');
  const [error, setError] = useState(null);
  const session = useRef(null);
  const onTextRef = useRef(onText);
  onTextRef.current = onText;

  /** Stop at once and drop anything not yet delivered. */
  const cancel = useCallback(() => {
    const s = session.current;
    session.current = null;
    if (s) { s.wanted = false; s.rec?.abort(); }
    setListening(false);
    setInterim('');
  }, []);

  /** Stop listening but keep the last words, which arrive just after the microphone closes. */
  const stop = useCallback(() => {
    const s = session.current;
    if (!s) return;
    s.wanted = false;
    setListening(false);
    s.rec.stop();
  }, []);

  const start = useCallback(() => {
    if (!Recognition) return;
    cancel();
    setError(null);
    const s = { wanted: true, rec: null, pending: '' };
    session.current = s;
    const active = () => session.current === s;

    const listen = () => {
      const rec = new Recognition();
      s.rec = rec;
      rec.lang = lang;
      rec.interimResults = true;
      rec.continuous = !isAndroid; // Android repeats earlier phrases in continuous mode
      rec.onresult = ev => {
        if (!active()) return;
        let pending = '';
        for (let i = ev.resultIndex; i < ev.results.length; i++) {
          const text = ev.results[i][0].transcript;
          if (ev.results[i].isFinal) onTextRef.current(text.trim());
          else pending += text;
        }
        s.pending = pending.trim();
        setInterim(s.pending);
      };
      rec.onerror = ev => {
        if (!active() || ev.error === 'no-speech') return; // a pause: onend resumes listening
        s.wanted = false;
        if (ev.error !== 'aborted') setError(ERRORS[ev.error] ?? 'Voice typing stopped. Try again, or type your answer.');
      };
      rec.onend = () => {
        if (!active()) return;
        if (s.pending) { onTextRef.current(s.pending); s.pending = ''; }
        setInterim('');
        // Browsers stop after a silence; carry on until the candidate presses stop.
        if (s.wanted) {
          setTimeout(() => { if (active() && s.wanted) listen(); else if (active()) finish(); }, 250);
        } else finish();
      };
      try { rec.start(); } catch { s.wanted = false; finish(); setError('Voice typing could not start. Please type your answer.'); }
    };
    const finish = () => { session.current = null; setListening(false); };

    setListening(true);
    listen();
  }, [lang, cancel]);

  useEffect(() => () => {
    const s = session.current;
    session.current = null;
    if (s) { s.wanted = false; s.rec?.abort(); }
  }, []);

  return { supported: !!Recognition, listening, interim, error, start, stop, cancel };
}

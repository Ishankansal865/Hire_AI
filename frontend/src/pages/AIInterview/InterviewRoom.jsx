import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { interviewsApi } from '../../api/index.js';
import { interviewSocketUrl } from '../../api/client.js';
import { humanize } from '../../utils/format.js';
import { ErrorBox, PageHeader, Spinner } from '../../components/ui.jsx';
import Icon from '../../components/Icon.jsx';
import { useIntegrity } from '../../hooks/useIntegrity.js';
import { useDictation, useSpeaker, VOICE_LANGUAGES } from '../../hooks/useVoice.js';
import { useUi } from '../../context/UiContext.jsx';

const MAX_ANSWER = 10000;
const joinText = (a, b) => (!b ? a : !a || /\s$/.test(a) ? a + b : `${a} ${b}`).slice(0, MAX_ANSWER);

// Voice preferences are remembered in this browser only.
function readPref(key, fallback) {
  try { return localStorage.getItem(`hireai.voice.${key}`) ?? fallback; } catch { return fallback; }
}
function savePref(key, value) {
  try { localStorage.setItem(`hireai.voice.${key}`, value); } catch { /* storage unavailable */ }
}

/**
 * Real-time AI interview. Uses the WebSocket at /ws/interview and falls back to
 * the REST endpoints if the socket can't connect. Questions can be read aloud and answers
 * spoken where the browser supports it; typing always works.
 */
export default function InterviewRoom() {
  const { toast, confirm } = useUi();
  const toastRef = useRef(toast);
  const { id } = useParams();
  const [phase, setPhase] = useState('connecting'); // connecting | ready | live | completed
  const [state, setState] = useState(null);
  const [messages, setMessages] = useState([]);     // { from: 'ai'|'me', text, category, n }
  const [thinking, setThinking] = useState(false);
  const [answer, setAnswer] = useState('');
  const [error, setError] = useState(null);
  const [mode, setMode] = useState('ws');
  const wsRef = useRef(null);
  const lastQ = useRef(0);
  const bottomRef = useRef(null);

  const [readAloud, setReadAloud] = useState(() => readPref('readAloud', 'on') === 'on');
  const [lang, setLang] = useState(() => {
    const saved = readPref('lang', navigator.language);
    return VOICE_LANGUAGES.some(l => l.value === saved) ? saved : 'en-IN';
  });
  const speaker = useSpeaker();
  const { speak, stop: stopSpeaking } = speaker;
  const integrity = useIntegrity(id, phase === 'live' ? state?.questionNumber : null);
  const dictation = useDictation({
    lang,
    onText: text => { integrity.markVoice(); setAnswer(a => joinText(a, text)); },
  });
  const { cancel: cancelDictation } = dictation;
  const spokenQ = useRef(0);

  const handleState = useCallback(s => {
    setState(s);
    setThinking(false);
    if (s.completed) {
      setPhase(p => { if (p === 'live') toastRef.current?.success('Interview complete 🎉', 'Your answers are being evaluated now.'); return 'completed'; });
      return;
    }
    if (!s.currentQuestion) { setPhase('ready'); return; }
    setPhase('live');
    if (s.questionNumber !== lastQ.current) {
      lastQ.current = s.questionNumber;
      setMessages(m => [...m, { from: 'ai', text: s.currentQuestion, category: s.category, n: s.questionNumber }]);
    }
  }, []);

  // REST fallback: load current state
  const loadRest = useCallback(async () => {
    try { handleState(await interviewsApi.state(id)); }
    catch (e) { setError(e); setPhase('error'); }
  }, [id, handleState]);

  useEffect(() => {
    let opened = false;
    let closedByUs = false;
    const ws = new WebSocket(interviewSocketUrl(id));
    wsRef.current = ws;

    ws.onopen = () => { opened = true; };
    ws.onmessage = ev => {
      let msg;
      try { msg = JSON.parse(ev.data); } catch { return; }
      switch (msg.type) {
        case 'THINKING': setThinking(true); setError(null); break;
        case 'READY':
        case 'QUESTION':
        case 'COMPLETED': handleState(msg.state); break;
        case 'ERROR': setThinking(false); setError(new Error(msg.message)); break;
        default: break;
      }
    };
    ws.onerror = () => {
      if (!opened && !closedByUs) { setMode('rest'); loadRest(); }
    };
    ws.onclose = ev => {
      if (closedByUs) return;
      if (opened && ev.code !== 1000) {
        // Dropped mid-interview: continue over REST (the server keeps our place)
        setMode('rest');
        loadRest();
      }
    };
    return () => { closedByUs = true; ws.close(); };
  }, [id, handleState, loadRest]);

  useEffect(() => { bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' }); }, [messages, thinking]);

  // Read each new question aloud once.
  const question = phase === 'live' ? messages.findLast(m => m.from === 'ai') : null;
  useEffect(() => {
    if (!question || spokenQ.current === question.n) return;
    spokenQ.current = question.n;
    if (readAloud) speak(question.text, lang);
  }, [question, readAloud, lang, speak]);

  // Close the microphone and stop talking when the interview ends.
  useEffect(() => {
    if (phase === 'completed') { stopSpeaking(); cancelDictation(); }
  }, [phase, stopSpeaking, cancelDictation]);

  function toggleReadAloud(e) {
    setReadAloud(e.target.checked);
    savePref('readAloud', e.target.checked ? 'on' : 'off');
    if (!e.target.checked) stopSpeaking();
  }

  function changeLang(e) {
    setLang(e.target.value);
    savePref('lang', e.target.value);
  }

  function toggleMic() {
    if (dictation.listening) { dictation.stop(); return; }
    stopSpeaking(); // otherwise the microphone would pick up the question
    dictation.start();
  }

  const send = useCallback(async (type, content, signals) => {
    setError(null);
    const ws = wsRef.current;
    if (mode === 'ws' && ws?.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify(content == null ? { type } : { type, content, signals }));
      return true;
    }
    setThinking(true);
    try {
      const s = type === 'START' ? await interviewsApi.start(id)
        : type === 'ANSWER' ? await interviewsApi.answer(id, content, signals)
          : await interviewsApi.finish(id);
      handleState(s);
      return true;
    } catch (e) {
      setThinking(false);
      setError(e);
      return false;
    }
  }, [id, mode, handleState]);

  async function submitAnswer(e) {
    e?.preventDefault();
    const text = joinText(answer, dictation.interim).trim(); // include words still being recognised
    if (!text || thinking) return;
    if (dictation.interim) integrity.markVoice();
    cancelDictation();
    stopSpeaking();
    setMessages(m => [...m, { from: 'me', text }]);
    setAnswer('');
    const ok = await send('ANSWER', text, integrity.snapshot());
    if (!ok) { setAnswer(text); setMessages(m => m.slice(0, -1)); }
  }

  async function finishEarly() {
    const ok = await confirm({ title: 'End the interview now?', message: 'Questions you have not answered yet will not be asked, which can lower your score.', confirmLabel: 'End interview', cancelLabel: 'Keep going', danger: true });
    if (ok) send('FINISH');
  }

  const total = state?.totalQuestions ?? 0;
  const n = state?.questionNumber ?? 0;

  const voiceSettings = (speaker.supported || dictation.supported) && (
    <div className="voice-settings">
      {speaker.supported && (
        <label><input type="checkbox" checked={readAloud} onChange={toggleReadAloud} /> Read questions aloud</label>
      )}
      <label>Accent
        <select value={lang} onChange={changeLang} disabled={dictation.listening}>
          {VOICE_LANGUAGES.map(l => <option key={l.value} value={l.value}>{l.label}</option>)}
        </select>
      </label>
    </div>
  );

  return (
    <>
      <PageHeader title="🎤 AI interview" back={{ to: '/interviews', label: 'AI Interview' }}
        subtitle={mode === 'rest' ? 'Connected (standard mode)' : phase === 'connecting' ? 'Connecting…' : 'Connected (live)'} />

      <ErrorBox error={error} />

      {phase === 'connecting' && <Spinner label="Connecting to your interviewer…" />}

      {phase === 'ready' && (
        <div className="card interview-intro">
          <h2>Ready when you are</h2>
          <p>You'll be asked about {total || 'a few'} questions, one at a time. The interviewer adapts its follow-up questions to your answers.</p>
          <ul className="bullets">
            <li>Take your time. There's no time limit on each question.</li>
            <li>Give concrete examples from your own work where you can.</li>
            {dictation.supported
              ? <li>Speak or type your answers. You can edit the text before you send it. Only the text is sent to HireAI, but your browser may use its own online speech service to recognise your voice.</li>
              : <li>Type your answers. Voice answers are not available in this browser; try Chrome or Edge if you would like to speak.</li>}
            <li>Please answer in your own words, without other tabs or tools. We note when text is pasted, when you leave this page and how long each answer takes, and share that with the recruiter. It does not change your score.</li>
            <li>If you lose connection, come back to this page and you'll pick up where you left off.</li>
          </ul>
          {voiceSettings}
          <button className="btn btn-primary btn-lg" disabled={thinking} onClick={() => { setThinking(true); send('START'); }}>
            {thinking ? 'Preparing first question…' : 'Begin interview'}
          </button>
        </div>
      )}

      {(phase === 'live' || (phase === 'completed' && messages.length > 0)) && (
        <div className="card chat">
          {total > 0 && (
            <div className="chat-progress">
              <div className="row between small muted">
                <span>Question {Math.min(n, total)} of {total}{state?.category && phase === 'live' ? ` · ${humanize(state.category)}` : ''}</span>
                {phase === 'live' && <button className="link-btn" onClick={finishEarly}>End interview</button>}
              </div>
              {phase === 'live' && voiceSettings}
              <div className="scorebar-track"><div className="scorebar-fill fill-accent" style={{ width: `${phase === 'completed' ? 100 : ((n - 1) / total) * 100}%` }} /></div>
            </div>
          )}
          <div className="chat-log">
            {messages.map((m, i) => (
              <div key={i} className={`bubble bubble-${m.from}`}>
                {m.from === 'ai' && m.category && <div className="bubble-tag">{humanize(m.category)}</div>}
                <div className="prewrap">{m.text}</div>
                {m === question && speaker.supported && (
                  <button type="button" className="link-btn voice-replay" disabled={dictation.listening}
                    onClick={() => (speaker.speaking ? stopSpeaking() : speak(m.text, lang))}>
                    <Icon name={speaker.speaking ? 'stop' : 'volume'} size={14} /> {speaker.speaking ? 'Stop reading' : 'Read aloud'}
                  </button>
                )}
              </div>
            ))}
            {thinking && <div className="bubble bubble-ai typing"><span /><span /><span /></div>}
            <div ref={bottomRef} />
          </div>
          {phase === 'live' && (dictation.listening || dictation.interim || dictation.error) && (
            <div className={`voice-status ${dictation.error ? 'voice-status-error' : ''}`} role="status">
              {dictation.error ?? <><span className="voice-dot" /> {dictation.interim || 'Listening… speak your answer'}</>}
            </div>
          )}
          {phase === 'live' && (
            <form className="chat-input" onSubmit={submitAnswer}>
              <textarea rows={4} value={answer} placeholder={dictation.supported ? 'Speak or type your answer… (Ctrl+Enter to send)' : 'Type your answer… (Ctrl+Enter to send)'}
                onChange={e => setAnswer(e.target.value)} maxLength={MAX_ANSWER} {...integrity.inputProps}
                onKeyDown={e => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) submitAnswer(e); }} />
              {dictation.supported && (
                <button type="button" className={`btn voice-mic ${dictation.listening ? 'is-listening' : ''}`}
                  disabled={thinking && !dictation.listening} onClick={toggleMic}>
                  <Icon name={dictation.listening ? 'stop' : 'mic'} /> {dictation.listening ? 'Stop' : 'Speak'}
                </button>
              )}
              <button className="btn btn-primary" disabled={!(answer.trim() || dictation.interim) || thinking}>Send</button>
            </form>
          )}
          {phase === 'live' && <p className="chat-note">Pasted text, leaving this page and answer times are shared with the recruiter.</p>}
        </div>
      )}

      {phase === 'completed' && (
        <div className="card interview-intro">
          <h2>Interview complete 🎉</h2>
          <p>Thanks! 🧪 The Evaluation Agent is scoring your answers now, and the hiring team will see the results shortly.</p>
          <Link className="btn btn-primary" to="/my/applications">Back to my applications</Link>
        </div>
      )}
    </>
  );
}

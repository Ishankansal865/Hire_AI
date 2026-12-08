// Low-level HTTP client: base URL, JWT handling and error messages.

export const API_BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '');

const TOKEN_KEY = 'hireai.token';

function readToken() {
  try { return localStorage.getItem(TOKEN_KEY); } catch { return null; }
}

let token = readToken();

export function getToken() { return token; }

export function setToken(t) {
  token = t;
  try {
    if (t) localStorage.setItem(TOKEN_KEY, t);
    else localStorage.removeItem(TOKEN_KEY);
  } catch { /* storage unavailable: keep in memory only */ }
}

export class ApiError extends Error {
  constructor(message, status, body) {
    super(message);
    this.status = status;
    this.body = body;
  }
}

async function request(path, { method = 'GET', body, form, raw } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  let payload;
  if (form) payload = form;
  else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }

  let res;
  try {
    res = await fetch(API_BASE + path, { method, headers, body: payload });
  } catch {
    throw new ApiError(`Can't reach the backend at ${API_BASE}. Make sure it's running `
      + `(open ${API_BASE}/actuator/health to check) and that you opened this app at http://localhost:5173.`, 0);
  }

  if (res.status === 401 && token && !path.startsWith('/api/auth/login')) {
    setToken(null);
    window.dispatchEvent(new Event('hireai:logout'));
  }

  if (!res.ok) {
    let data = null;
    try { data = await res.json(); } catch { /* not JSON */ }
    const message = data?.detail || data?.message || data?.title || `Request failed (${res.status})`;
    throw new ApiError(message, res.status, data);
  }
  if (raw) return res;
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

export const http = {
  get: path => request(path),
  post: (path, body) => request(path, { method: 'POST', body }),
  put: (path, body) => request(path, { method: 'PUT', body }),
  form: (path, form) => request(path, { method: 'POST', form }),
  raw: path => request(path, { raw: true }),
};

/** Downloads a protected file (sends the JWT) and saves it with the given name. */
export async function downloadFile(path, fileName) {
  const res = await http.raw(path);
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName || 'download';
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function interviewSocketUrl(interviewId) {
  const wsBase = API_BASE.replace(/^http/, 'ws');
  return `${wsBase}/ws/interview?interviewId=${encodeURIComponent(interviewId)}&token=${encodeURIComponent(token ?? '')}`;
}

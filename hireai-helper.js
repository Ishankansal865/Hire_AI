// HireAI launcher helper (Node.js, no PowerShell).
//   node hireai-helper.js check   -> exit code 0 if the backend is already running
//   node hireai-helper.js wait    -> wait up to 10 minutes for the backend, then create demo data
// Uses the plain http module and lets Node exit on its own (process.exit() right after a request
// can crash Node on Windows with "Assertion failed: !(handle->flags & UV_HANDLE_CLOSING)").
const http = require('http');
const mode = process.argv[2] || 'wait';

function request(method, path, body, token) {
  return new Promise((resolve) => {
    const data = body ? JSON.stringify(body) : null;
    const req = http.request({
      host: '127.0.0.1', port: 8080, path, method, agent: false, timeout: 4000,
      headers: { Connection: 'close', ...(data ? { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(data) } : {}),
                 ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    }, (res) => {
      let text = '';
      res.on('data', (c) => (text += c));
      res.on('end', () => {
        let json = null; try { json = JSON.parse(text); } catch (e) { /* not JSON */ }
        resolve({ ok: res.statusCode >= 200 && res.statusCode < 300, text, json });
      });
    });
    req.on('timeout', () => req.destroy());
    req.on('error', () => resolve({ ok: false, text: '', json: null }));
    if (data) req.write(data);
    req.end();
  });
}

const up = async () => (await request('GET', '/actuator/health')).text.includes('UP');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function seed() {
  const reg = (email, fullName, role, company) =>
    request('POST', '/api/auth/register', { email, password: 'password123', fullName, role, company });
  const rec = await reg('recruiter@hireai.dev', 'Demo Recruiter', 'RECRUITER', 'HireAI Demo');
  await reg('candidate@hireai.dev', 'Demo Candidate', 'CANDIDATE', null);
  if (!rec.ok) { console.log('  Demo accounts already exist'); return; }
  const login = await request('POST', '/api/auth/login', { email: 'recruiter@hireai.dev', password: 'password123' });
  const job = await request('POST', '/api/jobs', {
    title: 'Java Backend Developer', department: 'Engineering', location: 'Ghaziabad (Hybrid)',
    employmentType: 'FULL_TIME', experienceMin: 2, experienceMax: 6,
    description: 'We are looking for a backend developer to build REST APIs with Java and Spring Boot, design PostgreSQL schemas, and ship services in Docker. You will work with the product team and review code with other engineers.',
    requiredSkills: ['java', 'spring boot', 'postgresql', 'docker', 'rest api'], autoPublish: true, shortlistThreshold: 60,
  }, login.json && login.json.token);
  console.log(job.ok ? '  Demo accounts and a demo job created' : '  Demo accounts created');
}

(async () => {
  if (mode === 'check') { process.exitCode = (await up()) ? 0 : 1; return; }
  const start = Date.now();
  while (Date.now() - start < 10 * 60 * 1000) {
    if (await up()) { try { await seed(); } catch (e) { /* ignore */ } process.exitCode = 0; return; }
    await sleep(3000);
  }
  process.exitCode = 1;
})();

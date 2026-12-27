// One function per backend endpoint, grouped like the backend controllers.
import { http } from './client.js';

const q = params => {
  const s = new URLSearchParams(Object.entries(params).filter(([, v]) => v != null && v !== '')).toString();
  return s ? `?${s}` : '';
};

export const authApi = {
  register: body => http.post('/api/auth/register', body),
  login: body => http.post('/api/auth/login', body),
  me: () => http.get('/api/auth/me'),
};

export const jobsApi = {
  publicList: (page = 0, size = 12) => http.get(`/api/jobs/public${q({ page, size })}`),
  publicGet: id => http.get(`/api/jobs/public/${id}`),
  create: body => http.post('/api/jobs', body),
  mine: () => http.get('/api/jobs/mine'),
  get: id => http.get(`/api/jobs/${id}`),
  publish: id => http.post(`/api/jobs/${id}/publish`),
  close: id => http.post(`/api/jobs/${id}/close`),
};

export const applicationsApi = {
  apply: (jobId, file, coverLetter) => {
    const form = new FormData();
    form.append('resume', file);
    if (coverLetter) form.append('coverLetter', coverLetter);
    return http.form(`/api/jobs/${jobId}/applications`, form);
  },
  mine: () => http.get('/api/applications/mine'),
  rankedForJob: jobId => http.get(`/api/jobs/${jobId}/applications`),
  get: id => http.get(`/api/applications/${id}`),
  action: (id, action) => http.post(`/api/applications/${id}/${action}`),
};

export const candidatesApi = {
  list: () => http.get('/api/candidates'),
  get: id => http.get(`/api/candidates/${id}`),
  me: () => http.get('/api/candidates/me'),
};

export const resumesApi = {
  list: jobId => http.get(`/api/resumes${q({ jobId })}`),
  get: id => http.get(`/api/resumes/${id}`),
  filePath: id => `/api/resumes/${id}/file`,
  analyze: (file, jobId) => {
    const form = new FormData();
    form.append('resume', file);
    if (jobId) form.append('jobId', jobId);
    return http.form('/api/resumes/analyze', form);
  },
};

export const matchingApi = {
  board: jobId => http.get(`/api/matching/jobs/${jobId}`),
};

export const interviewsApi = {
  forRecruiter: () => http.get('/api/interviews'),
  mine: () => http.get('/api/interviews/mine'),
  state: id => http.get(`/api/interviews/${id}`),
  start: id => http.post(`/api/interviews/${id}/start`),
  answer: (id, answer, signals) => http.post(`/api/interviews/${id}/answers`, { answer, signals }),
  finish: id => http.post(`/api/interviews/${id}/finish`),
  transcript: id => http.get(`/api/interviews/${id}/transcript`),
};

export const evaluationsApi = {
  list: () => http.get('/api/evaluations'),
  get: id => http.get(`/api/evaluations/${id}`),
};

export const analyticsApi = {
  dashboard: (insights = false) => http.get(`/api/analytics/dashboard${q({ insights })}`),
};

export const scheduleApi = {
  forRecruiter: () => http.get('/api/schedule'),
  mine: () => http.get('/api/schedule/mine'),
  forApplication: applicationId => http.get(`/api/applications/${applicationId}/schedule`),
  create: (applicationId, body) => http.post(`/api/applications/${applicationId}/schedule`, body),
  reschedule: (id, body) => http.put(`/api/schedule/${id}`, body),
  cancel: (id, reason) => http.post(`/api/schedule/${id}/cancel`, { reason }),
  complete: (id, outcome) => http.post(`/api/schedule/${id}/complete`, { outcome }),
  calendarPath: id => `/api/schedule/${id}/calendar.ics`,
};

export const notificationsApi = {
  list: (limit = 30) => http.get(`/api/notifications${q({ limit })}`),
  read: id => http.post(`/api/notifications/${id}/read`),
  readAll: () => http.post('/api/notifications/read-all'),
};

export const adminApi = {
  overview: () => http.get('/api/admin/overview'),
  users: () => http.get('/api/admin/users'),
  createUser: body => http.post('/api/admin/users', body),
  updateUser: (id, body) => http.put(`/api/admin/users/${id}`, body),
  resetPassword: (id, password) => http.post(`/api/admin/users/${id}/reset-password`, { password }),
  settings: () => http.get('/api/admin/settings'),
  saveSettings: body => http.put('/api/admin/settings', body),
};

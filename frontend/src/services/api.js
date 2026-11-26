// Central API client: base URL from config.js, JWT attached automatically, one error parser.
const API_BASE = ((window.ARTHSETU_CONFIG && window.ARTHSETU_CONFIG.API_BASE_URL) || 'http://localhost:8080').replace(/\/$/, '');

const Auth = {
  key: 'arthsetu.auth',
  get() { try { return JSON.parse(localStorage.getItem(this.key)); } catch (e) { return null; } },
  set(a) { localStorage.setItem(this.key, JSON.stringify(a)); },
  clear() { localStorage.removeItem(this.key); }
};

class ApiError extends Error {
  constructor(message, status) { super(message); this.status = status; }
}

const DEFAULT_MSG = {
  401: 'Your session has expired. Please log in again.',
  403: 'You do not have permission to perform this action.',
  404: 'The requested item was not found.',
  409: 'This conflicts with existing data.',
  500: 'Something went wrong on the server. Please try again.'
};

async function parseError(res) {
  let body = null;
  try { body = await res.json(); } catch (e) { /* not JSON */ }
  if (res.status >= 500) return DEFAULT_MSG[500];
  if (body && (body.message || (body.details && body.details.length))) {
    const d = body.details && body.details.length ? ' (' + body.details.join('; ') + ')' : '';
    return (body.message || DEFAULT_MSG[res.status] || 'Request failed') + d;
  }
  return DEFAULT_MSG[res.status] || 'Request failed (' + res.status + ').';
}

let onUnauthorized = () => {};
const setUnauthorizedHandler = f => { onUnauthorized = f; };

async function http(path, opt = {}) {
  const a = Auth.get();
  const headers = { Accept: 'application/json' };
  if (a && a.token) headers.Authorization = 'Bearer ' + a.token;
  let payload;
  if (opt.form) payload = opt.form;
  else if (opt.body !== undefined) { headers['Content-Type'] = 'application/json'; payload = JSON.stringify(opt.body); }
  let res;
  try { res = await fetch(API_BASE + path, { method: opt.method || 'GET', headers, body: payload }); }
  catch (e) { throw new ApiError('Unable to connect to ArthSetu server.', 0); }
  if (res.status === 401 && !path.startsWith('/api/auth/')) { onUnauthorized(); throw new ApiError(DEFAULT_MSG[401], 401); }
  if (!res.ok) throw new ApiError(res.status === 401 ? 'Invalid email or password.' : await parseError(res), res.status);
  if (opt.raw) return res;
  if (res.status === 204) return null;
  const t = await res.text();
  return t ? JSON.parse(t) : null;
}

const qs = o => { const p = new URLSearchParams(); Object.entries(o).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') p.set(k, v); }); const s = p.toString(); return s ? '?' + s : ''; };
const post = (p, body) => http(p, { method: 'POST', body: body === undefined ? {} : body });

const api = {
  // auth + profile
  login: b => http('/api/auth/login', { method: 'POST', body: b }),
  register: b => http('/api/auth/register', { method: 'POST', body: b }),
  me: () => http('/api/users/me'),
  updateMe: b => http('/api/users/me', { method: 'PUT', body: b }),
  // schemes
  schemes: () => http('/api/schemes'),
  scheme: id => http('/api/schemes/' + id),
  // applications
  createApp: b => post('/api/applications', b),
  myApps: () => http('/api/applications/my'),
  app: id => http('/api/applications/' + id),
  updateApp: (id, b) => http('/api/applications/' + id, { method: 'PUT', body: b }),
  submit: id => post('/api/applications/' + id + '/submit'),
  resubmit: id => post('/api/applications/' + id + '/resubmit-information'),
  timeline: id => http('/api/applications/' + id + '/timeline'),
  status: id => http('/api/applications/' + id + '/status'),
  // AI + questionnaire + recommendations
  aiRequirement: (id, b) => post('/api/applications/' + id + '/ai/requirement', b),
  aiAnswer: (id, b) => post('/api/applications/' + id + '/ai/answer', b),
  aiNext: id => http('/api/applications/' + id + '/ai/next-question'),
  aiExplained: id => http('/api/applications/' + id + '/ai/recommendations/explained'),
  questions: id => http('/api/applications/' + id + '/questions'),
  saveAnswers: (id, answers) => http('/api/applications/' + id + '/questionnaire', { method: 'PUT', body: { answers } }),
  recommendations: id => http('/api/applications/' + id + '/recommendations'),
  selectScheme: (id, schemeId) => post('/api/applications/' + id + '/recommendation/select', { schemeId }),
  // documents
  requiredDocs: id => http('/api/applications/' + id + '/required-documents'),
  documents: id => http('/api/applications/' + id + '/documents'),
  upload: (id, file, docTypeId) => { const f = new FormData(); f.append('file', file); if (docTypeId) f.append('documentTypeId', docTypeId); return http('/api/applications/' + id + '/documents', { method: 'POST', form: f }); },
  verifyDoc: (id, docId) => post('/api/applications/' + id + '/documents/' + docId + '/verify'),
  docVerification: (id, docId) => http('/api/applications/' + id + '/documents/' + docId + '/verification'),
  // loan offer + loans
  offer: id => http('/api/applications/' + id + '/loan-offer'),
  acceptOffer: id => post('/api/applications/' + id + '/accept-loan'),
  dashboard: () => http('/api/dashboard'),
  loans: () => http('/api/loans'),
  loan: id => http('/api/loans/' + id),
  schedule: id => http('/api/loans/' + id + '/schedule'),
  repayments: id => http('/api/loans/' + id + '/repayments'),
  repay: (id, b) => post('/api/loans/' + id + '/repayments', b),
  // notifications
  notifications: () => http('/api/notifications'),
  unread: () => http('/api/notifications/unread-count'),
  markRead: id => post('/api/notifications/' + id + '/read'),
  markAllRead: () => post('/api/notifications/read-all'),
  nearby: p => http('/api/institutions/nearby' + qs(p)),
  // officer
  oApps: p => http('/api/officer/applications' + qs(p || {})),
  oDash: () => http('/api/officer/dashboard'),
  oProfile: () => http('/api/officer/profile'),
  oHistory: id => http('/api/officer/applications/' + id + '/history'),
  oEligible: () => http('/api/officer/disbursements/eligible'),
  oApp: id => http('/api/officer/applications/' + id),
  oReview: id => post('/api/officer/applications/' + id + '/review'),
  oRequestInfo: (id, comment) => post('/api/officer/applications/' + id + '/request-information', { comment }),
  oApprove: (id, b) => post('/api/officer/applications/' + id + '/approve', b),
  oReject: (id, reason) => post('/api/officer/applications/' + id + '/reject', { reason }),
  oDocVerifications: id => http('/api/officer/applications/' + id + '/document-verifications'),
  oDocVerification: (id, d) => http('/api/officer/applications/' + id + '/documents/' + d + '/verification'),
  oDocDecision: (id, d, b) => post('/api/officer/applications/' + id + '/documents/' + d + '/verify', b),
  oDisburse: (id, b) => post('/api/officer/applications/' + id + '/disburse', b),
  oLoans: () => http('/api/officer/loans'),
  oLoan: id => http('/api/officer/loans/' + id),
  oLoanSchedule: id => http('/api/officer/loans/' + id + '/schedule'),
  oLoanRepayments: id => http('/api/officer/loans/' + id + '/repayments'),
  // admin
  aApps: () => http('/api/admin/applications'),
  aDash: () => http('/api/admin/dashboard'),
  aSearch: p => http('/api/admin/applications/search' + qs(p || {})),
  aTimeline: id => http('/api/admin/applications/' + id + '/timeline'),
  aOfficerDetails: () => http('/api/admin/officers/details'),
  aOfficer: id => http('/api/admin/officers/' + id),
  aOfficerCreate: b => post('/api/admin/officers', b),
  aOfficerActive: (id, on) => post('/api/admin/officers/' + id + (on ? '/activate' : '/deactivate')),
  aInstitution: id => http('/api/admin/institutions/' + id),
  aInstCreate: b => post('/api/admin/institutions', b),
  aInstUpdate: (id, b) => http('/api/admin/institutions/' + id, { method: 'PUT', body: b }),
  aInstActive: (id, on) => post('/api/admin/institutions/' + id + (on ? '/activate' : '/deactivate')),
  aAudit: p => http('/api/admin/audit-logs' + qs(p || {})),
  aScheme: id => http('/api/admin/schemes/' + id),
  aOfficers: () => http('/api/admin/officers'),
  aInstitutions: () => http('/api/admin/institutions'),
  aActivity: () => http('/api/admin/activity'),
  aAssign: (id, officerId) => post('/api/admin/applications/' + id + '/assign', { officerId }),
  aSchemes: () => http('/api/admin/schemes'),
  aSchemeCreate: b => post('/api/admin/schemes', b),
  aSchemeUpdate: (id, b) => http('/api/admin/schemes/' + id, { method: 'PUT', body: b }),
  aSchemeActive: (id, on) => post('/api/admin/schemes/' + id + (on ? '/activate' : '/deactivate')),
  // authenticated file download -> opens in a new tab
  async openFile(path) {
    const res = await http(path, { raw: true });
    const blob = await res.blob();
    window.open(URL.createObjectURL(blob), '_blank');
  }
};

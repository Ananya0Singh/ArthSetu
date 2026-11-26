// Application state, auth session and the tiny screen router.
const S = {
  user: null,            // { token, userId, fullName, role }  (role: Applicant | Loan Officer | Admin)
  screen: 'land', auth: 'Login', msg: '', err: '', toast: '', modal: null,
  d: {}, ld: {}, er: {},  // per-screen data / loading / error
  app: null, chat: [], q: null, typing: 0, prog: null, chatDone: false, edit: 0, expl: null,
  f: 'All', cmp: [], sel: null, upl: {}, tab: 'all', rv: null, loan: null, unread: 0, booted: false, lrole: null, lemail: '', lpw: '', showPw: 0, busy: 0, pg: 0, oq: '', os: '', af: { page: 0 }, sq: '', xq: ''
};
const V = {};     // screen views
const LOAD = {};  // screen data loaders

const ROLE_MAP = { CUSTOMER: 'Applicant', APPLICANT: 'Applicant', OFFICER: 'Loan Officer', ADMIN: 'Admin' };
const normRole = r => ROLE_MAP[String(r || '').replace(/^ROLE_/, '').toUpperCase()] || null;
const HOME = { 'Applicant': 'dash', 'Loan Officer': 'odash', 'Admin': 'adash' };

function resetSession() {
  Auth.clear();
  const keep = { auth: 'Login' };
  Object.assign(S, {
    user: null, screen: 'land', msg: '', err: '', toast: '', modal: null, d: {}, ld: {}, er: {},
    app: null, chat: [], q: null, typing: 0, prog: null, chatDone: false, edit: 0, expl: null,
    f: 'All', cmp: [], sel: null, upl: {}, tab: 'all', rv: null, loan: null, unread: 0, pg: 0, oq: '', os: '', af: { page: 0 }, sq: '', xq: '', lrole: null, lemail: '', lpw: '', showPw: 0, busy: 0
  }, keep);
}
setUnauthorizedHandler(() => { resetSession(); S.screen = 'auth'; S.err = 'Your session has expired. Please log in again.'; R(); });
const logout = () => { resetSession(); R(); };

// Run an async loader for a screen, tracking loading / error state.
function load(k, fn) {
  S.ld[k] = 1; delete S.er[k]; R();
  return fn().then(d => { S.d[k] = d; S.ld[k] = 0; R(); })
    .catch(e => { S.ld[k] = 0; S.er[k] = e.message; R(); });
}
// Render a view only when its data is ready; otherwise loading / error (with retry).
const W = (k, fn) => S.ld[k] ? '<div class="card mt">Loading…</div>'
  : S.er[k] ? `<div class="card warn"><b>Could not load this page.</b><p>${esc(S.er[k])}</p><button class="btn s" onclick="go(S.screen)">Retry</button></div>`
  : (S.d[k] === undefined ? '<div class="card mt">Loading…</div>' : fn(S.d[k]));

function go(s, x) {
  S.screen = s; S.toast = ''; S.modal = null; Object.assign(S, x || {});
  if (S.user && S.user.role === 'Applicant') api.unread().then(n => { S.unread = Number(n && n.unread) || 0; R(); }).catch(() => {});
  const f = LOAD[s];
  if (f) f(); else R();
  scrollTo(0, 0);
}
const toast = m => { S.toast = m; R(); };
const guard = fn => async (...a) => { try { await fn(...a); } catch (e) { S.typing = 0; toast(e.message); } };
// Like guard, but ignores repeat clicks while the request is in flight (prevents duplicate submissions in the UI).
const once = fn => { let busy = 0; return async (...a) => { if (busy) return; busy = 1; try { await fn(...a); } catch (e) { S.typing = 0; toast(e.message); } finally { busy = 0; } }; };
const pager = (page, pages, fn) => pages > 1 ? `<div class="row" style="margin-top:10px;justify-content:center"><button class="btn s o" ${page <= 0 ? 'disabled' : ''} onclick="${fn}(${page - 1})">← Prev</button><span class="mt">Page ${page + 1} of ${pages}</span><button class="btn s o" ${page >= pages - 1 ? 'disabled' : ''} onclick="${fn}(${page + 1})">Next →</button></div>` : '';
const openModal = h => { S.modal = h; R(); };
const closeModal = () => { S.modal = null; R(); };
const val = id => { const e = document.getElementById(id); return e ? e.value : ''; };

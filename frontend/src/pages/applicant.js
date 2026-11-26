// ===== shared helpers =====
const noApp = (t = 'Start with the AI Loan Assistant to create your application first.') =>
  `<div class="card mt" style="margin-top:14px">${esc(t)} <a onclick="go('chat')" style="color:var(--g);cursor:pointer">Open AI Assistant</a> or <a onclick="go('apps')" style="color:var(--g);cursor:pointer">pick an existing application</a>.</div>`;

// Make sure S.app points at an application (fall back to the most recent one).
async function ensureApp() {
  if (S.app) return S.app;
  const apps = await api.myApps();
  S.app = apps && apps.length ? apps[0] : null;
  return S.app;
}

// ===== dashboard =====
LOAD.dash = () => load('dash', async () => { const [dash, apps] = await Promise.all([api.dashboard(), api.myApps()]); return { dash, apps }; });
V.dash = () => W('dash', ({ dash, apps }) => {
  const n = dash.nextEmi;
  return `<h1>Hello, ${esc((S.user.fullName || '').split(' ')[0])}!</h1><p class="mt">Here is your loan journey at a glance — pick up where you left off.</p>
<div class="grid"><div class="card sc" style="background:var(--gl)"><b>${dash.activeLoans}</b>Active loans</div><div class="card sc" style="background:var(--o)"><b>${apps.length}</b>Applications</div><div class="card sc" style="background:var(--b)"><b>${fm(dash.totalOutstanding)}</b>Outstanding</div><div class="card sc" style="background:var(--r)"><b style="font-size:20px">${n ? fm(n.amount) : '—'}</b>${n ? 'Next EMI · ' + fd(n.dueDate) : 'Next EMI'}</div></div>
<div class="two"><div class="card"><h3>My applications</h3>${apps.slice(0, 3).map(a => `<p><b>${esc(a.applicationNumber)}</b> ${badge(a.status)}<br><span class="mt">${esc(a.schemeName || 'No scheme selected yet')} · ${fm(a.amountRequested)}</span> <button class="btn s o" onclick="openApp(${a.id})">Open</button></p>`).join('') || '<p class="mt">No applications yet.</p>'}<button class="btn g s" onclick="go('chat')">Start AI Assistant →</button></div>
<div class="card"><h3>Notifications ${dash.unreadNotifications ? `<span class="st">${dash.unreadNotifications} unread</span>` : ''}</h3>${(dash.recentNotifications || []).slice(0, 4).map(x => `<p class="mt">🔔 ${esc(x.title)} — ${esc(x.message)}</p>`).join('') || '<p class="mt">No notifications yet.</p>'}<button class="btn o s" onclick="go('notif')">View all</button></div></div>
<div class="card" style="margin-top:14px"><h3>Loan summary</h3><p>Total approved: <b>${fm(dash.totalApprovedAmount)}</b> · Repaid: <b>${fm(dash.totalRepaid)}</b> · Outstanding: <b>${fm(dash.totalOutstanding)}</b></p><button class="btn o s" onclick="go('loan')">Open loan dashboard</button> <button class="btn o s" onclick="go('near')">📍 Nearby institutions</button></div>`;
});

// ===== AI assistant (chat) =====
const started = () => !!S.app && S.chat.length > 0;
V.chat = () => {
  const p = S.prog, q = S.q;
  return `<div class="chat"><h1>AI Loan Assistant</h1>${started() && p ? `<div class="pb"><i style="width:${p.total ? Math.round(p.answered / p.total * 100) : 0}%"></i></div><span class="mt">${p.answered} of ${p.total} questions answered</span>` : '<p class="mt">Tell me what you need — in English, Hindi or Hinglish — and the approximate amount.</p>'}${S.app ? `<p class="mt">Application ${esc(S.app.applicationNumber)}</p>` : ''}
<div class="card"><div class="msgs" id="ms">${S.chat.map(m => `<div class="m ${m.r}"><div class="av">${m.r == 'ai' ? '🤖' : esc((S.user.fullName || 'U')[0])}</div><div class="bub">${esc(m.t)}</div></div>`).join('')}${S.typing ? '<div class="m"><div class="av">🤖</div><div class="bub"><span class="dot"></span><span class="dot"></span><span class="dot"></span></div></div>' : ''}</div>
${q && !S.typing && q.options && q.options.length ? `<div class="chips">${q.options.map((o, i) => `<span class="chip" onclick="answerOpt(${i})">${esc(o)}</span>`).join('')}</div>` : ''}
${S.chatDone ? `<div class="row"><button class="btn g" onclick="go('summary')">Review my requirement →</button></div>` : ''}
<div class="row">${!started() ? '<input id="amt" type="number" min="1" placeholder="Approx. amount (₹)" style="max-width:190px">' : ''}<input id="in" placeholder="${started() ? 'Type your answer…' : 'e.g. I need a loan for my MBA'}" onkeydown="if(event.key==\'Enter\')send()"><button class="btn" onclick="send()">Send</button></div>
${S.aiOff ? '<p class="mt">AI language assistance is unavailable right now; standard questions are being used.</p>' : ''}
${started() ? '<div class="row" style="margin-top:10px"><button class="btn o s" onclick="newChat()">Start a new application</button></div>' : ''}</div></div>`;
};
const send = () => { const v = val('in').trim(); if (!v || S.typing) return; started() ? answer(v) : startChat(v); };
const answerOpt = i => answer(S.q.options[i]);
const newChat = () => { Object.assign(S, { app: null, chat: [], q: null, typing: 0, prog: null, chatDone: false, aiOff: 0 }); R(); };

const startChat = guard(async text => {
  const amount = Number(val('amt'));
  if (!(amount > 0)) return toast('Please enter the approximate loan amount you need.');
  S.chat = [{ r: 'u', t: text }]; S.typing = 1; R();
  S.app = await api.createApp({ amountRequested: amount, purpose: text });
  handleAi(await api.aiRequirement(S.app.id, { message: text }));
});
const answer = guard(async v => {
  S.chat.push({ r: 'u', t: v }); S.typing = 1; R();
  const r = S.q ? await api.aiAnswer(S.app.id, { questionKey: S.q.questionKey, message: v })
                : await api.aiRequirement(S.app.id, { message: v });
  handleAi(r);
});
function handleAi(r) {
  S.typing = 0;
  if (r.assistantMessage) S.chat.push({ r: 'ai', t: r.assistantMessage });
  if (r.rejectedFields) Object.values(r.rejectedFields).forEach(m => S.chat.push({ r: 'ai', t: '⚠ ' + m }));
  const n = r.nextQuestion;
  S.q = n && !n.complete && n.questionKey ? n : null;
  S.chatDone = !!(r.complete || (n && n.complete));
  if (S.q && S.q.questionText && S.q.questionText !== r.assistantMessage) S.chat.push({ r: 'ai', t: S.q.questionText });
  S.aiOff = r.aiAvailable === false ? 1 : 0;
  R(); refreshProg();
}

function refreshProg() {
  if (!S.app) return;

  api.questions(S.app.id).then(st => {
    const questions = Array.isArray(st)
        ? st
        : Array.isArray(st?.questions)
            ? st.questions
            : [];

    S.prog = {
      answered: questions.filter(x => x.answerValue).length,
      total: questions.length
    };

    R();
  }).catch(() => {});
}

const openApp = guard(async id => {
  const a = await api.app(id); S.app = a; S.chat = []; S.q = null; S.chatDone = false; S.prog = null;
  if (a.status !== 'DRAFT' && a.status !== 'PENDING_DOCUMENTS') return go('track');
  if (a.schemeId) return go('docs');
  const n = await api.aiNext(id);
  S.chat.push({ r: 'ai', t: 'Welcome back! Let’s continue application ' + a.applicationNumber + '.' });
  S.q = n && !n.complete && n.questionKey ? n : null; S.chatDone = !!(n && n.complete);
  if (S.q) S.chat.push({ r: 'ai', t: S.q.questionText });
  go('chat'); refreshProg();
});

// ===== requirement summary / structured questionnaire =====
LOAD.summary = () => S.app ? load('summary', async () => { const [st, app] = await Promise.all([api.questions(S.app.id), api.app(S.app.id)]); S.app = app; return st; }) : R();

V.summary = () => !S.app ? noApp() : W('summary', st => {
  const questions = Array.isArray(st)
      ? st
      : Array.isArray(st?.questions)
          ? st.questions
          : [];

  const answered = questions.filter(q => q.answerValue);

  const input = q => q.options && q.options.length
      ? `<select data-k="${esc(q.questionKey)}"><option value="">—</option>${q.options.map(o => `<option ${o == q.answerValue ? 'selected' : ''}>${esc(o)}</option>`).join('')}</select>`
      : q.questionType == 'BOOLEAN'
          ? `<select data-k="${esc(q.questionKey)}"><option value="">—</option>${['true', 'false'].map(o => `<option ${o == q.answerValue ? 'selected' : ''}>${o}</option>`).join('')}</select>`
          : `<input data-k="${esc(q.questionKey)}" value="${esc(q.answerValue || '')}" ${q.questionType == 'DATE' ? 'type="date"' : ''}>`;

  const complete =
      questions.length > 0 &&
      questions.every(q =>
          !q.required ||
          (q.answerValue !== null &&
              q.answerValue !== undefined &&
              String(q.answerValue).trim() !== '')
      );

  return `<h1>Your Loan Requirement</h1><div class="card" style="max-width:680px;margin:14px 0"><div class="row" style="justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--ln)"><span class="mt">Amount requested</span><b>${fm(S.app.amountRequested)}</b></div>${(S.edit ? questions : answered).map(q => `<div class="row" style="justify-content:space-between;padding:10px 0;border-bottom:1px solid var(--ln)"><span class="mt">${esc(q.questionText)}${q.required ? ' *' : ''}</span>${S.edit ? input(q) : `<b>${esc(q.answerValue)}</b>`}</div>`).join('') || '<p class="mt">No answers saved yet.</p>'}</div>${complete ? '' : '<p class="warn card" style="max-width:680px">Some required questions are still unanswered. Continue in the AI assistant or edit answers here.</p>'}<div class="row">${S.edit ? '<button class="btn g" onclick="saveEdit()">Save answers</button><button class="btn o" onclick="S.edit=0;R()">Cancel</button>' : `<button class="btn o" onclick="S.edit=1;R()">Edit Answers</button><button class="btn o" onclick="openApp(${S.app.id})">Continue in assistant</button><button class="btn g" ${complete ? '' : 'disabled style="opacity:.5"'} onclick="go('recs')">Find Suitable Loans →</button>`}</div>`;
});

const saveEdit = guard(async () => {
  const answers = {};
  document.querySelectorAll('[data-k]').forEach(e => { if (e.value !== '') answers[e.dataset.k] = e.value; });
  await api.saveAnswers(S.app.id, answers); S.edit = 0; go('summary');
});

// ===== schemes / recommendations =====
const schemeCard = (s, rec) => {
  const m = meta(s.schemeType), id = s.schemeId || s.id, ex = S.expl && S.expl[id];
  return `<div class="card ln" style="background:${m.bg}"><div class="im" style="background:#ffffffaa">${m.ic}</div><div><h3>${esc(s.schemeName)}</h3><div class="mt" style="margin:4px 0">${esc(s.description || '')}</div><span class="tag">${esc(m.label)}</span>${s.moratoriumMonths ? `<span class="tag">Moratorium ${s.moratoriumMonths} mo</span>` : ''}${rec ? `<div class="pct" style="margin-top:6px">${s.matchScore}% Match · ${esc(human(s.matchStatus))}</div>${(s.reasons || []).map(r => `<div class="mt">${r.matched ? '✓' : '✗'} ${esc(r.message)}</div>`).join('')}${ex ? `<div class="mt" style="margin-top:6px"><b>AI explanation</b> (assists only — the match score comes from the rule engine): ${esc(ex)}</div>` : ''}` : ''}</div><div><span class="mt">Interest Rate</span><h2>${esc(s.interestRate)}%</h2><span class="mt">Max ${fm(s.maxLoanAmount)}</span></div><div><button class="btn g" onclick="go('detail',{selId:${id}})">View Details →</button>${rec ? `<button class="btn" style="margin-top:6px" onclick="applyScheme(${id})">Apply</button>` : ''}<label class="mt" style="display:block;margin-top:6px"><input type="checkbox" style="width:auto" ${S.cmp.includes(id) ? 'checked' : ''} onchange="tgl(${id})"> Compare</label></div></div>`;
};
const tgl = id => { const i = S.cmp.indexOf(id); i < 0 ? S.cmp.push(id) : S.cmp.splice(i, 1); R(); };
const typeChips = list => { const types = [...new Set(list.map(s => s.schemeType))]; return `<div class="chips">${['All', ...types].map(t => `<span class="chip ${S.f == t ? 'on' : ''}" onclick="S.f='${t}';R()">${t == 'All' ? 'All' : esc(meta(t).label)}</span>`).join('')}</div>`; };
const cmpBtn = () => S.cmp.length > 1 ? `<button class="btn" onclick="go('compare')">Compare selected (${S.cmp.length})</button>` : '';

LOAD.all = () => load('all', api.schemes);
V.all = () => `<h1>All Loans</h1>${W('all', list => typeChips(list) + (list.filter(s => S.f == 'All' || s.schemeType == S.f).map(s => schemeCard(s, 0)).join('') || '<div class="card mt">No loans in this category.</div>') + cmpBtn())}`;

LOAD.recs = () => S.app ? load('recs', () => api.recommendations(S.app.id)) : R();
V.recs = () => !S.app ? `<h1>Recommended Loans</h1>${noApp()}` : `<h1>Recommended Loans</h1><p class="mt">Matches are computed by ArthSetu's rule engine from your answers. A match is not a guarantee of approval.</p><div class="row"><button class="btn o s" onclick="explainRecs()">Explain with AI</button></div>${W('recs', list => typeChips(list) + (list.filter(s => S.f == 'All' || s.schemeType == S.f).map(s => schemeCard(s, 1)).join('') || '<div class="card mt">No schemes to show.</div>') + cmpBtn())}`;
const explainRecs = guard(async () => {
  const r = await api.aiExplained(S.app.id); S.expl = {};
  r.forEach(x => { S.expl[x.schemeId] = x.aiExplanation; }); R();
});
const applyScheme = guard(async id => {
  if (!S.app) { toast('Start with the AI Loan Assistant to create an application first.'); return go('chat'); }
  S.app = await api.selectScheme(S.app.id, id); go('docs');
});

LOAD.detail = () => load('detail', () => api.scheme(S.selId));
V.detail = () => W('detail', s => { const m = meta(s.schemeType); const li = a => (a && a.length ? a : []).map(x => `<li>${esc(human(x))}</li>`).join('') || '<li class="mt">Not specified</li>'; return `<div class="row" style="justify-content:space-between"><div><h1>${m.ic} ${esc(s.schemeName)}</h1><p class="mt">${esc(m.label)} · Code ${esc(s.schemeCode)}</p></div><div class="row"><button class="btn g" onclick="applyScheme(${s.id})">Apply Now</button><button class="btn o" onclick="tgl(${s.id})">${S.cmp.includes(s.id) ? '✓ In Compare' : 'Compare'}</button></div></div><p>${esc(s.description || '')}</p><div class="grid"><div class="card sc" style="background:var(--gl)"><b>${esc(s.interestRate)}%</b>Interest rate</div><div class="card sc" style="background:var(--b)"><b>${fm(s.maxLoanAmount)}</b>Maximum amount</div><div class="card sc" style="background:var(--o)"><b>${fm(s.minLoanAmount)}</b>Minimum amount</div><div class="card sc" style="background:var(--r)"><b style="font-size:20px">${s.moratoriumMonths != null ? s.moratoriumMonths + ' months' : '—'}</b>Moratorium</div></div><div class="card two"><div><h3>Eligibility</h3><ul><li>Family income: ${s.minFamilyIncome != null ? fm(s.minFamilyIncome) : 'no minimum'} – ${s.maxFamilyIncome != null ? fm(s.maxFamilyIncome) : 'no maximum'}</li></ul><h3>Eligible project types</h3><ul>${li([...(s.eligibleProjectTypes || [])])}</ul></div><div><h3>Eligible education status</h3><ul>${li([...(s.eligibleEducationStatuses || [])])}</ul><h3>Source</h3><p class="mt">${esc(s.sourceName || '—')}${s.lastVerifiedAt ? ' · verified ' + fd(s.lastVerifiedAt) : ''}</p></div></div><p class="mt">Applying runs through the AI assistant and rule-based recommendations; the institution retains final approval.</p>`; });

LOAD.compare = () => load('compare', async () => (await api.schemes()).filter(s => S.cmp.includes(s.id)));
V.compare = () => W('compare', a => { const rows = [['Interest rate', l => l.interestRate + '%'], ['Maximum amount', l => fm(l.maxLoanAmount)], ['Minimum amount', l => fm(l.minLoanAmount)], ['Moratorium', l => (l.moratoriumMonths ?? '—') + ' months'], ['Type', l => meta(l.schemeType).label]]; return `<h1>Compare Loans</h1><div class="card" style="overflow:auto;margin-top:14px"><table><tr><th></th>${a.map(l => `<th>${esc(l.schemeName)}</th>`).join('')}</tr>${rows.map(r => `<tr><td><b>${r[0]}</b></td>${a.map(l => `<td>${esc(r[1](l))}</td>`).join('')}</tr>`).join('')}</table></div><button class="btn o" style="margin-top:12px" onclick="S.cmp=[];go('all')">Clear & go back</button>`; });

// ===== documents =====
LOAD.docs = () => load('docs', async () => { const a = await ensureApp(); if (!a) return { none: 1 }; const [req, docs] = await Promise.all([api.requiredDocs(a.id), api.documents(a.id)]); return { req, docs }; });
V.docs = () => W('docs', d => {
  if (d.none) return `<h1>Documents</h1>${noApp()}`;
  if (!S.app.schemeId && !S.app.schemeName) return `<h1>Documents</h1><p class="mt">Select a loan scheme first to see its document checklist.</p><button class="btn g" onclick="go('recs')">Browse recommended loans</button>`;
  const missing = d.req.filter(r => r.mandatory && !r.uploaded).length;
  return `<h1>Your Required Documents</h1><p class="mt">For ${esc(S.app.applicationNumber)}${S.app.schemeName ? ' · ' + esc(S.app.schemeName) : ''}. AI assists with a pre-check; official verification remains with the institution.</p>
<div class="card" style="margin:14px 0">${d.req.map(r => `<div class="row" style="justify-content:space-between;padding:12px 0;border-bottom:1px solid var(--ln)"><div><b>${r.uploaded ? '<span class=ok>✓</span>' : r.mandatory ? '⚠' : '○'} ${esc(r.documentName)}</b> <span class="mt">${r.mandatory ? '(mandatory)' : '(optional)'}</span>${r.requiredBecause ? `<br><span class="mt">${esc(r.requiredBecause)}</span>` : ''}</div><span>${r.uploaded ? '<span class="st Approved">Uploaded</span>' : '<span class="st Declined">Missing</span>'} ${r.aiVerificationStatus ? `AI pre-check: ${badge(r.aiVerificationStatus)}` : ''} ${S.upl[r.id] ? 'Uploading…' : `<button class="btn s" onclick="pick(${r.id})">${r.uploaded ? 'Replace' : 'Upload'}</button>`}</span></div>`).join('') || '<p class="mt">No documents required.</p>'}</div>
<h3>Upload history</h3><div class="card" style="margin:10px 0 14px">${d.docs.map(x => `<div style="padding:10px 0;border-bottom:1px solid var(--ln)"><b>${esc(x.documentTypeName || 'Document')}</b> <span class="mt">${esc(x.originalFileName)} · ${fd(x.uploadedAt)}</span> ${x.current ? '<span class="st Approved">Current</span>' : '<span class="st">Superseded</span>'}<br>${x.aiVerificationStatus ? `AI PRE-VERIFICATION: ${badge(x.aiVerificationStatus)} ` : ''}${x.officerDecision ? `Officer: ${badge(x.officerDecision)}` : '<span class="mt">Not yet reviewed by an officer</span>'}${x.officerRemarks ? `<div class="card warn" style="margin-top:6px"><b>Officer remarks:</b> ${esc(x.officerRemarks)}</div>` : ''}<div class="row" style="margin-top:6px"><button class="btn s o" onclick="showVerification(${x.id})">AI check details</button><button class="btn s o" onclick="reVerify(${x.id})">Re-run AI pre-check</button><button class="btn s o" onclick="dlDoc(${x.id})">View file</button></div></div>`).join('') || '<p class="mt">Nothing uploaded yet.</p>'}</div>
<button class="btn g" onclick="go('apply')">${missing ? 'Review application (' + missing + ' mandatory missing)' : 'Continue to review & submit →'}</button>`;
});
const pick = typeId => { const i = document.createElement('input'); i.type = 'file'; i.accept = '.pdf,.jpg,.jpeg,.png'; i.onchange = () => { if (i.files[0]) uploadDoc(typeId, i.files[0]); }; i.click(); };
const uploadDoc = guard(async (typeId, file) => {
  S.upl[typeId] = 1; R();
  try { await api.upload(S.app.id, file, typeId); } finally { S.upl[typeId] = 0; }
  go('docs');
});
const reVerify = guard(async id => { await api.verifyDoc(S.app.id, id); go('docs'); });
const dlDoc = guard(async id => api.openFile('/api/applications/' + S.app.id + '/documents/' + id + '/download'));
const showVerification = guard(async id => {
  const v = await api.docVerification(S.app.id, id);
  const ul = (t, a) => a && a.length ? `<p><b>${t}</b></p><ul>${a.map(x => `<li>${esc(x)}</li>`).join('')}</ul>` : '';
  openModal(`<h3>AI PRE-VERIFICATION</h3><p class="mt">${esc(v.originalFileName)} · status ${badge(v.verificationStatus)}</p><p>${esc(v.aiSummary || '')}</p>${ul('Missing fields', v.missingFields)}${ul('Issues', v.issues)}${ul('Warnings', v.warnings)}<p class="mt">AI assists; official verification remains with the institution.${v.officerDecision ? ' Officer decision: ' + esc(human(v.officerDecision)) + '.' : ''}</p><button class="btn o" onclick="closeModal()">Close</button>`);
});

// ===== review & submit =====
LOAD.apply = () => load('apply', async () => { const a = await ensureApp(); if (!a) return { none: 1 }; const [app, req] = await Promise.all([api.app(a.id), api.requiredDocs(a.id)]); S.app = app; return { app, req }; });
V.apply = () => W('apply', d => {
  if (d.none) return `<h1>Loan Application</h1>${noApp()}`;
  const a = d.app, ed = ['DRAFT', 'PENDING_DOCUMENTS'].includes(a.status), more = a.status == 'ADDITIONAL_INFORMATION_REQUIRED';
  return `<h1>Review & Submit</h1><div class="card" style="max-width:640px"><p><b>${esc(a.applicationNumber)}</b> ${badge(a.status)}</p><p>Scheme: <b>${esc(a.schemeName || 'Not selected yet')}</b></p><label class="mt">Amount requested (₹)</label><input id="amt2" type="number" min="1" value="${esc(a.amountRequested)}" ${ed ? '' : 'disabled'}><h3 style="margin-top:14px">Documents</h3>${d.req.map(r => `<p class="${r.uploaded ? 'ok' : ''}">${r.uploaded ? '✓' : r.mandatory ? '⚠' : '○'} ${esc(r.documentName)} ${r.mandatory ? '' : '<span class="mt">(optional)</span>'}</p>`).join('')}<p class="mt">By submitting you confirm the details are correct. The institution retains final approval authority.</p><div class="row" style="margin-top:16px"><button class="btn o" onclick="go('docs')">← Documents</button>${ed ? '<button class="btn g" onclick="doSubmit()">Submit Application</button>' : more ? '<button class="btn g" onclick="doResubmit()">Resubmit requested information</button>' : `<button class="btn" onclick="go('track')">Track status →</button>`}</div></div>`;
});
const doSubmit = guard(async () => {
  const amt = Number(val('amt2'));
  if (amt > 0 && amt !== Number(S.app.amountRequested)) S.app = await api.updateApp(S.app.id, { amountRequested: amt });
  S.app = await api.submit(S.app.id); go('done');
});
const doResubmit = guard(async () => { S.app = await api.resubmit(S.app.id); go('track'); });
V.done = () => `<div class="card" style="max-width:520px;margin:40px auto;text-align:center"><div style="font-size:60px">🎉</div><h2>Application Submitted Successfully</h2><p class="mt">Your application number</p><h1 style="color:var(--g)">${esc(S.app ? S.app.applicationNumber : '')}</h1><button class="btn g" onclick="go('track')">Track Status →</button></div>`;

// ===== applications list / tracking =====
LOAD.apps = () => load('apps', api.myApps);
V.apps = () => `<h1>My Applications</h1>${W('apps', l => l.map(a => `<div class="card" style="margin-top:14px"><b>${esc(a.applicationNumber)}</b> — ${esc(a.schemeName || 'No scheme selected yet')}<p>${fm(a.amountRequested)}${a.approvedAmount != null ? ' · approved ' + fm(a.approvedAmount) : ''} · ${badge(a.status)}</p><span class="mt">Created ${fd(a.createdAt)}${a.submittedAt ? ' · submitted ' + fd(a.submittedAt) : ''}</span><br><button class="btn s" onclick="openApp(${a.id})">${['DRAFT', 'PENDING_DOCUMENTS'].includes(a.status) ? 'Continue' : 'Track'}</button></div>`).join('') || '<p class="mt">No applications yet.</p>')}`;

LOAD.track = () => load('track', async () => { const a = await ensureApp(); if (!a) return { none: 1 }; const [app, tl, st] = await Promise.all([api.app(a.id), api.timeline(a.id), api.status(a.id)]); S.app = app; return { app, tl, st }; });
V.track = () => W('track', d => {
  if (d.none) return `<h1>Track Status</h1>${noApp('No application yet.')}`;
  const a = d.app;
  return `<h1>Application Tracking</h1><p class="mt">${esc(a.applicationNumber)} · ${esc(a.schemeName || 'No scheme yet')} · ${fm(a.amountRequested)}${a.approvedAmount != null ? ' · approved ' + fm(a.approvedAmount) : ''}</p>${a.status == 'ADDITIONAL_INFORMATION_REQUIRED' ? `<div class="card warn" style="margin:14px 0"><h3>Action Required</h3><p>${esc(d.st.message || 'The officer needs more information or documents.')}</p><button class="btn y" onclick="go('docs')">Upload Documents →</button></div>` : ''}${a.status == 'REJECTED' ? `<div class="card" style="margin:14px 0;background:var(--r)"><h3>Application rejected</h3><p>${esc(d.st.message || '')}</p></div>` : ''}<div class="two" style="margin-top:14px"><div class="card"><h3>Current status: ${badge(a.status)}</h3><div class="tl" style="margin-top:14px">${d.tl.map((e, i) => `<div class="${i == d.tl.length - 1 ? 'c' : 'd'}"><b>${esc(e.label)}</b><br><span class="mt">${esc(e.description || '')} · ${fd(e.at)}</span></div>`).join('') || '<p class="mt">No events yet.</p>'}</div>${a.status == 'APPROVED' ? '<button class="btn g" onclick="go(\'offer\')">View Loan Offer →</button>' : ''}${['DRAFT', 'PENDING_DOCUMENTS'].includes(a.status) ? `<button class="btn g" onclick="openApp(${a.id})">Continue application →</button>` : ''}</div><div class="card"><h3>Status message</h3><p class="mt">${esc(d.st.message || '—')}</p></div></div>`;
});

// ===== loan offer =====
LOAD.offer = () => S.app ? load('offer', () => api.offer(S.app.id)) : R();
V.offer = () => !S.app ? noApp() : `<h1>Loan Offer</h1>${W('offer', o => `<div class="card" style="max-width:600px;margin-top:14px"><h3>${esc(o.schemeName)}</h3><p class="mt">${esc(o.applicationNumber)}</p><div class="grid"><div class="card sc" style="background:var(--gl)"><b>${fm(o.approvedAmount)}</b>Approved amount</div><div class="card sc" style="background:var(--b)"><b>${esc(o.interestRate)}%</b>Interest rate</div></div><p>Requested: <b>${fm(o.amountRequested)}</b> · Tenure: <b>${esc(o.tenureMonths)} months</b></p><p>Estimated EMI: <b>${fm(o.estimatedEmi)}</b> · Total interest: <b>${fm(o.totalInterest)}</b> · Total repayment: <b>${fm(o.totalRepayment)}</b></p>${o.accepted ? `<p class="ok">✓ Accepted on ${fd(o.acceptedAt)}. Awaiting (simulated) disbursement by the loan officer.</p>` : '<button class="btn g" onclick="acceptOffer()">Accept Loan Offer</button>'}<p class="mt">${esc(o.notice)}</p></div>`)}`;
const acceptOffer = guard(async () => { await api.acceptOffer(S.app.id); go('offer'); });

// ===== loan dashboard =====
LOAD.loan = () => load('loan', async () => {
  const [loans, apps] = await Promise.all([api.loans(), api.myApps()]);
  const sel = loans.find(l => l.id == S.loan) || loans[0];
  if (!sel) return { loans, apps, sel: null };
  S.loan = sel.id;
  const [schedule, repay] = await Promise.all([api.schedule(sel.id), api.repayments(sel.id)]);
  return { loans, apps, sel, schedule, repay };
});
V.loan = () => `<h1>Loan Dashboard</h1>${W('loan', d => {
  const approvedApps = d.apps.filter(a => a.status == 'APPROVED');
  if (!d.sel) return `<div class="card" style="margin-top:14px">Your loan dashboard becomes available after an approved loan is accepted and disbursed (simulated) by an officer.</div>${approvedApps.map(a => `<div class="card" style="margin-top:12px"><b>${esc(a.applicationNumber)}</b> is approved for ${fm(a.approvedAmount)}. <button class="btn s g" onclick="go('offer',{app:{id:${a.id},applicationNumber:'${esc(a.applicationNumber)}'}})">View offer</button></div>`).join('')}`;
  const l = d.sel, done = l.loanStatus == 'COMPLETED';
  return `${d.loans.length > 1 ? `<div class="chips">${d.loans.map(x => `<span class="chip ${x.id == l.id ? 'on' : ''}" onclick="S.loan=${x.id};go('loan')">${esc(x.applicationNumber)}</span>`).join('')}</div>` : ''}<div class="grid"><div class="card sc" style="background:var(--gl)"><b>${fm(l.approvedAmount)}</b>Approved amount</div><div class="card sc" style="background:var(--b)"><b>${fm(l.disbursedAmount)}</b>Disbursed (simulated)</div><div class="card sc" style="background:var(--r)"><b>${fm(l.outstandingPrincipal)}</b>Outstanding principal</div><div class="card sc" style="background:var(--o)"><b>${l.nextEmiAmount != null ? fm(l.nextEmiAmount) : '—'}</b>Next EMI · ${fd(l.nextEmiDate)}</div></div>
<div class="two"><div class="card"><h3>${esc(l.schemeName)} ${badge(l.loanStatus)}</h3><p>EMI ${fm(l.emiAmount)} · Rate ${esc(l.interestRate)}% · Tenure ${esc(l.tenureMonths)} months</p><p>Total repayment ${fm(l.totalRepayment)} · Total interest ${fm(l.totalInterest)}</p><p>Repaid ${fm(l.totalAmountRepaid)} · Remaining payable ${fm(l.remainingAmount)}</p><p>Installments: ${l.paidInstallments} paid / ${l.totalInstallments} total · ${l.emisRemaining} remaining</p><p>Started ${fd(l.loanStartDate)} · Maturity ${fd(l.maturityDate)}</p><p class="mt">${esc(l.notice)}</p></div>
<div class="card"><h3>Record a repayment <span class="st">Prototype / Simulated Payment</span></h3>${done ? '<p class="ok">✓ Loan fully repaid.</p>' : `<p class="mt">No real money is processed. Only installments that are due or overdue can be paid.</p><label class="mt">Amount (₹)</label><input id="pa" type="number" step="0.01" min="0.01" value="${l.nextEmiAmount != null ? l.nextEmiAmount : ''}"><label class="mt">Payment date</label><input id="pd" type="date" value="${today()}" max="${today()}"><label class="mt">Method</label><select id="pm">${['UPI', 'NET_BANKING', 'CARD', 'CASH', 'OTHER'].map(m => `<option>${m}</option>`).join('')}</select><button class="btn g" style="margin-top:8px" onclick="doRepay(${l.id})">Record simulated payment</button>`}</div></div>
<div class="two" style="margin-top:14px"><div class="card" style="overflow:auto"><h3>Repayment history</h3><table><tr><th>Date</th><th>Ref</th><th>Amount</th><th>Principal</th><th>Interest</th><th>Method</th></tr>${d.repay.map(r => `<tr><td>${fd(r.paymentDate)}${r.latest ? ' <span class="st Approved">Latest</span>' : ''}</td><td>${esc(r.paymentReference)}</td><td>${fm(r.amount)}</td><td>${fm(r.principalComponent)}</td><td>${fm(r.interestComponent)}</td><td>${esc(human(r.paymentMethod))}</td></tr>`).join('') || '<tr><td colspan=6 class="mt">No repayments yet.</td></tr>'}</table></div>
<div class="card" style="overflow:auto"><h3>EMI schedule</h3><table><tr><th>#</th><th>Due</th><th>EMI</th><th>Principal</th><th>Interest</th><th>Balance</th><th>Status</th></tr>${d.schedule.map(s => `<tr><td>${s.installmentNumber}</td><td>${fd(s.dueDate)}</td><td>${fm(s.emiAmount)}</td><td>${fm(s.principalComponent)}</td><td>${fm(s.interestComponent)}</td><td>${fm(s.remainingPrincipal)}</td><td>${badge(s.status)}</td></tr>`).join('')}</table></div></div>`;
})}`;
const doRepay = guard(async id => {
  await api.repay(id, { amount: Number(val('pa')), paymentDate: val('pd'), paymentMethod: val('pm') });
  go('loan');
});

// ===== notifications =====
LOAD.notif = () => load('notif', api.notifications);
V.notif = () => `<div class="row" style="justify-content:space-between"><h1>Notifications</h1><button class="btn o s" onclick="readAll()">Mark all as read</button></div>${W('notif', l => l.map(n => `<div class="card" style="margin-top:10px;${n.read ? '' : 'border-left:4px solid var(--g)'}"><b>🔔 ${esc(n.title)}</b> ${n.read ? '' : '<span class="st">New</span>'}<p>${esc(n.message)}</p><span class="mt">${fd(n.createdAt)}</span> ${n.read ? '' : `<button class="btn s o" onclick="readOne(${n.id})">Mark as read</button>`}</div>`).join('') || '<p class="mt">No notifications yet.</p>')}`;
const readOne = guard(async id => { await api.markRead(id); go('notif'); });
const readAll = guard(async () => { await api.markAllRead(); go('notif'); });

// ===== profile =====
LOAD.prof = () => load('prof', api.me);
V.prof = () => `<h1>Profile</h1>${W('prof', u => `<div class="card" style="margin-top:14px;max-width:520px"><div class="av" style="width:60px;height:60px">${esc((u.fullName || 'U')[0])}</div><p class="mt">Role: ${esc(human(u.role))} · Member since ${fd(u.createdAt)}</p><label class="mt">Full name</label><input id="p_n" value="${esc(u.fullName)}"><label class="mt">Email</label><input id="p_e" type="email" value="${esc(u.email)}"><label class="mt">Phone</label><input id="p_p" value="${esc(u.phone)}"><label class="mt">Date of birth</label><input id="p_d" type="date" value="${esc(u.dateOfBirth || '')}"><label class="mt">Address</label><input id="p_a" value="${esc(u.address || '')}"><label class="mt">Employment type</label><select id="p_t">${EMP.map(e => `<option value="${e}" ${e == u.employmentType ? 'selected' : ''}>${human(e)}</option>`).join('')}</select><button class="btn g" style="margin-top:10px" onclick="saveProfile()">Save changes</button></div>`)}`;
const saveProfile = guard(async () => {
  const u = await api.updateMe({ fullName: val('p_n').trim(), email: val('p_e').trim(), phone: val('p_p').trim(), dateOfBirth: val('p_d'), address: val('p_a').trim(), employmentType: val('p_t') });
  S.user.fullName = u.fullName; const a = Auth.get(); if (a) { a.fullName = u.fullName; Auth.set(a); }
  go('prof'); toast('Profile updated.');
});

// ===== nearby institutions =====
S.nb = { lat: '', lng: '', r: 25, cat: '', res: null, msg: '' };
V.near = () => { const n = S.nb; return `<h1>Nearby Institutions</h1><p class="mt">Participating banks and financial institutions (prototype/configured data) near you.</p><div class="card" style="max-width:640px;margin:14px 0"><div class="row"><button class="btn g s" onclick="useLocation()">📍 Use my location</button><span class="mt">or enter coordinates</span></div><div class="row" style="margin-top:8px"><input id="nb_lat" placeholder="Latitude" value="${esc(n.lat)}"><input id="nb_lng" placeholder="Longitude" value="${esc(n.lng)}"></div><div class="row"><input id="nb_r" type="number" min="1" max="500" value="${esc(n.r)}" style="max-width:120px"><select id="nb_c" style="max-width:220px"><option value="">All categories</option>${[
  'EDUCATION',
  'MICRO_FINANCE',
  'TERM_LOAN',
  'BUSINESS_LOAN',
  'AGRICULTURE_LOAN',
  'STREET_VENDOR_LOAN',
  'SOCIAL_WELFARE_LOAN',
  'ARTISAN_LOAN',
  'DAIRY_ANIMAL_HUSBANDRY_LOAN',
  'HOUSING_LOAN'
].map(c => `<option value="${c}" ${n.cat == c ? 'selected' : ''}>${human(c)}</option>`).join('')}</select><button class="btn" onclick="searchNearby()">Search (km radius)</button></div>${n.msg ? `<p class="err">${esc(n.msg)}</p>` : ''}</div>${n.res ? (n.res.map(i => `<div class="card" style="margin-top:10px">🏦 <b>${esc(i.name)}</b> <span class="st">${esc(human(i.institutionType))}</span> · ${i.distanceKm} km<p class="mt">${esc(i.address || '')} ${esc(i.city || '')}${i.state ? ', ' + esc(i.state) : ''} · (${esc(i.latitude)}, ${esc(i.longitude)})</p><p>${i.contactPhone ? '📞 ' + esc(i.contactPhone) : ''} ${i.contactEmail ? '✉ ' + esc(i.contactEmail) : ''}</p><p class="mt">Supports: ${(i.supportedCategories || []).map(human).join(', ') || '—'}</p></div>`).join('') || '<div class="card mt">No institutions found within this radius.</div>') : ''}`; };
const useLocation = () => {
  if (!navigator.geolocation) { S.nb.msg = 'Location is not available in this browser. Enter coordinates manually.'; return R(); }
  navigator.geolocation.getCurrentPosition(p => { S.nb.lat = p.coords.latitude.toFixed(5); S.nb.lng = p.coords.longitude.toFixed(5); S.nb.msg = ''; R(); searchNearby(); },
    () => { S.nb.msg = 'Location access was denied. You can enter coordinates manually instead.'; R(); });
};
const searchNearby = guard(async () => {
  const n = S.nb; n.lat = val('nb_lat').trim(); n.lng = val('nb_lng').trim(); n.r = val('nb_r'); n.cat = val('nb_c');
  if (n.lat === '' || n.lng === '') { n.msg = 'Please provide your location (use the button or enter latitude and longitude).'; return R(); }
  n.msg = ''; n.res = await api.nearby({ latitude: n.lat, longitude: n.lng, radiusKm: n.r, category: n.cat, limit: 20 }); R();
});

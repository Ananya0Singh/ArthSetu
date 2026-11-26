const land = () => `<nav class="top">${Logo()}<div><a onclick="R()">Home</a><a onclick="S.screen='auth';R()">Loans</a><a onclick="document.getElementById('f').scrollIntoView({behavior:'smooth'})">How It Works</a><a onclick="document.getElementById('f').scrollIntoView({behavior:'smooth'})">About</a><button class="btn" onclick="S.screen='auth';R()">Login</button></div></nav><section class="hero"><div><h1>Your Bridge to the Right <span>Loan Opportunities</span></h1><p>ArthSetu helps you discover, understand, apply for, and track the right loan — all in one place.</p><div class="row" style="margin-top:20px"><button class="btn" onclick="S.screen='auth';R()">Get Started →</button><button class="btn o" onclick="document.getElementById('f').scrollIntoView({behavior:'smooth'})">Learn More</button></div></div><div class="vis"><div class="blob">🧑‍🌾</div><div class="fl" style="top:0;left:20%"><b>🌱</b>Micro Finance</div><div class="fl" style="top:30px;right:5%;animation-delay:.5s"><b>🎓</b>Education Loans</div><div class="fl" style="top:150px;right:-2%;animation-delay:1s"><b>🏪</b>Business Loans</div><div class="fl" style="top:270px;right:8%;animation-delay:1.5s"><b>💼</b>Term Loans</div></div></section><section class="feat" id="f">${[['🔍', 'Explore Loans', 'Find loan options matching your requirements.', 'var(--b)'], ['📝', 'Simple Application', 'Apply through a guided process.', 'var(--o)'], ['✅', 'Track Status', 'Monitor your application and loan status.', 'var(--gl)'], ['👥', 'Get Support', 'Receive assistance throughout the journey.', '#efe8ff']].map(f => `<div><div class="ic" style="background:${f[3]}">${f[0]}</div><b>${f[1]}</b><p class="mt">${f[2]}</p></div>`).join('')}</section>`;

// Login role choices: [internal role used by the app, label, icon, hint]. The selection is only a claim to be
// checked against the role the backend returns; it never grants access by itself.
const LOGIN_ROLES = [['Applicant', 'Applicant', '🧑‍🌾', 'Apply for and track loans'], ['Admin', 'Admin', '🛡️', 'Manage schemes, officers and applications'], ['Loan Officer', 'Bank Officer', '🏦', 'Review applications and documents']];
const roleLabel = r => (LOGIN_ROLES.find(x => x[0] == r) || [])[1] || r;
const pickRole = r => { S.lrole = r; S.err = ''; S.showPw = 0; R(); };
const togglePw = () => { S.lpw = val('a_pw'); S.lemail = val('a_email'); S.showPw = !S.showPw; R(); const e = document.getElementById('a_pw'); if (e) e.focus(); };
const EMP = ['SALARIED', 'SELF_EMPLOYED', 'BUSINESS_OWNER', 'STUDENT', 'OTHER'];
const auth = () => {
  const t = S.auth, reg = t == 'Register';
  const fld = (id, ph, type = 'text') => `<input id="${id}" type="${type}" placeholder="${ph}">`;
  return `<nav class="top">${Logo()}<a onclick="S.screen='land';R()" style="cursor:pointer">← Home</a></nav><div class="fm"><div class="card"><div class="chips">${['Login', 'Register'].map(x => `<span class="chip ${t == x ? 'on' : ''}" onclick="S.auth='${x}';S.err='';S.msg='';R()">${x}</span>`).join('')}</div>${!reg ? `<p class="mt" id="lr">Login as</p><div class="row" role="radiogroup" aria-label="Login as" style="flex-wrap:wrap;gap:8px">${LOGIN_ROLES.map(x => `<div role="radio" tabindex="0" aria-checked="${S.lrole == x[0]}" class="chip ${S.lrole == x[0] ? 'on' : ''}" style="flex:1;min-width:120px;text-align:center" onclick="pickRole('${x[0]}')" onkeydown="if(event.key=='Enter'||event.key==' '){event.preventDefault();pickRole('${x[0]}')}">${x[2]} <b>${x[1]}</b><br><small>${x[3]}</small></div>`).join('')}</div>` : ''}${S.msg ? `<p class="suc">${esc(S.msg)}</p>` : ''}${S.err ? `<p class="err">${esc(S.err)}</p>` : ''}${!reg && !S.lrole ? '<p class="mt" style="margin-top:14px">Select how you want to log in to continue.</p>' : ''}${reg || S.lrole ? `${reg ? fld('r_name', 'Full name') + fld('r_phone', 'Phone (10 digits)', 'tel') : ''}<input id="a_email" type="email" autocomplete="username" placeholder="${reg ? 'Email' : 'Email (' + esc(roleLabel(S.lrole)) + ' login)'}" value="${reg ? '' : esc(S.lemail || '')}"><div style="position:relative"><input id="a_pw" type="${!reg && S.showPw ? 'text' : 'password'}" autocomplete="${reg ? 'new-password' : 'current-password'}" placeholder="Password" value="${reg ? '' : esc(S.lpw || '')}" onkeydown="if(event.key=='Enter'&&!${reg})doLogin()">${!reg ? `<button type="button" class="btn s o" style="position:absolute;right:6px;top:6px" aria-label="${S.showPw ? 'Hide' : 'Show'} password" onclick="togglePw()">${S.showPw ? 'Hide' : 'Show'}</button>` : ''}</div>` : ''}${reg ? `<p class="mt">At least 8 characters with upper & lower case, a digit and a special character.</p><label class="mt">Date of birth</label>${fld('r_dob', '', 'date')}${fld('r_addr', 'Address')}<label class="mt">Employment type</label><select id="r_emp">${EMP.map(e => `<option value="${e}">${human(e)}</option>`).join('')}</select>` : ''}${reg || S.lrole ? `<button class="btn" style="width:100%;margin-top:10px" ${S.busy ? 'disabled' : ''} onclick="${reg ? 'doRegister()' : 'doLogin()'}">${reg ? 'Create account' : S.busy ? 'Logging in…' : 'Login as ' + esc(roleLabel(S.lrole))}</button>` : ''}${reg ? '<p class="mt">Registration creates applicant accounts only. Admin and Bank Officer accounts are created by an administrator.</p>' : ''}</div></div>`;
};

const doLogin = async () => {
  if (S.busy) return;
  S.err = ''; S.msg = '';
  const email = val('a_email').trim(), password = val('a_pw');
  S.lemail = email; S.lpw = '';
  if (!S.lrole) { S.err = 'Please select how you want to log in.'; return R(); }
  if (!email || !password) { S.err = 'Please enter your email and password.'; return R(); }
  S.busy = 1; R();
  try {
    const r = await api.login({ email, password });       // backend verifies the credentials (BCrypt) and issues the JWT
    const role = normRole(r.role);                         // the role comes from the backend, never from the selection
    if (!role) { S.err = 'Your account role is not supported by this application.'; }
    else if (role !== S.lrole) { S.err = 'This account does not have the selected role. Please choose the correct login option.'; }
    else {
      Auth.set({ token: r.token, userId: r.userId, fullName: r.fullName, role: r.role });
      S.user = { token: r.token, userId: r.userId, fullName: r.fullName, role };
      S.lemail = ''; S.lrole = null; S.showPw = 0; S.busy = 0;
      return go(HOME[role]);
    }
  } catch (e) { S.err = e.message; }
  S.busy = 0; R();   // nothing is stored on a rejected login
};

const doRegister = guard(async () => {
  S.err = ''; S.msg = '';
  const body = {
    fullName: val('r_name').trim(), email: val('a_email').trim(), phone: val('r_phone').trim(), password: val('a_pw'),
    dateOfBirth: val('r_dob'), address: val('r_addr').trim(), employmentType: val('r_emp')
  };
  try {
    await api.register(body);
    S.auth = 'Login'; S.msg = 'Registration successful. Please log in.'; R();
  } catch (e) { S.err = e.message; R(); }
});

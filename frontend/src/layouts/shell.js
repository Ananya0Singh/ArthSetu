const Logo = () => `<div class="logo" onclick="S.user?0:go('land')"><svg width="38" height="34" viewBox="0 0 38 34"><rect x="2" y="20" width="7" height="12" fill="#0b3a6b"/><rect x="12" y="14" width="7" height="18" fill="#0b3a6b"/><rect x="22" y="8" width="7" height="24" fill="#0b3a6b"/><path d="M2 16 14 8l7 4 14-10" stroke="#f08a1c" stroke-width="4" fill="none"/></svg><div>ArthSetu<small>BRIDGING OPPORTUNITIES</small></div></div>`;

function R() {
  let h;
  if (!S.booted) h = '<div class="fm"><div class="card">Loading ArthSetu…</div></div>';
  else if (!S.user) h = S.screen == 'auth' ? auth() : land();
  else {
    const role = S.user.role, M = MENU[role], sc = S.screen;
    const body = allowed(role, sc) && V[sc]
      ? V[sc]()
      : `<div class="card warn"><h3>Access denied</h3><p>You do not have access to this page.</p><button class="btn s" onclick="go('${HOME[role]}')">Go to my dashboard</button></div>`;
    h = `<div class="app"><aside class="side">${Logo()}${M.map(m => `<div class="mi ${act(m) ? 'on' : ''}" ${nav(m)}>${m[2]} ${m[1]}</div>`).join('')}<div class="mi" style="margin-top:auto" onclick="logout()">↩ Logout</div></aside><main class="main"><div class="mob">${M.map(m => `<div class="mi" ${nav(m)}>${m[2]}</div>`).join('')}</div><div class="bar">${role == 'Applicant' ? `<span onclick="go('notif')" style="cursor:pointer">🔔${S.unread ? ` <b class="st">${S.unread}</b>` : ''}</span>` : ''}<div class="av">${esc((S.user.fullName || role)[0])}</div><b>${esc(S.user.fullName)}${role == 'Applicant' ? '' : ' · ' + role}</b></div>${S.toast ? `<div class="card warn" style="margin-bottom:12px">${esc(S.toast)}</div>` : ''}${body}</main></div>${S.modal ? `<div class="ov" onclick="if(event.target==this)closeModal()"><div class="mdl">${S.modal}</div></div>` : ''}`;
  }
  $('#app').innerHTML = h;
  const ms = $('#ms'); if (ms) ms.scrollTop = 1e5;
}

// Startup: restore the saved session (if any) and validate it against the backend.
(async function boot() {
  const saved = Auth.get();
  if (saved && saved.token) {
    try {
      const me = await api.me();
      const role = normRole(me.role || saved.role);
      if (!role) throw new Error('Unknown role');
      S.user = { token: saved.token, userId: me.id, fullName: me.fullName, role };
      S.booted = true;
      go(HOME[role]);
      return;
    } catch (e) { Auth.clear(); }
  }
  S.booted = true;
  R();
})();

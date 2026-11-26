const MENU = {
  'Applicant': [['dash', 'Dashboard', '🏠'], ['chat', 'AI Loan Assistant', '🤖'], ['recs', 'Recommended Loans', '⭐'], ['all', 'All Loans', '📋'], ['apps', 'My Applications', '📄'], ['docs', 'Documents', '📎'], ['track', 'Track Status', '🕒'], ['loan', 'Loan Dashboard', '💰'], ['near', 'Nearby Institutions', '📍'], ['notif', 'Notifications', '🔔'], ['prof', 'Profile', '👤']],
  'Loan Officer': [['odash', 'Dashboard', '🏠'], ['olist', 'Applications', '📄', 'all'], ['olist', 'Pending Approvals', '⏳', 'pend'], ['olist', 'Approved Loans', '✅', 'appr'], ['olist', 'Rejected Applications', '❌', 'rej'], ['odisb', 'Disbursements', '💸'], ['oloans', 'Loan Accounts', '💰'], ['oprof', 'My Profile', '👤']],
  'Admin': [['adash', 'Dashboard', '🏠'], ['aloans', 'Loan Products', '💼'], ['aapps', 'Applications', '📄'], ['aoff', 'Officers', '👥'], ['ains', 'Institutions', '🏦'], ['aact', 'Activity', '📈'], ['aaudit', 'Audit Log', '🗂️']]
};
// screens reachable beyond the menu (detail / flow screens), per role
const EXTRA = {
  'Applicant': ['summary', 'detail', 'compare', 'apply', 'done', 'offer'],
  'Loan Officer': ['review', 'oloan'],
  'Admin': ['review']
};
const allowed = (role, screen) => !!role && (MENU[role].some(m => m[0] === screen) || EXTRA[role].includes(screen));
const nav = m => `onclick="go('${m[0]}',{tab:'${m[3] || ''}',pg:0,oq:'',os:''})"`;
const act = m => S.screen == m[0] && (!m[3] || (S.tab || 'all') == m[3]);

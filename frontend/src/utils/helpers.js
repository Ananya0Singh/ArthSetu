const $ = s => document.querySelector(s);
const esc = v => String(v === null || v === undefined ? '' : v).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fm = n => (n === null || n === undefined || n === '') ? '—' : '₹' + Number(n).toLocaleString('en-IN', { maximumFractionDigits: 2 });
const fd = d => { if (!d) return '—'; const x = new Date(d); return isNaN(x) ? esc(d) : x.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }); };
const today = () => new Date().toISOString().slice(0, 10);
const human = s => s ? String(s).replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase()) : '—';
// backend status -> existing badge style classes (Approved = green, Declined = red, Docs = blue, default = orange)
const GOOD = ['APPROVED', 'ACTIVE', 'PAID', 'VERIFIED', 'COMPLETED', 'PRE_VERIFIED', 'DISBURSED', 'CLOSED'];
const BAD = ['REJECTED', 'OVERDUE', 'NEEDS_REUPLOAD', 'REUPLOAD_REQUESTED', 'MISSED'];
const INFO = ['ADDITIONAL_INFORMATION_REQUIRED', 'PENDING_DOCUMENTS', 'REVIEW_REQUIRED', 'SUBMITTED'];
const badge = s => `<span class="st ${GOOD.includes(s) ? 'Approved' : BAD.includes(s) ? 'Declined' : INFO.includes(s) ? 'Docs' : ''}">${esc(human(s))}</span>`;

const TYPE_META = {
  EDUCATION_LOAN: {
    label: 'Education Loan',
    ic: '🎓',
    bg: 'var(--b)'
  },
  MICRO_FINANCE: {
    label: 'Micro Finance',
    ic: '🏪',
    bg: 'var(--r)'
  },
  TERM_LOAN: {
    label: 'Term Loan',
    ic: '💼',
    bg: 'var(--gl)'
  },
  BUSINESS_LOAN: {
    label: 'Business Loan',
    ic: '🏢',
    bg: 'var(--b)'
  },
  AGRICULTURE_LOAN: {
    label: 'Agriculture Loan',
    ic: '🌾',
    bg: 'var(--gl)'
  },
  STREET_VENDOR_LOAN: {
    label: 'Street Vendor Loan',
    ic: '🛒',
    bg: 'var(--r)'
  },
  SOCIAL_WELFARE_LOAN: {
    label: 'Social Welfare Loan',
    ic: '🤝',
    bg: 'var(--b)'
  },
  ARTISAN_LOAN: {
    label: 'Artisan Loan',
    ic: '🧵',
    bg: 'var(--gl)'
  },
  DAIRY_ANIMAL_HUSBANDRY_LOAN: {
    label: 'Dairy & Animal Husbandry Loan',
    ic: '🐄',
    bg: 'var(--r)'
  },
  HOUSING_LOAN: {
    label: 'Housing Loan',
    ic: '🏠',
    bg: 'var(--b)'
  }
};

const meta = t => TYPE_META[t] || {
  label: human(t),
  ic: '💼',
  bg: 'var(--b)'
};

const needs = (s, ...c) => c.includes(s);

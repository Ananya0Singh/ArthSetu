const MENU={Applicant:[['dash','Dashboard','🏠'],['chat','AI Loan Assistant','🤖'],['recs','Recommended Loans','⭐'],['all','All Loans','📋'],['apps','My Applications','📄'],['docs','Documents','📎'],['track','Track Status','🕒'],['loan','Loan Dashboard','💰'],['notif','Notifications','🔔'],['prof','Profile','👤']],
'Loan Officer':[['olist','Dashboard','🏠','all'],['olist','Applications','📄','all'],['olist','Pending Approvals','⏳','pend'],['olist','Approved Loans','✅','appr'],['olist','Rejected Applications','❌','rej'],['ostub','Users','👥','users'],['ostub','Reports','📊','rep']],
Admin:[['adash','Dashboard','🏠'],['ausers','Users','👥'],['aloans','Loan Products','💼'],['ains','Institutions','🏦'],['aapps','Applications','📄'],['aset','Settings','⚙️']]};
const nav=(m)=>`onclick="go('${m[0]}',{tab:'${m[3]||''}'})"`;
const act=m=>S.screen==m[0]&&(!m[3]||(S.tab||'all')==m[3])||(m[0]=='recs'&&S.screen=='detail'&&0);

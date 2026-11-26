const askNext=()=>{S.typing=1;S.cp[S.qi]=S.chat.length;R();setTimeout(()=>{S.typing=0;S.chat.push({r:'ai',t:S.flow[S.qi][1]});R()},800)};
const startChat=t=>{if(!t.trim())return;const p=svc.q.purpose(t);S.chat=[{r:'u',t}];S.flow=svc.q.flow(p);S.ans=[['Purpose',p+' Loan']];S.qi=0;S.cat=p;S.chat.push({r:'ai',t:'Sure! I can help you find suitable loan options. Let me ask you a few questions to understand your requirement.'});askNext()};
const answer=v=>{if(!v||!v.trim()||S.typing)return;S.chat.push({r:'u',t:v});S.ans.push([S.flow[S.qi][0],v]);S.qi++;if(S.qi<S.flow.length)askNext();else{S.typing=1;R();setTimeout(()=>{S.typing=0;go('summary')},700)}};
const back=()=>{if(S.qi<1||S.typing)return;S.qi--;S.chat.length=S.cp[S.qi];S.ans.pop();askNext()};
const proc=()=>{S.pr=0;go('proc');const t=setInterval(()=>{S.pr++;if(S.pr>4){clearInterval(t);go('recs')}else R()},700)};
const upd=(id)=>{S.sel=L.find(l=>l.id==id);svc.doc.init(S.sel)};
const tgl=(a,id)=>{const i=a.indexOf(id);i<0?a.push(id):a.splice(i,1);R()};

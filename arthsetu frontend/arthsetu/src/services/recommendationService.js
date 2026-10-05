// MOCK: replace with Spring Boot REST call
svc.rec={list:p=>L.filter(l=>l.on).map(l=>({...l,match:l.cat==p?l.m:Math.max(35,l.m-45)})).sort((a,b)=>b.match-a.match)};

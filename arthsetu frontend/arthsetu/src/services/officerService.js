// MOCK: replace with Spring Boot REST call
svc.off={set:(a,st,msg)=>{a.st=st;if(a.mine)S.notif.unshift({t:msg||'Your application is now: '+st})}};

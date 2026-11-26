// MOCK: replace with Spring Boot REST call
svc.doc={init:l=>{S.docs={};l.docs.forEach(d=>S.docs[d]=d=='Bank Statement'||/Business|Land/.test(d)?'missing':'ready')},
  up:d=>{S.docs[d]='uploaded';S.pc[d]=0;R();const t=setInterval(()=>{S.pc[d]++;if(S.pc[d]>=5){clearInterval(t);S.docs[d]='ready';if(S.app&&S.app.st=='Docs Required'&&d=='Bank Statement'){svc.off.set(S.app,'Under Review','Bank statement uploaded and sent for review.')}}R()},650)}};

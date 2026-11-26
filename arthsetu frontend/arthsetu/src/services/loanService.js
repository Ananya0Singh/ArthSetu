// MOCK: GET /api/loans
svc.loan={list:()=>L.filter(l=>l.on),get:id=>L.find(l=>l.id==id)};

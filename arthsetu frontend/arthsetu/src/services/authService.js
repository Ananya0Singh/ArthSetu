// MOCK: replace with Spring Boot REST call
svc.auth={login:r=>{S.role=r;S.screen={Applicant:'dash','Loan Officer':'olist',Admin:'adash'}[r]}};

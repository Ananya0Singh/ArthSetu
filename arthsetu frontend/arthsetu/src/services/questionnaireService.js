// MOCK: replace with Spring Boot REST call
svc.q={purpose:t=>{t=t.toLowerCase();return /farm|crop|kisan|agri/.test(t)?'Agriculture':/business|shop|startup|mudra/.test(t)?'Business':/house|home|flat|apartment/.test(t)?'Housing':'Education'},flow:p=>FLOWS[p]};

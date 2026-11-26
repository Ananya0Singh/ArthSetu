-- Seed data for ArthSetu Phase 2 (Loan Schemes + Application foundation).
-- Idempotent: safe to run on every application start against an existing schema.
--
-- IMPORTANT: the figures below (loan limits, interest rates, income caps,
-- moratorium periods) are DEMO/CONFIGURED VALUES for development and
-- testing only. They are loosely inspired by the problem statement's
-- examples and must NOT be presented to end users as official,
-- current government scheme terms.

INSERT IGNORE INTO loan_schemes
    (scheme_code, scheme_name, scheme_type, description,
     min_family_income, max_family_income,
     min_loan_amount, max_loan_amount,
     interest_rate, moratorium_months, active)
VALUES
    ('MICRO_FINANCE', 'Micro Finance Scheme', 'MICRO_FINANCE',
     'DEMO DATA — Concessional micro-credit for small-scale and first-time entrepreneurs. Figures are for development/testing only, not official scheme terms.',
     0, 300000,
     0, 140000,
     6.5, 3, true),

    ('TERM_LOAN', 'Term Loan', 'TERM_LOAN',
     'DEMO DATA — Term loan for business setup, expansion or equipment purchase. Figures are for development/testing only, not official scheme terms.',
     0, 1000000,
     50000, 5000000,
     8.0, 6, true),

    ('EDUCATION_LOAN_SCHEME', 'Educational Loan Scheme', 'EDUCATION_LOAN',
     'DEMO DATA — Concessional education loan covering tuition and related expenses. Figures are for development/testing only, not official scheme terms.',
     0, 800000,
     20000, 2000000,
     7.5, 12, true);

INSERT INTO required_documents (loan_scheme_id, document_name, mandatory)
SELECT ls.id, doc.name, doc.mandatory FROM loan_schemes ls
JOIN (
    SELECT 'PAN' AS name, true AS mandatory
    UNION ALL SELECT 'ID_PROOF', true
    UNION ALL SELECT 'ADDRESS_PROOF', true
    UNION ALL SELECT 'BANK_STATEMENT', false
) doc
WHERE ls.scheme_code = 'MICRO_FINANCE'
AND NOT EXISTS (
    SELECT 1 FROM required_documents rd WHERE rd.loan_scheme_id = ls.id AND rd.document_name = doc.name
);

INSERT INTO required_documents (loan_scheme_id, document_name, mandatory)
SELECT ls.id, doc.name, doc.mandatory FROM loan_schemes ls
JOIN (
    SELECT 'PAN' AS name, true AS mandatory
    UNION ALL SELECT 'ID_PROOF', true
    UNION ALL SELECT 'BUSINESS_REGISTRATION', true
    UNION ALL SELECT 'BANK_STATEMENT', true
    UNION ALL SELECT 'ITR', false
) doc
WHERE ls.scheme_code = 'TERM_LOAN'
AND NOT EXISTS (
    SELECT 1 FROM required_documents rd WHERE rd.loan_scheme_id = ls.id AND rd.document_name = doc.name
);

INSERT INTO required_documents (loan_scheme_id, document_name, mandatory)
SELECT ls.id, doc.name, doc.mandatory FROM loan_schemes ls
JOIN (
    SELECT 'ID_PROOF' AS name, true AS mandatory
    UNION ALL SELECT 'PAN', true
    UNION ALL SELECT 'ADMISSION_LETTER', true
    UNION ALL SELECT 'FEE_STRUCTURE', true
    UNION ALL SELECT 'ACADEMIC_RECORD', false
) doc
WHERE ls.scheme_code = 'EDUCATION_LOAN_SCHEME'
AND NOT EXISTS (
    SELECT 1 FROM required_documents rd WHERE rd.loan_scheme_id = ls.id AND rd.document_name = doc.name
);


-- Phase 8: conditional SC / caste certificate. Required only when the questionnaire answer
-- scStatus = true (the applicant is never asked again — the existing answer is reused).
INSERT INTO required_documents (loan_scheme_id, document_name, mandatory, required_when_answer_key, required_when_answer_value)
SELECT ls.id, 'CASTE_CERTIFICATE', true, 'scStatus', 'true' FROM loan_schemes ls
WHERE ls.scheme_code IN ('MICRO_FINANCE', 'TERM_LOAN', 'EDUCATION_LOAN_SCHEME')
AND NOT EXISTS (
    SELECT 1 FROM required_documents rd WHERE rd.loan_scheme_id = ls.id AND rd.document_name = 'CASTE_CERTIFICATE'
);

-- Phase 3: configured project-type / education-status eligibility lists.
-- Empty (unconfigured) means "no restriction" — the matching engine
-- skips that criterion entirely rather than scoring it as a failure.

INSERT INTO loan_scheme_project_types (loan_scheme_id, project_type)
SELECT ls.id, pt.project_type FROM loan_schemes ls
JOIN (
    SELECT 'SMALL_BUSINESS' AS project_type
    UNION ALL SELECT 'SELF_EMPLOYMENT'
) pt
WHERE ls.scheme_code = 'MICRO_FINANCE'
AND NOT EXISTS (
    SELECT 1 FROM loan_scheme_project_types x WHERE x.loan_scheme_id = ls.id AND x.project_type = pt.project_type
);

INSERT INTO loan_scheme_project_types (loan_scheme_id, project_type)
SELECT ls.id, pt.project_type FROM loan_schemes ls
JOIN (
    SELECT 'SMALL_BUSINESS' AS project_type
    UNION ALL SELECT 'BUSINESS_EXPANSION'
    UNION ALL SELECT 'EQUIPMENT_PURCHASE'
) pt
WHERE ls.scheme_code = 'TERM_LOAN'
AND NOT EXISTS (
    SELECT 1 FROM loan_scheme_project_types x WHERE x.loan_scheme_id = ls.id AND x.project_type = pt.project_type
);

INSERT INTO loan_scheme_project_types (loan_scheme_id, project_type)
SELECT ls.id, pt.project_type FROM loan_schemes ls
JOIN (
    SELECT 'EDUCATION' AS project_type
) pt
WHERE ls.scheme_code = 'EDUCATION_LOAN_SCHEME'
AND NOT EXISTS (
    SELECT 1 FROM loan_scheme_project_types x WHERE x.loan_scheme_id = ls.id AND x.project_type = pt.project_type
);

-- Education status is only meaningfully configured for the education
-- scheme; Micro Finance and Term Loan deliberately leave this
-- unconfigured (no restriction) since it isn't relevant to them.
INSERT INTO loan_scheme_education_statuses (loan_scheme_id, education_status)
SELECT ls.id, es.education_status FROM loan_schemes ls
JOIN (
    SELECT 'UNDERGRADUATE' AS education_status
    UNION ALL SELECT 'GRADUATE'
    UNION ALL SELECT 'POSTGRADUATE'
) es
WHERE ls.scheme_code = 'EDUCATION_LOAN_SCHEME'
AND NOT EXISTS (
    SELECT 1 FROM loan_scheme_education_statuses x WHERE x.loan_scheme_id = ls.id AND x.education_status = es.education_status
);

-- ============================================================
-- Phase 3 revision: dynamic questionnaire (QuestionDefinition).
-- Adding a new question — even for a brand-new category — means
-- adding rows here, never touching Java code.
-- ============================================================

-- ---- Common questions (category IS NULL) — asked of every applicant ----
INSERT INTO question_definitions (question_key, question_text, question_type, required, display_order, active, category)
SELECT src.question_key, src.question_text, src.question_type, src.required, src.display_order, true, NULL
FROM (
    SELECT 'purposeCategory' AS question_key, 'What do you need financial assistance for?' AS question_text, 'SELECT' AS question_type, true AS required, 1 AS display_order
    UNION ALL SELECT 'age', 'What is your age?', 'NUMBER', true, 2
    UNION ALL SELECT 'scStatus', 'Are you a member of the Scheduled Caste (SC) community?', 'BOOLEAN', true, 3
    UNION ALL SELECT 'casteCertificateAvailable', 'Do you have a valid caste certificate?', 'BOOLEAN', true, 4
    UNION ALL SELECT 'state', 'Which state do you live in?', 'TEXT', true, 5
    UNION ALL SELECT 'district', 'Which district do you live in?', 'TEXT', true, 6
    UNION ALL SELECT 'annualFamilyIncome', 'What is your annual family income (INR)?', 'DECIMAL', true, 7
    UNION ALL SELECT 'monthlyIncome', 'What is your monthly income (INR)?', 'DECIMAL', true, 8
    UNION ALL SELECT 'monthlyExpenses', 'What are your monthly expenses (INR)?', 'DECIMAL', true, 9
    UNION ALL SELECT 'existingEmi', 'What is your existing monthly EMI, if any? (enter 0 if none)', 'DECIMAL', true, 10
    UNION ALL SELECT 'existingLoans', 'Do you currently have any existing loans?', 'BOOLEAN', true, 11
    UNION ALL SELECT 'creditScore', 'What is your credit score, if known?', 'NUMBER', false, 12
    UNION ALL SELECT 'employmentType', 'What is your current employment type?', 'SELECT', true, 13
    UNION ALL SELECT 'employmentDurationMonths', 'How long (in months) have you been in your current employment or business?', 'NUMBER', true, 14
    UNION ALL SELECT 'preferredTenureMonths', 'What is your preferred repayment period (in months)?', 'NUMBER', true, 15
) src
WHERE NOT EXISTS (
    SELECT 1 FROM question_definitions qd WHERE qd.question_key = src.question_key AND qd.category IS NULL
);

-- ---- Conditional questions: category = 'EDUCATION' ----
INSERT INTO question_definitions (question_key, question_text, question_type, required, display_order, active, category)
SELECT src.question_key, src.question_text, src.question_type, src.required, src.display_order, true, 'EDUCATION'
FROM (
    SELECT 'educationLevel' AS question_key, 'What is your current or intended education level?' AS question_text, 'SELECT' AS question_type, true AS required, 1 AS display_order
    UNION ALL SELECT 'courseProgram', 'What course or program are you pursuing?', 'TEXT', true, 2
    UNION ALL SELECT 'institution', 'Which institution will you study at?', 'TEXT', true, 3
    UNION ALL SELECT 'courseFee', 'What is the total course fee (INR)?', 'DECIMAL', true, 4
) src
WHERE NOT EXISTS (
    SELECT 1 FROM question_definitions qd WHERE qd.question_key = src.question_key AND qd.category = 'EDUCATION'
);

-- ---- Conditional questions: category = 'MICRO_FINANCE' ----
INSERT INTO question_definitions (question_key, question_text, question_type, required, display_order, active, category)
SELECT src.question_key, src.question_text, src.question_type, src.required, src.display_order, true, 'MICRO_FINANCE'
FROM (
    SELECT 'businessType' AS question_key, 'What type of business do you run or plan to run?' AS question_text, 'TEXT' AS question_type, true AS required, 1 AS display_order
    UNION ALL SELECT 'projectType', 'What type of project is this?', 'SELECT', true, 2
    UNION ALL SELECT 'estimatedProjectCost', 'What is the estimated total project cost (INR)?', 'DECIMAL', true, 3
    UNION ALL SELECT 'businessExperienceMonths', 'How many months of business experience do you have?', 'NUMBER', true, 4
) src
WHERE NOT EXISTS (
    SELECT 1 FROM question_definitions qd WHERE qd.question_key = src.question_key AND qd.category = 'MICRO_FINANCE'
);

-- ---- Conditional questions: category = 'TERM_LOAN' ----
INSERT INTO question_definitions (question_key, question_text, question_type, required, display_order, active, category)
SELECT src.question_key, src.question_text, src.question_type, src.required, src.display_order, true, 'TERM_LOAN'
FROM (
    SELECT 'projectType' AS question_key, 'What type of project is this?' AS question_text, 'SELECT' AS question_type, true AS required, 1 AS display_order
    UNION ALL SELECT 'estimatedProjectCost', 'What is the estimated total project cost (INR)?', 'DECIMAL', true, 2
    UNION ALL SELECT 'expansionOrEquipmentDetails', 'Please describe the expansion or equipment purchase in more detail.', 'TEXT', false, 3
) src
WHERE NOT EXISTS (
    SELECT 1 FROM question_definitions qd WHERE qd.question_key = src.question_key AND qd.category = 'TERM_LOAN'
);

-- ---- Options for SELECT questions ----

INSERT INTO question_definition_options (question_definition_id, option_value, option_order)
SELECT qd.id, opt.option_value, opt.option_order FROM question_definitions qd
JOIN (
    SELECT 'EDUCATION' AS option_value, 0 AS option_order
    UNION ALL SELECT 'MICRO_FINANCE', 1
    UNION ALL SELECT 'TERM_LOAN', 2
) opt ON true
WHERE qd.question_key = 'purposeCategory' AND qd.category IS NULL
AND NOT EXISTS (
    SELECT 1 FROM question_definition_options qdo WHERE qdo.question_definition_id = qd.id
);

INSERT INTO question_definition_options (question_definition_id, option_value, option_order)
SELECT qd.id, opt.option_value, opt.option_order FROM question_definitions qd
JOIN (
    SELECT 'SALARIED' AS option_value, 0 AS option_order
    UNION ALL SELECT 'SELF_EMPLOYED', 1
    UNION ALL SELECT 'BUSINESS_OWNER', 2
    UNION ALL SELECT 'STUDENT', 3
    UNION ALL SELECT 'OTHER', 4
) opt ON true
WHERE qd.question_key = 'employmentType' AND qd.category IS NULL
AND NOT EXISTS (
    SELECT 1 FROM question_definition_options qdo WHERE qdo.question_definition_id = qd.id
);

INSERT INTO question_definition_options (question_definition_id, option_value, option_order)
SELECT qd.id, opt.option_value, opt.option_order FROM question_definitions qd
JOIN (
    SELECT 'SCHOOL' AS option_value, 0 AS option_order
    UNION ALL SELECT 'UNDERGRADUATE', 1
    UNION ALL SELECT 'GRADUATE', 2
    UNION ALL SELECT 'POSTGRADUATE', 3
    UNION ALL SELECT 'OTHER', 4
) opt ON true
WHERE qd.question_key = 'educationLevel' AND qd.category = 'EDUCATION'
AND NOT EXISTS (
    SELECT 1 FROM question_definition_options qdo WHERE qdo.question_definition_id = qd.id
);

INSERT INTO question_definition_options (question_definition_id, option_value, option_order)
SELECT qd.id, opt.option_value, opt.option_order FROM question_definitions qd
JOIN (
    SELECT 'SMALL_BUSINESS' AS option_value, 0 AS option_order
    UNION ALL SELECT 'SELF_EMPLOYMENT', 1
    UNION ALL SELECT 'OTHER', 2
) opt ON true
WHERE qd.question_key = 'projectType' AND qd.category = 'MICRO_FINANCE'
AND NOT EXISTS (
    SELECT 1 FROM question_definition_options qdo WHERE qdo.question_definition_id = qd.id
);

INSERT INTO question_definition_options (question_definition_id, option_value, option_order)
SELECT qd.id, opt.option_value, opt.option_order FROM question_definitions qd
JOIN (
    SELECT 'SMALL_BUSINESS' AS option_value, 0 AS option_order
    UNION ALL SELECT 'BUSINESS_EXPANSION', 1
    UNION ALL SELECT 'EQUIPMENT_PURCHASE', 2
    UNION ALL SELECT 'OTHER', 3
) opt ON true
WHERE qd.question_key = 'projectType' AND qd.category = 'TERM_LOAN'
AND NOT EXISTS (
    SELECT 1 FROM question_definition_options qdo WHERE qdo.question_definition_id = qd.id
);

-- ============================================================
-- Phase 5: demo institution + demo officer (dev/test only).
-- Officer login: officer@arthsetu.dev / Officer@123
-- ============================================================

INSERT INTO institutions (name, institution_type, registration_number, city, state, contact_email, active, created_at, updated_at)
SELECT 'ArthSetu Demo Financing Institution', 'NBFC', 'DEMO-REG-0001', 'Delhi', 'Delhi', 'contact@arthsetu-demo.example', true, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM institutions WHERE registration_number = 'DEMO-REG-0001');

INSERT INTO users (full_name, email, phone, password, date_of_birth, address, employment_type, role, created_at, updated_at)
SELECT 'Demo Loan Officer', 'officer@arthsetu.dev', '9000000001',
       '$2b$10$rm99uMGjsCHigrKPkj9cOORFjfeqPEqDe5UDIwGIOTO9tLJ1HSPdu',
       '1990-01-01', 'ArthSetu HQ', 'SALARIED', 'OFFICER', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email = 'officer@arthsetu.dev');

INSERT INTO loan_officers (user_id, institution_id, employee_id, designation, active, created_at, updated_at)
SELECT u.id, i.id, 'EMP-0001', 'Loan Officer', true, NOW(), NOW()
FROM users u, institutions i
WHERE u.email = 'officer@arthsetu.dev' AND i.registration_number = 'DEMO-REG-0001'
AND NOT EXISTS (SELECT 1 FROM loan_officers lo WHERE lo.employee_id = 'EMP-0001');

-- ============================================================
-- Phase 10: DEMO/MOCK institution locations for the nearby-institutions API (development/testing only;
-- not real branches, addresses or contact details).
-- ============================================================
UPDATE institutions SET latitude = 28.6139, longitude = 77.2090, address = 'DEMO - Connaught Place, New Delhi',
       contact_phone = '000-000-0001', supported_categories = 'EDUCATION,MICRO_FINANCE,TERM_LOAN'
WHERE registration_number = 'DEMO-REG-0001' AND latitude IS NULL;

INSERT INTO institutions (name, institution_type, registration_number, address, city, state, contact_phone, latitude, longitude, supported_categories, active, created_at, updated_at)
SELECT 'DEMO Bank Branch - Dwarka', 'BANK', 'DEMO-REG-0002', 'DEMO - Sector 10, Dwarka, New Delhi', 'Delhi', 'Delhi', '000-000-0002', 28.5823, 77.0500, 'EDUCATION,TERM_LOAN', true, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM institutions WHERE registration_number = 'DEMO-REG-0002');

INSERT INTO institutions (name, institution_type, registration_number, address, city, state, contact_phone, latitude, longitude, supported_categories, active, created_at, updated_at)
SELECT 'DEMO Microfinance Centre - Gurugram', 'MICROFINANCE_INSTITUTION', 'DEMO-REG-0003', 'DEMO - Sector 29, Gurugram', 'Gurugram', 'Haryana', '000-000-0003', 28.4595, 77.0266, 'MICRO_FINANCE', true, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM institutions WHERE registration_number = 'DEMO-REG-0003');

INSERT INTO institutions (name, institution_type, registration_number, address, city, state, contact_phone, latitude, longitude, supported_categories, active, created_at, updated_at)
SELECT 'DEMO NBFC Office - Noida', 'NBFC', 'DEMO-REG-0004', 'DEMO - Sector 18, Noida', 'Noida', 'Uttar Pradesh', '000-000-0004', 28.5700, 77.3219, 'MICRO_FINANCE,TERM_LOAN', true, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM institutions WHERE registration_number = 'DEMO-REG-0004');

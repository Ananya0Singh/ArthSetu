ArthSetu — AI-Powered Loan Assistance Platform
Bridging the gap between people and the right loan schemes.

ArthSetu is a web-based loan assistance platform designed to make it easier for applicants to discover potentially suitable government loan schemes, understand eligibility requirements, submit applications, provide supporting documents, and track application progress.

The platform combines structured eligibility rules with AI-assisted processing. AI is used to support requirement understanding and document review; scheme eligibility and application decisions remain subject to configured rules and authorized officer review.
Key Features
Applicant Portal
- Secure registration and login.
- Describe a financial requirement and complete a guided loan questionnaire.
- View potentially suitable loan schemes and their eligibility information.
- Review scheme details, including applicable loan limits, interest-rate notes and subsidy information where available.
- View a personalized document checklist and upload supporting documents.
- Track application status and review requests.
- View loan account information, EMI schedule and repayment status where those records have been created in the system.
  AI-Assisted Loan Assistance
- Natural-language processing of the applicant's stated requirement.
- AI-assisted support for understanding application information.
- Groq API integration for supported AI-assisted operations.
- AI-assisted document pre-checking where configured.
  AI output is advisory. It does not itself sanction a loan, guarantee eligibility, or replace an officer's decision.
  Questionnaire and Scheme Recommendations
- Guided questions collect details relevant to the applicant and loan purpose.
- Questions can be organized by loan category.
- Scheme recommendations use applicant responses and configured eligibility criteria.
- Recommendations help applicants identify relevant options; final eligibility is determined by the applicable scheme rules and lending institution.
  Document Upload and Review
- Upload supporting documents in the formats and size limits accepted by the application.
- OCR-based text extraction can be performed using Tesseract and Apache PDFBox, subject to configuration and file type.
- Officers can review submitted documents and request corrected or missing documents.
- Additional documents may be required depending on the applicant's answers and scheme requirements.
  Loan Officer Portal
  Authorized officers can:
- View assigned or available applications according to their access.
- Review applicant information and uploaded documents.
- Start an application review.
- Request document re-upload or additional information.
- Approve or reject an application, or leave it pending, according to the workflow.
  Admin Portal
  Authorized administrators can:
- Add and update loan scheme records.
- Activate or deactivate schemes.
- Manage loan products and relevant platform records.
- Assign officers and view administrative activity where supported by the application.
  Loan Tracking
- Application status tracking.
- Loan offer and loan account information where available.
- EMI schedule and remaining balance information.
- Repayment entries are simulated in the current prototype; the application does not transfer real money.
  Nearby Institution Discovery
  The current development data includes demonstration institution locations for Delhi NCR. These are sample records, not verified live bank-branch locations. Live map or bank integrations should not be assumed.
  How ArthSetu Works
  Applicant Registration / Login
  |
  v
  Describe Loan Requirement
  |
  v
  Complete Guided Questionnaire
  |
  v
  Eligibility Evaluation and Scheme Matching
  |
  v
  Review Recommended Schemes
  |
  v
  Select a Scheme and Apply
  |
  v
  Review Document Checklist and Give Consent
  |
  v
  Upload Required Documents
  |
  v
  OCR / AI-Assisted Preliminary Document Check
  |
  v
  Loan Officer Reviews Application and Documents
  |
  +------+------+
  |      |      |
  v      v      v
  Approve  Reject  Request More Documents
  |               |
  v               v
  Loan Offer       Applicant Resubmits
  |
  v
  Applicant Reviews / Accepts Offer
  |
  v
  Loan Dashboard and Repayment Tracking
  The workflow shown above describes the prototype's application process. Loan acceptance, disbursement and repayment functions are simulated and do not move real funds.
  Technology Stack
  Backend
- Java
- Spring Boot
- Spring Security
- Spring Data JPA / Hibernate
- REST APIs
- JWT-based authentication
- BCrypt password hashing
  Frontend
- HTML
- CSS
- JavaScript
- Existing ArthSetu frontend served as a static web application (no React/Vite framework is required by the current implementation).
  Database
- MySQL
  AI and Document Processing
- Groq API (optional; requires an API key)
- Large Language Model integration for supported assistance features
- Tesseract OCR (optional/configuration-dependent)
- Apache PDFBox
  Development Tools
- IntelliJ IDEA
- Visual Studio Code
- MySQL Workbench
- Postman
- Git
- GitHub
  System Architecture
  +---------------------------+
  |       Applicant           |
  |   Officer / Administrator |
  +-------------+-------------+
  |
  v
  +---------------------------+
  |     Web Frontend          |
  |       HTML / CSS / JS     |
  +-------------+-------------+
  |
  | HTTP / REST API
  v
  +---------------------------+
  |    Spring Boot Backend    |
  |                           |
  | Authentication & Roles    |
  | Applications & Workflow   |
  | Scheme Management         |
  | Recommendations           |
  | Document Processing      |
  | Loan / EMI Management     |
  +------+----------+---------+
  |          |
  v          v
  +-------------+  +----------------------+
  |    MySQL    |  | External / Local     |
  |  Database   |  | Supporting Services  |
  +-------------+  | Groq API (optional)  |
  | OCR tools (optional) |
  +----------------------+
  User Roles
  Customer / Applicant
- Register and log in.
- Enter loan requirements and answer questionnaire questions.
- View scheme recommendations and details.
- Submit loan applications.
- Upload and resubmit documents.
- Track application and loan information.
  Officer
- Access the officer portal.
- Review applications and applicant documents.
- Request missing or corrected documents.
- Update application decisions and status within the permitted workflow.
  Administrator
- Access administrative functions.
- Manage loan scheme records.
- Activate or deactivate schemes.
- Manage officer assignments and other supported administrative records.
  Registration creates a Customer account by design. Officer and Administrator access is controlled separately; there is no public self-registration flow for privileged roles.
  Project Structure
  The repository is organized into backend and frontend directories. The exact contents may change as development continues.
  ArthSetu/
  ├── backend/
  │   ├── src/
  │   │   ├── main/
  │   │   │   ├── java/
  │   │   │   └── resources/
  │   │   └── test/
  │   ├── pom.xml
  │   └── .env.example
  ├── frontend/
  │   ├── src/
  │   ├── config.js
  │   └── package.json
  └── README.md
  Prerequisites
- Java 21
- MySQL 8
- Node.js 18 or later (used to run the frontend development server)
- Optional: Groq API key for AI-assisted features
- Optional: Tesseract OCR installation if OCR is enabled
  Installation and Setup
1. Clone the Repository
   git clone https://github.com/Ananya0Singh/ArthSetu.git
   cd ArthSetu
2. Create the Database
   Create a MySQL database:
   CREATE DATABASE arthsetu CHARACTER SET utf8mb4;
   The backend uses Hibernate schema updates and loads configured seed data from data.sql on startup.
3. Configure Backend Environment Variables
   The backend reads configuration from environment variables. It does not automatically load a .env file. Set the variables in your terminal or IDE run configuration.

Example values:
DB_URL=jdbc:mysql://localhost:3306/arthsetu?useSSL=false&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=your_mysql_password
JWT_SECRET=your_long_random_secret
CORS_ALLOWED_ORIGINS=http://localhost:5173
GROQ_API_KEY=your_groq_api_key
OCR_ENABLED=false
GROQ_API_KEY is optional if AI features are not being used. Enable OCR only after configuring the required OCR dependencies.

Do not commit passwords, JWT secrets, API keys, or other credentials to GitHub. Keep real values out of source control.
4. Run the Backend
   From the backend directory:

Windows PowerShell
$env:DB_URL="jdbc:mysql://localhost:3306/arthsetu?useSSL=false&serverTimezone=UTC"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:JWT_SECRET="your_long_random_secret"
$env:CORS_ALLOWED_ORIGINS="http://localhost:5173"
.\mvnw.cmd spring-boot:run
Linux / macOS
export DB_URL="jdbc:mysql://localhost:3306/arthsetu?useSSL=false&serverTimezone=UTC"
export DB_USERNAME="root"
export DB_PASSWORD="your_mysql_password"
export JWT_SECRET="your_long_random_secret"
export CORS_ALLOWED_ORIGINS="http://localhost:5173"
./mvnw spring-boot:run
The backend normally runs at:
http://localhost:8080
The Maven wrapper downloads the configured Maven version on first use if necessary.
5. Run the Frontend
   From the frontend directory:
   npm install
   npm run dev
   The frontend development server normally runs at:
   http://localhost:5173
   The API base URL is configured in frontend/config.js (API_BASE_URL). The default is http://localhost:8080. If the frontend is served from a different origin, add that origin to CORS_ALLOWED_ORIGINS.
   Development Demo Notes
- The development seed data may include a demo officer account. Use the credentials documented in the local development setup, and change or remove demo credentials before any deployment.
- To create an Administrator account in the current development setup, register a user and update that user's role in the database. Public registration creates Customer accounts only.
- The nearby institution entries supplied in seed data are demonstration coordinates for Delhi NCR, not a directory of verified branches.
- Loan acceptance, disbursement and repayments are simulated. No real money is transferred and no bank payment gateway is connected.
- There is no legally binding electronic signature integration in the current prototype.
- AI and OCR functions are assistive and may require API keys, local software installation and configuration.
  Security Considerations
- Keep database credentials, JWT secrets and API keys outside the repository.
- Use HTTPS and secure deployment configuration before exposing the application publicly.
- Restrict privileged roles to authorized users.
- Validate uploaded files and enforce file size/type restrictions.
- Review AI-generated or OCR-extracted information before relying on it.
- Replace demo credentials and development configuration before deployment.
  Limitations
- The application is a prototype and is not connected to a real loan disbursement or repayment system.
- Loan approval is not guaranteed by a recommendation.
- Scheme terms may change and should be verified with the official scheme authority or lending institution.
- AI and OCR output may be incomplete or inaccurate and requires human review.
- Nearby institution data currently uses demonstration records rather than verified live branch data.
- Government portal, bank, payment gateway, live map, SMS and legally valid e-sign integrations should not be considered implemented unless separately added and tested.
  Future Scope
  Potential future improvements include:
- Multilingual and voice-based applicant assistance.
- More extensive and regularly verified central and state scheme coverage.
- Integration with official scheme and financial institution APIs, subject to availability and authorization.
- More advanced eligibility explanations and transparent recommendation scoring.
- Improved document verification and secure digital document handling.
- Verified map-based discovery of banks and service centres.
- Secure e-signature and payment integrations where legally and technically supported.
- A dedicated mobile application.
- Administrative analytics and reporting.
- Automated notifications through approved communication providers.
  Project Highlights
  One Platform. One Journey. Smarter Loan Access.

ArthSetu brings scheme discovery, guided applicant information collection, AI-assisted support, document submission, officer review and application tracking together in one platform. Its aim is to make the process of finding and applying for suitable financial assistance more understandable and accessible.
Developed By
Ananya Singh

Bachelor of Computer Applications (BCA)
Maharaja Surajmal Institute
License
This project is developed for educational and hackathon purposes.
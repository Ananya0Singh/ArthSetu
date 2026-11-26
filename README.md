<<<<<<< HEAD
# 🌉 ArthSetu — AI-Powered Loan Assistance Platform

> **Bridging the gap between people and the right loan schemes.**

ArthSetu is an **AI-powered loan assistance platform** designed to simplify the process of discovering, applying for, and managing suitable loan schemes.

Instead of manually searching through multiple schemes and understanding complicated eligibility criteria, users can describe their requirements in **natural language**, answer a personalized questionnaire, receive suitable loan recommendations, and proceed with document verification and loan processing through a single platform.

---

## 🚀 Key Features

### 🤖 AI-Powered Loan Recommendation

Users can describe their financial requirement in natural language. ArthSetu analyzes the user's information and recommends suitable loan schemes based on eligibility and requirements.

### 📝 Dynamic Questionnaire

The platform collects relevant information such as:

- Purpose of the loan
- Family/income details
- Employment information
- Education/business requirements
- Category and eligibility-related information
- Other scheme-specific requirements

The questionnaire can be customized according to the selected loan category.

### 🎯 Personalized Scheme Recommendations

ArthSetu provides users with suitable loan schemes along with their recommendation/eligibility percentage, helping users understand which options are most relevant to them.

### 📄 Document Checklist & Verification

Once the user selects a suitable scheme, ArthSetu provides a personalized document checklist.

The system can identify additional documents required based on the user's questionnaire responses and supports document verification using OCR.

### 🏦 Loan Officer Portal

Loan officers can:

- View submitted applications
- Review applicant information
- Check uploaded documents
- Request document re-upload
- Approve applications
- Reject applications
- Keep applications pending

### 💰 Loan Dashboard

Users can track their loan journey through a centralized dashboard, including:

- Application status
- Loan details
- EMI information
- Remaining loan amount
- Application progress

### 🗺️ Nearby Bank / Service Discovery

The platform is designed to help users locate relevant nearby banks or physical service channels using map-based integration.

### 🔐 Authentication & Authorization

ArthSetu provides secure user authentication and role-based access for different users such as:

- Applicants
- Loan Officers
- Administrators

### 👨‍💼 Admin Management

Administrators can manage loan schemes and maintain the platform's scheme database.

---

# 🔄 How ArthSetu Works

```text
User Registration / Login
          ↓
Describe Loan Requirement
          ↓
AI Understands Requirement
          ↓
Personalized Questionnaire
          ↓
Eligibility Analysis
          ↓
Loan Scheme Recommendations
          ↓
User Selects Suitable Scheme
          ↓
Document Consent
          ↓
Personalized Document Checklist
          ↓
Document Upload & OCR Verification
          ↓
Loan Officer Review
          ↓
Approve / Reject / Re-upload Request
          ↓
Loan Dashboard & Status Tracking
```

---

# 🧠 AI Integration

ArthSetu uses AI to make the loan discovery process more accessible and user-friendly.

The AI layer can be used for:

- Natural-language requirement understanding
- User requirement analysis
- Loan scheme recommendation
- Eligibility assistance
- Questionnaire generation
- Document information extraction
- Personalized assistance

The current implementation is designed to support integration with **Groq API** for AI-powered processing.

---

# 🛠️ Technology Stack

## Frontend

- **React.js**
- **Vite**
- **JavaScript / TypeScript**
- **Tailwind CSS**
- HTML5
- CSS3

## Backend

- **Java**
- **Spring Boot**
- **Spring Security**
- **Spring Data JPA**
- REST APIs

## Database

- **MySQL**

## AI

- **Groq API**
- Large Language Models for natural-language processing and recommendations

## Document Processing

- **OCR**
- Document validation and information extraction

## Authentication & Security

- Spring Security
- Role-Based Access Control
- Secure authentication and authorization

## Development Tools

- IntelliJ IDEA
- Visual Studio Code
- Git
- GitHub
- Postman

---

# 🏗️ System Architecture

```text
                    ┌────────────────────┐
                    │      User          │
                    └─────────┬──────────┘
                              │
                              ▼
                    ┌────────────────────┐
                    │   React Frontend   │
                    │   Vite + Tailwind  │
                    └─────────┬──────────┘
                              │
                         REST APIs
                              │
                              ▼
                    ┌────────────────────┐
                    │   Spring Boot      │
                    │      Backend       │
                    └──────┬─────┬───────┘
                           │     │
                ┌──────────┘     └──────────┐
                ▼                           ▼
        ┌───────────────┐           ┌───────────────┐
        │    MySQL      │           │   AI Service  │
        │   Database    │           │   Groq API    │
        └───────────────┘           └───────────────┘
                           │
                           ▼
                    ┌───────────────┐
                    │ OCR / Document│
                    │  Processing   │
                    └───────────────┘
```

---

# 👥 User Roles

### 👤 Applicant

Applicants can:

- Register and login
- Enter their loan requirements
- Complete questionnaires
- View recommended schemes
- Upload documents
- Track application status
- View loan information

### 🏦 Loan Officer

Loan officers can:

- View applications
- Review applicant details
- Verify documents
- Request re-upload
- Approve applications
- Reject applications
- Update application status

### 👨‍💼 Administrator

Administrators can:

- Manage loan schemes
- Add new schemes
- Remove schemes
- Manage platform information
- Monitor applications

---

# 📁 Project Structure

```text
ArthSetu/
│
├── frontend/
│   ├── src/
│   ├── public/
│   ├── package.json
│   └── vite.config.js
│
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
│   └── pom.xml
│
├── README.md
└── .gitignore
```

> The exact structure may vary depending on the current implementation.

---

# 🔐 Environment Variables

API keys and sensitive configuration should **not be committed to GitHub**.

Example:

```env
GROQ_API_KEY=your_api_key
DATABASE_URL=your_database_url
DATABASE_USERNAME=your_username
DATABASE_PASSWORD=your_password
```

Add sensitive files such as `.env` to `.gitignore`.

---

# ⚙️ Installation & Setup

## 1. Clone the Repository

```bash
git clone https://github.com/Ananya0Singh/ArthSetu.git
cd ArthSetu
```

## 2. Configure the Database

Create a MySQL database and configure the database credentials in the backend configuration.

## 3. Configure API Keys

Add the required AI/API credentials using environment variables.

## 4. Run the Backend

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
mvnw.cmd spring-boot:run
```

## 5. Run the Frontend

```bash
npm install
npm run dev
```

The frontend will normally be available at:

```text
http://localhost:5173
```

---

# 🎯 Future Scope

ArthSetu can be further enhanced with:

- Fully dynamic API-based questionnaires
- Multilingual voice-based interaction
- Advanced AI financial assistance
- Real-time bank/scheme APIs
- More sophisticated eligibility scoring
- Digital document verification
- E-signature integration
- Payment and loan disbursement integration
- Mobile application
- Advanced analytics for administrators
- Integration with government and financial institution APIs

---

# 🌟 USP

### **One Platform. One Journey. Smarter Loan Access.**

ArthSetu combines **AI-based recommendation, personalized questionnaires, document assistance, loan processing, and application tracking** into a single platform.

The goal is to make the loan application process **simpler, more transparent, personalized, and accessible** for users.

---

# 👩‍💻 Developed By

**Team Phonix**

Built as a technology solution for **Smart India Hackathon (SIH)**.

---

## 📜 License

This project is developed for educational and hackathon purposes.
=======
# ArthSetu — full-stack prototype

* `backend/`  Spring Boot 4 (Java 21), MySQL, JWT — Phases 1–10
* `frontend/` Existing ArthSetu UI (vanilla JS, no framework) wired to the REST API

ArthSetu is a **prototype**: disbursement, repayments and loan acceptance are simulated. No real money moves,
no payment gateway, no legally valid e-sign. AI (Groq/OCR) only assists; rules + officers decide.

## Prerequisites
Java 21, MySQL 8, Node 18+ (only to serve the static frontend). Optional: Groq API key, Tesseract (OCR).

## 1. Database
```sql
CREATE DATABASE arthsetu CHARACTER SET utf8mb4;
```
Tables are created automatically on first start (`ddl-auto=update`); seed data (schemes, questions, demo officer,
demo institutions) is loaded from `data.sql`.

## 2. Backend (http://localhost:8080)
The backend reads settings from **environment variables** (there is no `.env` loader — export them or set them in your IDE run configuration). See `backend/.env.example`.

Linux/macOS:
```bash
cd backend
export DB_URL="jdbc:mysql://localhost:3306/arthsetu?useSSL=false&serverTimezone=UTC"
export DB_USERNAME=root
export DB_PASSWORD=your_password
export JWT_SECRET="$(openssl rand -base64 48)"        # long random string
export CORS_ALLOWED_ORIGINS=http://localhost:5173       # frontend origin(s), comma separated
# optional: export GROQ_API_KEY=...   export OCR_ENABLED=false
./mvnw spring-boot:run
```
Windows PowerShell: use `$env:DB_URL="..."` etc., then `.\mvnw.cmd spring-boot:run`.
(`mvnw` is a small bootstrap that downloads Maven 3.9.9 on first use.)

Demo officer (development data only): `officer@arthsetu.dev` / `Officer@123`.
Create an admin by registering a user and changing its `role` to `ADMIN` in the `users` table
(registration always creates CUSTOMER accounts by design).

## 3. Frontend (http://localhost:5173)
```bash
cd frontend
npm install
npm run dev
```
API URL: edit `frontend/config.js` (`API_BASE_URL`, default `http://localhost:8080`). No secrets belong in the frontend.
If you serve the frontend from another origin, add it to `CORS_ALLOWED_ORIGINS`.

## 4. Try the flow
1. Register (password: 8+ chars with upper, lower, digit, special) → log in as the applicant.
2. AI Loan Assistant: describe your need + approximate amount → answer questions → Review → Find suitable loans → Apply.
3. Documents: upload each required file (PDF/JPG/PNG, ≤10 MB) → AI pre-check runs → Review & Submit.
4. Log in as the officer: open the application → Start review → verify documents (officer decision) → Approve (approved amount ≤ requested).
5. Applicant: Track Status → Loan Offer → Accept (prototype acceptance).
6. Officer: Simulated disbursement. Applicant: Loan Dashboard → record simulated repayments (only due installments).
7. Admin: manage loan products, assign officers, view activity.

## Notes
* Roles come from the backend (`CUSTOMER`→Applicant, `OFFICER`, `ADMIN`); the UI guards routes but the backend enforces authorization.
* A 401 clears the session and returns to login.
* Nearby institutions use demo coordinates from `data.sql` (Delhi NCR) — not real branches.
* This integration pass has not been fully tested; see the hand-over notes for known gaps.
>>>>>>> a40290b (Update ArthSetu project)

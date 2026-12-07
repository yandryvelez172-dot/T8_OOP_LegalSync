# LegalSync — Legal Case Management System (CodeLex)

Desktop legal case management system developed in Java Swing with MongoDB Atlas cloud persistence for **Torres Jiménez & Asociados Law Firm**.

LegalSync centralizes client records, judicial cases, deadlines, documents/evidences, billing and expenses, role-based access control (RBAC), audit logging, and official PDF/CSV reporting in a single desktop application.

## Team — CodeLex

- **Torres Ostin**
- **Ulcuango Josselyn**
- **Unda Mateo**
- **Velez Yandry**

**Course:** Object Oriented Programming  
**NRC:** 36862  
**Institution:** Universidad de las Fuerzas Armadas ESPE

## Key Features

- **Cloud Persistence (MongoDB Atlas):** Real-time synchronized startup splash screen enforcing cloud connectivity before login.
- **Security & RBAC:** SHA-256 password hashing, login attempt lockout, role-based permissions (`Director`, `Lawyer`, `Secretary`, `LegalAssistant`), and full audit trail (`AuditService`).
- **Case & Client Management:** End-to-end CRUD for clients, defendants, judicial cases, deadlines/hearings calendar, and linked case evidences.
- **Billing & Expense Tracking:** Per-case fee/expense tracking, payment status summaries, and account statements.
- **Official Reports & Exports:** Native Windows file dialogs (`FileDialog`), pure-Java PDF 1.4 generation, and UTF-8 BOM CSV exports with CSV Injection protection.

## Architecture

The project lives in `06Code/LegalSync/LegalSync` and follows a 5-package layered architecture under `ec.edu.espe.legalsync`:

- `exception` — Custom domain, validation, authentication, authorization, and persistence exceptions.
- `model` — Domain entities (`CaseFile`, `Client`, `Defendant`, `Deadline`, `Document`, `Evidence`, `Expense`, `User`, roles, enums).
- `service` — Business logic (`AuthenticationService`, `CaseService`, `ClientService`, `ReportService`, `AuditService`, `SearchEngine`, `LegalSyncService`).
- `utils` — MongoDB Atlas/JSON repositories, input validators, SHA-256 encryptor, PDF 1.4 and CSV exporters.
- `view` — Java Swing desktop UI (10 Matisse forms, custom dark/gold theme, animated splash screen, native save/open dialogs).

## Requirements & Setup

- **JDK:** Java 24
- **IDE / Build Tool:** Apache NetBeans / Apache Ant
- **Database:** MongoDB Atlas cluster

### Local Configuration

1. Copy the template configuration file:
   ```text
   06Code/LegalSync/LegalSync/config/mongo.properties.example
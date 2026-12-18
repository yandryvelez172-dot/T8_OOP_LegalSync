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

- **Cloud Persistence (MongoDB Atlas — 12 Collections):** Real-time synchronized startup splash screen (`LegalSyncSplashScreen`) enforcing cloud connectivity before login across `users`, `lawyers`, `legal_assistants`, `secretaries`, `clients`, `defendants`, `cases`, `expenses`, `deadlines`, `documents`, `evidences`, and `audit_log`.
- **Security & RBAC:** SHA-256 password hashing, 30-second anti-brute-force login lockout, 6-tier role-based permissions (`DIRECTOR`, `PARTNER`, `ASSOCIATE_LAWYER`, `JUNIOR_LAWYER`, `LEGAL_ASSISTANT`, `SECRETARY`), and full audit trail (`AuditService`).
- **Complete CRUD & Navigation:** End-to-end Create, Read, Update, and Delete workflows for clients, judicial cases (including multi-lawyer assignment), expenses, deadlines/hearings, and linked documents/evidences across **15 Swing screens** and **23 menu items**.
- **Billing & Expense Tracking:** Per-case fee/expense ledger, payment status summaries, and account statements.
- **Official Reports & Exports:** Native Windows/macOS file dialogs (`FileDialog`), pure-Java PDF 1.4 generation with corporate watermark, and UTF-8 BOM CSV exports with CSV Injection protection.

## Architecture (MVC / Layered Packages)

The project lives in `06Code/LegalSync/LegalSync` under `ec.edu.espe.legalsync`:

- `exception` — Custom domain, validation, authentication, authorization, and persistence exceptions.
- `model` — Domain entities (`CaseFile`, `CaseFileData`, `Client`, `Defendant`, `Deadline`, `Document`, `Evidence`, `Expense`, `AuditEntry`, `User`, `Lawyer`, `LegalAssistant`, `Secretary`, `Permissible`, enums).
- `service` — MVC Controller / Business logic (`LegalSyncService`, `AuthenticationService`, `CaseService`, `ClientService`, `ReportService`, `AuditService`, `SearchEngine`).
- `utils` — MongoDB Atlas (`MongoFileManager`, `MongoRepository`, `MongoConnectionManager`) & JSON (`JsonFileManager`) repositories, input validators, SHA-256 encryptor, PDF 1.4 and CSV exporters.
- `view` — Java Swing desktop UI (15 screens, 6 top menus with 23 items, dark/gold Palette A theme, animated splash screen).

## Project Deliverables

- **Use Case Diagram v2.0:** `04UMLDiagrams/01UseCases/LegalSync_UseCaseDiagram_v2.0.png`
- **Class Diagram v2.0:** `04UMLDiagrams/02ClassDiagram/Class Diagram/LegalSync_ClassDiagram_v2.0.png`
- **GUI Mockups (15 screens):** `03Documentation/MockupLegalSync.pdf`
- **Menu Design (23 items):** 6 top-level menus with keyboard shortcuts, separators, and cross-module navigation (`FrmLegalSync.java`, documented in `03Documentation/HW03_SRS_V3.0.pdf`)
- **SRS v3.0 & Product Backlog v3.0:** `03Documentation/HW03_SRS_V3.0.pdf` and `02Requirements/HW05_Requirement_V3.0.pdf`
- **Installers:** `07Installer/Windows/setup.exe` (Inno Setup 6) and `07Installer/MacOS/LegalSync-macOS/`

## Requirements & Setup

- **JDK:** Java 24
- **IDE / Build Tool:** Apache NetBeans / Apache Ant
- **Database:** MongoDB Atlas cluster

### Local Configuration

1. Copy the template configuration file:
   ```text
   06Code/LegalSync/LegalSync/config/mongo.properties.example -> 06Code/LegalSync/LegalSync/config/mongo.properties
   ```
   Alternatively, configure via the interactive dialog (`DlgMongoConfig`) which saves to `~/.legalsync/mongo.properties`, or set `LEGALSYNC_MONGO_URI`.
2. Build & run unit tests (12 JUnit 4 suites, 62 tests) in NetBeans or via Ant (`06Code/LegalSync/LegalSync/build.xml`).

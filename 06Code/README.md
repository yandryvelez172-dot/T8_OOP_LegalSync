# LegalSync — Source Code (`06Code/LegalSync/LegalSync`)

Java SE 24 desktop application built with Apache NetBeans Ant (`build.xml`) and Java Swing + MongoDB Atlas.

## Package Structure (`ec.edu.espe.legalsync`)

- `exception`: `LegalSyncException` hierarchy (`AuthenticationException`, `EntityNotFoundException`, `PersistenceException`, `UnauthorizedActionException`, `ValidationException`).
- `model`: Domain entities (`CaseFile`, `CaseFileData`, `Client`, `Defendant`, `Deadline`, `Document`, `Evidence`, `Expense`, `AuditEntry`, `User`, `Lawyer`, `LegalAssistant`, `Secretary`, `Permissible`, enums).
- `service`: Controller / service layer (`LegalSyncService` facade, `AuthenticationService`, `ClientService`, `CaseService`, `ReportService`, `AuditService`, `SearchEngine`).
- `utils`: `MongoFileManager` (12 collections), `MongoRepository<T>`, `MongoConnectionManager`, `JsonFileManager`, `JsonRepository<T>`, `CsvReportGenerator`, `PdfReportExporter`, `InputValidator`, `PasswordEncryptor`.
- `view`: 15 Swing screens (`LegalSyncSplashScreen` main class, `DlgMongoConfig`, `FrmLogin`, `FrmLegalSync`, `FrmUsers`, `FrmClients`, `FrmCases`, `FrmExpenses`, `FrmSchedule`, `FrmAttachments`, `FrmReportsAudit`, `SwingTheme`, `ExportDialogs`, `GuiStorageSession`).

## Configuration & Running

1. Copy `06Code/LegalSync/LegalSync/config/mongo.properties.example` to `06Code/LegalSync/LegalSync/config/mongo.properties` and set your MongoDB Atlas `mongodb.uri` (never commit `mongo.properties`).
2. Or launch the app and configure MongoDB Atlas directly through `DlgMongoConfig` (saved in `~/.legalsync/mongo.properties`).
3. Run `ec.edu.espe.legalsync.view.LegalSyncSplashScreen` from NetBeans or `dist/LegalSync.jar`.

## Unit Tests (`test/`)

Run the 12 JUnit 4 test suites (62 tests) from NetBeans (`Test Project`) or with JUnit 4 (`junit-4.13.2.jar`) against `build/test/classes`.

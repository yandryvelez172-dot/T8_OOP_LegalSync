package ec.edu.espe.legalsync.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Parameter object encapsulating all core judicial case fields for
 * registration and full updates, keeping service method signatures concise
 * (Clean Code parameter object pattern).
 *
 * @param docketNumber    official judicial docket code
 * @param title           case title
 * @param processClass    procedural class (e.g., Procedimiento Sumario)
 * @param category        legal branch
 * @param priority        case priority
 * @param status          current procedural state
 * @param judicialUnit    assigned judicial unit
 * @param openingDate     case opening date
 * @param client          associated client
 * @param assignedLawyers one or more active assigned lawyers
 * @param defendant       counterparty / defendant
 * @author CodeLex Team, ESPE
 */
public record CaseFileData(
        String docketNumber,
        String title,
        String processClass,
        LegalCategory category,
        Priority priority,
        CaseStatus status,
        String judicialUnit,
        LocalDate openingDate,
        Client client,
        List<Lawyer> assignedLawyers,
        Defendant defendant) {
}

package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.PersistenceException;
import ec.edu.espe.legalsync.model.CaseFile;
import java.nio.file.Path;
import java.util.List;

/**
 * Contract for exporting structured tabular reports and reading/importing
 * records in CSV format (SRS FR-009.3, NFR-003).
 *
 * @author CodeLex Team, ESPE
 */
public interface ReportExporter {

    Path exportCasesReport(List<CaseFile> cases) throws PersistenceException;

    Path exportBillingReport(List<CaseFile> cases) throws PersistenceException;

    List<String[]> readCsvReport(Path csvPath) throws PersistenceException;

    List<CaseFile> importCasesFromCsv(Path csvPath) throws PersistenceException;
}

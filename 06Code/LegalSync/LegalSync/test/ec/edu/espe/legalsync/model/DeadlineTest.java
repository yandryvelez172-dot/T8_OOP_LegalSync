package ec.edu.espe.legalsync.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Unit tests for {@link Deadline} remaining calendar days calculation (BR-005)
 * and chronological ordering (FR-007.3, SRS Section 11).
 *
 * @author CodeLex Team, ESPE
 */
public class DeadlineTest {

    @Test
    public void testCalculateRemainingDaysForFutureDate() {
        Deadline futureHearing = new Deadline(
                1, 101, "Audiencia única", "Preparar testigos",
                DeadlineType.HEARING, LocalDate.now().plusDays(10),
                "junior@legalsync.ec", false
        );
        assertEquals(10, futureHearing.calculateRemainingDays());
    }

    @Test
    public void testCalculateRemainingDaysForToday() {
        Deadline todayFiling = new Deadline(
                2, 101, "Presentar escrito de prueba", "Adjuntar anexos",
                DeadlineType.FILING, LocalDate.now(),
                "asistente@legalsync.ec", false
        );
        assertEquals(0, todayFiling.calculateRemainingDays());
    }

    @Test
    public void testCalculateRemainingDaysForOverdueDate() {
        Deadline overdueTask = new Deadline(
                3, 101, "Retirar copias", "Verificar foliación",
                DeadlineType.TASK, LocalDate.now().minusDays(4),
                "asistente@legalsync.ec", false
        );
        assertEquals(-4, overdueTask.calculateRemainingDays());
    }

    @Test
    public void testMarkCompletedUpdatesState() {
        Deadline task = new Deadline(
                4, 101, "Revisar notificación", "Confirmar casillero judicial",
                DeadlineType.TASK, LocalDate.now().plusDays(2),
                "asistente@legalsync.ec", false
        );
        assertFalse(task.isCompleted());
        task.markCompleted();
        assertTrue(task.isCompleted());
    }

    @Test
    public void testChronologicalComparisonOrdersByTargetDateAscending() {
        Deadline later = new Deadline(1, 101, "Audiencia final", "Alegatos",
                DeadlineType.HEARING, LocalDate.now().plusDays(15), "junior@legalsync.ec", false);
        Deadline sooner = new Deadline(2, 101, "Presentar escrito", "Pruebas",
                DeadlineType.FILING, LocalDate.now().plusDays(3), "asistente@legalsync.ec", false);

        List<Deadline> list = new ArrayList<>();
        list.add(later);
        list.add(sooner);
        Collections.sort(list);

        assertEquals(2, list.get(0).getDeadlineId());
        assertEquals(1, list.get(1).getDeadlineId());
    }
}

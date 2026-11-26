package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

/**
 * Grade on a 20-point scale with the late penalty (10% per started day, capped at 50%).
 * Single place where the penalised grade is computed.
 */
@Component
public class GradeCalculator {

    private static final BigDecimal DAILY_PENALTY = new BigDecimal("0.10");
    private static final BigDecimal MAX_PENALTY = new BigDecimal("0.50");
    private static final BigDecimal TWENTY = new BigDecimal("20");

    /**
     * Calendar days started after the deadline day (0 when on time).
     */
    public int joursDeRetard(LocalDate deadline, LocalDateTime submittedAt) {
        long jours = ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate());
        return (int) Math.max(0, jours);
    }

    public BigDecimal note(BigDecimal rawPoints, BigDecimal maxPoints,
                           LocalDate deadline, LocalDateTime submittedAt) {
        BigDecimal penalite = DAILY_PENALTY.multiply(new BigDecimal(joursDeRetard(deadline, submittedAt)));
        if (penalite.compareTo(MAX_PENALTY) > 0) {
            penalite = MAX_PENALTY;
        }
        BigDecimal note = rawPoints.multiply(TWENTY)
                .multiply(BigDecimal.ONE.subtract(penalite))
                .divide(maxPoints, 1, RoundingMode.HALF_UP);
        return note.max(BigDecimal.ZERO);
    }
}

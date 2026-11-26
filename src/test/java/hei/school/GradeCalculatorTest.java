package hei.school;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class GradeCalculatorTest {

    private static final LocalDate DEADLINE = LocalDate.of(2026, 11, 10);

    private final GradeCalculator calculator = new GradeCalculator();

    private BigDecimal note(String raw, String max, LocalDateTime submittedAt) {
        return calculator.note(new BigDecimal(raw), new BigDecimal(max), DEADLINE, submittedAt);
    }

    @Test
    void onTimeSubmissionIsNotPenalised() {
        assertThat(note("16", "20", LocalDateTime.of(2026, 11, 10, 18, 0))).isEqualByComparingTo("16.0");
        assertThat(note("16", "20", LocalDateTime.of(2026, 11, 10, 23, 59))).isEqualByComparingTo("16.0");
    }

    @Test
    void submissionBeforeDeadlineIsNotPenalised() {
        assertThat(note("16", "20", LocalDateTime.of(2026, 11, 9, 8, 0))).isEqualByComparingTo("16.0");
    }

    @Test
    void twoHoursLateIsOneStartedDay() {
        assertThat(note("16", "20", LocalDateTime.of(2026, 11, 11, 2, 0))).isEqualByComparingTo("14.4");
    }

    @Test
    void threeDaysLate() {
        assertThat(note("16", "20", LocalDateTime.of(2026, 11, 13, 10, 0))).isEqualByComparingTo("11.2");
    }

    @Test
    void penaltyIsCappedAtFiftyPercent() {
        assertThat(note("16", "20", LocalDateTime.of(2026, 11, 18, 15, 0))).isEqualByComparingTo("8.0");
        assertThat(calculator.joursDeRetard(DEADLINE, LocalDateTime.of(2026, 11, 18, 15, 0))).isEqualTo(8);
    }

    @Test
    void roundedOnceToTenthAfterPenalty() {
        // 27,5 / 40 * 20 = 13,75 ; -10% = 12,375 -> 12,4 (the old CSV truncation gave 12,3)
        assertThat(note("27.5", "40", LocalDateTime.of(2026, 11, 11, 9, 0))).isEqualByComparingTo("12.4");
        assertThat(note("27.5", "40", LocalDateTime.of(2026, 11, 11, 9, 0)).toPlainString()).isEqualTo("12.4");
    }

    @Test
    void otherExerciseScales() {
        assertThat(note("8.5", "10", LocalDateTime.of(2026, 11, 10, 12, 0))).isEqualByComparingTo("17.0");
        assertThat(note("8.5", "10", LocalDateTime.of(2026, 11, 11, 12, 0))).isEqualByComparingTo("15.3");
    }

    @Test
    void gradeIsNeverNegative() {
        assertThat(note("0", "20", LocalDateTime.of(2026, 11, 18, 15, 0))).isEqualByComparingTo("0.0");
        assertThat(calculator.note(new BigDecimal("-10"), new BigDecimal("20"),
                DEADLINE, LocalDateTime.of(2026, 11, 18, 15, 0))).isEqualByComparingTo("0.0");
    }

    @Test
    void startedDaysAreCountedFromTheDayAfterTheDeadline() {
        assertThat(calculator.joursDeRetard(DEADLINE, LocalDateTime.of(2026, 11, 10, 23, 59))).isZero();
        assertThat(calculator.joursDeRetard(DEADLINE, LocalDateTime.of(2026, 11, 11, 0, 0))).isEqualTo(1);
        assertThat(calculator.joursDeRetard(DEADLINE, LocalDateTime.of(2026, 11, 13, 10, 0))).isEqualTo(3);
        assertThat(calculator.joursDeRetard(DEADLINE, LocalDateTime.of(2026, 11, 8, 7, 0))).isZero();
    }
}

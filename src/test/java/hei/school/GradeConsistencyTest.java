package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * The correction, the transcript and the CSV export must return the same penalised grade.
 * Only the external dependencies are simulated: JdbcTemplate (database rows) and
 * JavaMailSender (email). GradeCalculator and the three processing methods run for real.
 */
class GradeConsistencyTest {

    private static final long SUBMISSION_ID = 1L;
    private static final long STUDENT_ID = 1L;
    private static final LocalDate DEADLINE = LocalDate.of(2026, 11, 17);
    private static final BigDecimal RAW_POINTS = new BigDecimal("27.5");
    private static final BigDecimal MAX_POINTS = new BigDecimal("40");

    private JdbcTemplate jdbcTemplate;
    private JavaMailSender mailSender;
    private SubmissionController submissionController;
    private GradeReport gradeReport;
    private CsvExport csvExport;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        mailSender = mock(JavaMailSender.class);
        GradeCalculator gradeCalculator = new GradeCalculator();

        submissionController = new SubmissionController();
        ReflectionTestUtils.setField(submissionController, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(submissionController, "mailSender", mailSender);
        ReflectionTestUtils.setField(submissionController, "gradeCalculator", gradeCalculator);

        gradeReport = new GradeReport();
        ReflectionTestUtils.setField(gradeReport, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(gradeReport, "gradeCalculator", gradeCalculator);

        csvExport = new CsvExport();
        ReflectionTestUtils.setField(csvExport, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(csvExport, "gradeCalculator", gradeCalculator);
    }

    @Test
    void lateSubmissionGivesTheSameGradeInTheThreeOutputs() {
        LocalDateTime submittedAt = LocalDateTime.of(2026, 11, 18, 9, 0); // 1 started day late
        stubDatabase(submittedAt);

        BigDecimal correction = gradeFromCorrection();
        BigDecimal transcript = gradeFromTranscript();
        BigDecimal csv = gradeFromCsv();

        assertThat(correction).isEqualByComparingTo("12.4"); // 27,5/40*20 = 13,75 -10% = 12,375 -> 12,4
        assertThat(transcript).isEqualByComparingTo(correction);
        assertThat(csv).isEqualByComparingTo(correction);
    }

    @Test
    void onTimeSubmissionGivesTheSameGradeInTheThreeOutputs() {
        LocalDateTime submittedAt = LocalDateTime.of(2026, 11, 16, 9, 0); // before the deadline
        stubDatabase(submittedAt);

        BigDecimal correction = gradeFromCorrection();
        BigDecimal transcript = gradeFromTranscript();
        BigDecimal csv = gradeFromCsv();

        assertThat(correction).isEqualByComparingTo("13.8"); // 27,5/40*20 = 13,75 -> 13,8
        assertThat(transcript).isEqualByComparingTo(correction);
        assertThat(csv).isEqualByComparingTo(correction);
    }

    private void stubDatabase(LocalDateTime submittedAt) {
        // Real SQL of the correction: SELECT s.*, e.title, e.deadline, ... JOIN student st
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0, String.class);
            if (sql.contains("FROM student")) {
                return List.of(studentRow());
            }
            if (sql.contains("FROM exercise e LEFT JOIN")) {
                return List.of(transcriptRow(submittedAt));
            }
            if (sql.contains("FROM submission s JOIN")) {
                return List.of(correctionRow(submittedAt));
            }
            throw new AssertionError("Unexpected SQL: " + sql);
        });
        // Real SQL of the CSV export: single-argument overload of queryForList
        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(csvRow(submittedAt)));
    }

    private BigDecimal gradeFromCorrection() {
        Map<String, Object> body = Map.<String, Object>of("points", 27.5, "feedback", "Correct.");
        ResponseEntity<?> response = submissionController.grade(SUBMISSION_ID, body);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(mailSender).send(any(SimpleMailMessage.class));
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) response.getBody();
        return (BigDecimal) result.get("grade");
    }

    @SuppressWarnings("unchecked")
    private BigDecimal gradeFromTranscript() {
        Map<String, Object> report = gradeReport.build(STUDENT_ID);
        List<Map<String, Object>> lines = (List<Map<String, Object>>) report.get("exercises");
        Map<String, Object> line = lines.get(0);
        assertThat(line.get("status")).isEqualTo("CORRIGÉ");
        return (BigDecimal) line.get("grade");
    }

    private BigDecimal gradeFromCsv() {
        String body = csvExport.export().getBody();
        String[] columns = body.split("\n")[1].split(";");
        assertThat(columns[7]).isIn("oui", "non");
        assertThat(columns[8]).isNotBlank();
        return new BigDecimal(columns[8].replace(',', '.'));
    }

    private Map<String, Object> correctionRow(LocalDateTime submittedAt) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", SUBMISSION_ID);
        row.put("title", "Requetes SQL avec jointures");
        row.put("deadline", java.sql.Date.valueOf(DEADLINE));
        row.put("max_points", MAX_POINTS);
        row.put("submitted_at", Timestamp.valueOf(submittedAt));
        row.put("full_name", "Alice");
        row.put("email", "alice@etu.kilasy.test");
        row.put("raw_points", RAW_POINTS);
        return row;
    }

    private Map<String, Object> studentRow() {
        Map<String, Object> row = new HashMap<>();
        row.put("reference", "STD24001");
        row.put("full_name", "Alice");
        row.put("email", "alice@etu.kilasy.test");
        row.put("cohort", "L3-A");
        return row;
    }

    private Map<String, Object> transcriptRow(LocalDateTime submittedAt) {
        Map<String, Object> row = new HashMap<>();
        row.put("title", "Requetes SQL avec jointures");
        row.put("deadline", java.sql.Date.valueOf(DEADLINE));
        row.put("max_points", MAX_POINTS);
        row.put("submission_id", SUBMISSION_ID);
        row.put("submitted_at", Timestamp.valueOf(submittedAt));
        row.put("raw_points", RAW_POINTS);
        row.put("feedback", "Correct.");
        return row;
    }

    private Map<String, Object> csvRow(LocalDateTime submittedAt) {
        Map<String, Object> row = new HashMap<>();
        row.put("reference", "STD24001");
        row.put("full_name", "Alice");
        row.put("email", "alice@etu.kilasy.test");
        row.put("cohort", "L3-A");
        row.put("title", "Requetes SQL avec jointures");
        row.put("deadline", java.sql.Date.valueOf(DEADLINE));
        row.put("submitted_at", Timestamp.valueOf(submittedAt));
        row.put("raw_points", RAW_POINTS);
        row.put("max_points", MAX_POINTS);
        row.put("late", submittedAt.toLocalDate().isAfter(DEADLINE));
        return row;
    }
}

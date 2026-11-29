package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
 * SMS notification when a grade is published: the email must keep working, the SMS
 * is simulated, and an SMS failure must never prevent the grade from being published.
 * Only the external dependencies are simulated (JdbcTemplate rows, JavaMailSender,
 * SmsSender): SubmissionController.grade() runs for real.
 */
class SmsNotificationTest {

    private static final String PHONE = "+261 34 00 000 03";
    private static final String EXERCISE = "Tri à bulles";
    private static final String EXPECTED_SMS =
            "Votre note pour « Tri à bulles » est disponible : 11,2/20.";

    private JdbcTemplate jdbcTemplate;
    private JavaMailSender mailSender;
    private SmsSender smsSender;
    private SubmissionController submissionController;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        mailSender = mock(JavaMailSender.class);
        smsSender = mock(SmsSender.class);

        submissionController = new SubmissionController();
        ReflectionTestUtils.setField(submissionController, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(submissionController, "mailSender", mailSender);
        ReflectionTestUtils.setField(submissionController, "gradeCalculator", new GradeCalculator());
        ReflectionTestUtils.setField(submissionController, "smsSender", smsSender);
    }

    /**
     * Same data as submission 3 of data.sql: raw 16/20, deadline 10/11,
     * submitted 13/11 -> 3 started days late -> 16 * 0.7 = 11.2.
     */
    private ResponseEntity<?> gradeSubmission(String phone) {
        Map<String, Object> row = new HashMap<>();
        row.put("title", EXERCISE);
        row.put("deadline", java.sql.Date.valueOf(LocalDate.of(2026, 11, 10)));
        row.put("max_points", new BigDecimal("20"));
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 13, 10, 0)));
        row.put("full_name", "Clara");
        row.put("email", "clara@etu.kilasy.test");
        row.put("phone", phone);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(row));

        Map<String, Object> body = Map.<String, Object>of("points", 16, "feedback", "Bon travail.");
        return submissionController.grade(3L, body);
    }

    @Test
    void smsIsSentWithTheStudentPhoneNumberAndGrade() {
        ResponseEntity<?> response = gradeSubmission(PHONE);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(smsSender).send(PHONE, EXPECTED_SMS);
        verify(mailSender).send(any(SimpleMailMessage.class));
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) response.getBody();
        assertThat((BigDecimal) result.get("grade")).isEqualByComparingTo("11.2");
    }

    @Test
    void smsFailureDoesNotPreventGradePublication() {
        doThrow(new RuntimeException("provider down")).when(smsSender).send(anyString(), anyString());

        ResponseEntity<?> response = gradeSubmission(PHONE);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(jdbcTemplate).update(anyString(), any(Object[].class));
        verify(mailSender).send(any(SimpleMailMessage.class));
        verify(smsSender).send(PHONE, EXPECTED_SMS);
    }

    @Test
    void missingPhoneNumberSkipsSmsButStillPublishes() {
        ResponseEntity<?> nullPhone = gradeSubmission(null);
        ResponseEntity<?> blankPhone = gradeSubmission("   ");

        assertThat(nullPhone.getStatusCode().value()).isEqualTo(200);
        assertThat(blankPhone.getStatusCode().value()).isEqualTo(200);
        verify(smsSender, never()).send(anyString(), anyString());
        verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
        verify(jdbcTemplate, times(2)).update(anyString(), any(Object[].class));
    }
}

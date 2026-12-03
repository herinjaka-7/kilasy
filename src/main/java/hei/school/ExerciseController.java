package hei.school;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExerciseController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/exercises")
    public List<Exercise> list() {
        return jdbcTemplate.query("SELECT * FROM exercise ORDER BY deadline", (rs, i) -> {
            Exercise e = new Exercise();
            e.setId(rs.getLong("id"));
            e.setTeacherId(rs.getLong("teacher_id"));
            e.setTitle(rs.getString("title"));
            e.setDescription(rs.getString("description"));
            e.setMaxPoints(rs.getDouble("max_points"));
            java.sql.Date deadline = rs.getDate("deadline");
            e.setDeadline(deadline == null ? null : deadline.toLocalDate());
            e.setDurationMinutes((Integer) rs.getObject("duration_minutes"));
            return e;
        });
    }

    @GetMapping("/exercises/{id}")
    public ResponseEntity<?> get(@PathVariable long id) {
        List<Exercise> found = jdbcTemplate.query("SELECT * FROM exercise WHERE id = ?", (rs, i) -> {
            Exercise e = new Exercise();
            e.setId(rs.getLong("id"));
            e.setTeacherId(rs.getLong("teacher_id"));
            e.setTitle(rs.getString("title"));
            e.setDescription(rs.getString("description"));
            e.setMaxPoints(rs.getDouble("max_points"));
            java.sql.Date deadline = rs.getDate("deadline");
            e.setDeadline(deadline == null ? null : deadline.toLocalDate());
            e.setDurationMinutes((Integer) rs.getObject("duration_minutes"));
            return e;
        }, id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        return ResponseEntity.ok(found.get(0));
    }

    @PostMapping("/exercises")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        String title = (String) body.get("title");
        if (title == null || title.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le titre est obligatoire"));
        }

        Integer durationMinutes = null;
        if (body.get("durationMinutes") != null) {
            Object rawDuration = body.get("durationMinutes");
            if (!(rawDuration instanceof Number)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "La durée doit être un nombre entier de minutes compris entre 1 et " + Integer.MAX_VALUE));
            }
            double durationValue = ((Number) rawDuration).doubleValue();
            if (Double.isNaN(durationValue) || Double.isInfinite(durationValue)
                    || durationValue != Math.floor(durationValue)
                    || durationValue < 1
                    || durationValue > Integer.MAX_VALUE) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "La durée doit être un nombre entier de minutes compris entre 1 et " + Integer.MAX_VALUE));
            }
            durationMinutes = (int) durationValue;
        }

        LocalDate deadline = null;
        if (body.get("deadline") != null) {
            try {
                deadline = LocalDate.parse((String) body.get("deadline"));
            } catch (Exception ex) {
                return ResponseEntity.badRequest().body(Map.of("error", "L'échéance doit être au format AAAA-MM-JJ"));
            }
            if (deadline.isBefore(LocalDate.now())) {
                return ResponseEntity.badRequest().body(Map.of("error", "L'échéance doit être dans le futur"));
    }
        }

        if (deadline == null && durationMinutes == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "L'échéance ou la durée est obligatoire"));
        }

        double maxPoints = 20;
        if (body.get("maxPoints") != null) {
            maxPoints = ((Number) body.get("maxPoints")).doubleValue();
        }
        if (maxPoints <= 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le barème doit être positif"));
        }
        // TODO: get the logged-in teacher once authentication exists
        long teacherId = 1;
        if (body.get("teacherId") != null) {
            teacherId = ((Number) body.get("teacherId")).longValue();
        }

        final long insertedTeacherId = teacherId;
        final String insertedTitle = title;
        final String insertedDescription = (String) body.get("description");
        final double insertedMaxPoints = maxPoints;
        final java.sql.Date insertedDeadline = deadline == null ? null : java.sql.Date.valueOf(deadline);
        final Integer insertedDuration = durationMinutes;

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO exercise (teacher_id, title, description, max_points, deadline, duration_minutes) VALUES (?, ?, ?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setLong(1, insertedTeacherId);
            ps.setString(2, insertedTitle);
            ps.setObject(3, insertedDescription);
            ps.setDouble(4, insertedMaxPoints);
            if (insertedDeadline == null) {
                ps.setNull(5, Types.DATE);
            } else {
                ps.setObject(5, insertedDeadline);
            }
            if (insertedDuration == null) {
                ps.setNull(6, Types.INTEGER);
            } else {
                ps.setInt(6, insertedDuration);
            }
            return ps;
        }, keyHolder);
        Number generatedKey = keyHolder.getKey();
        if (generatedKey == null) {
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Impossible de récupérer l'identifiant de l'exercice créé"));
        }
        Long id = generatedKey.longValue();

        Map<String, Object> result = new HashMap<>();
        result.put("id", id);
        result.put("title", title);
        result.put("maxPoints", maxPoints);
        result.put("deadline", deadline);
        result.put("durationMinutes", durationMinutes);
        System.out.println("Nouvel exercice créé : " + title + " (id " + id + ")");
        return ResponseEntity.status(201).body(result);
    }

    @PostMapping("/exercises/{id}/start")
    public ResponseEntity<?> start(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId est obligatoire"));
        }
        long studentId = ((Number) body.get("studentId")).longValue();

        List<Map<String, Object>> exercises = jdbcTemplate.queryForList("SELECT * FROM exercise WHERE id = ?", id);
        if (exercises.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        List<Map<String, Object>> students = jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", studentId);
        if (students.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Étudiant introuvable"));
        }

        Object duration = exercises.get(0).get("duration_minutes");
        if (duration == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cet exercice n'est pas minuté"));
        }
        int durationMinutes = ((Number) duration).intValue();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endsAt = now.plusMinutes(durationMinutes);
        int inserted = jdbcTemplate.update(
                "INSERT INTO attempt (exercise_id, student_id, started_at, ends_at) VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING",
                id, studentId, Timestamp.valueOf(now), Timestamp.valueOf(endsAt));
        if (inserted == 0) {
            List<Map<String, Object>> attempts = jdbcTemplate.queryForList(
                    "SELECT started_at, ends_at FROM attempt WHERE exercise_id = ? AND student_id = ?", id, studentId);
            Map<String, Object> conflict = new HashMap<>();
            conflict.put("error", "Le décompte a déjà démarré pour cet exercice");
            if (!attempts.isEmpty()) {
                conflict.put("startedAt", attempts.get(0).get("started_at"));
                conflict.put("endsAt", attempts.get(0).get("ends_at"));
            }
            return ResponseEntity.status(409).body(conflict);
        }

        System.out.println("Décompte démarré : étudiant " + studentId + ", exercice " + id
                + ", fin à " + endsAt);
        Map<String, Object> result = new HashMap<>();
        result.put("exerciseId", id);
        result.put("studentId", studentId);
        result.put("startedAt", now);
        result.put("endsAt", endsAt);
        result.put("durationMinutes", durationMinutes);
        return ResponseEntity.status(201).body(result);
    }
}

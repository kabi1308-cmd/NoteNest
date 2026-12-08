
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NotesService {

    // UPLOAD NOTES
    public boolean uploadNote(Notes note) {

        String sql = "INSERT INTO notes "
                + "(title, subject, unit_number, file_path, uploaded_by) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return false;

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, note.getTitle());
                ps.setString(2, note.getSubject());
                ps.setInt(3, note.getUnitNumber());
                ps.setString(4, note.getFilePath());
                ps.setInt(5, note.getUploadedBy());

                return ps.executeUpdate() > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // REQUEST NOTES
    public boolean requestNotes(
            int studentId,
            String subject,
            int unitNumber,
            String topic,
            String description) {

        String sql = "INSERT INTO notes_requests "
                + "(student_id, subject, unit_number, topic, description) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return false;

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, studentId);
                ps.setString(2, subject);
                ps.setInt(3, unitNumber);
                ps.setString(4, topic);
                ps.setString(5, description);

                return ps.executeUpdate() > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    // GET STUDENT REQUESTS
    public List<Map<String, Object>> getStudentRequests(String email) {

        List<Map<String, Object>> requests = new ArrayList<>();

        String sql = "SELECT nr.request_id, nr.subject, nr.unit_number, "
                + "nr.topic, nr.description, nr.status, nr.requested_at, "
                + "nr.fulfilled_note_id "
                + "FROM notes_requests nr "
                + "JOIN students s ON nr.student_id = s.student_id "
                + "WHERE LOWER(TRIM(s.email)) = LOWER(TRIM(?)) "
                + "ORDER BY nr.requested_at DESC";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return requests;

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, email);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {

                        Map<String, Object> request = new HashMap<>();

                        request.put("requestId", rs.getInt("request_id"));
                        request.put("subject", rs.getString("subject"));
                        request.put("unitNumber", rs.getInt("unit_number"));
                        request.put("topic", rs.getString("topic"));
                        request.put("description", rs.getString("description"));
                        request.put("status", rs.getString("status"));
                        request.put("requestedAt", rs.getString("requested_at"));

                        int noteId = rs.getInt("fulfilled_note_id");
                        request.put("fulfilledNoteId",
                                rs.wasNull() ? null : noteId);

                        requests.add(request);
                    }
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // GET ALL COMMUNITY REQUESTS
    public List<Map<String, Object>> getCommunityRequests() {

        List<Map<String, Object>> requests = new ArrayList<>();

        String sql = "SELECT nr.request_id, s.name AS student_name, "
                + "nr.subject, nr.unit_number, nr.topic, "
                + "nr.description, nr.status, nr.requested_at, "
                + "nr.fulfilled_note_id, n.title AS fulfilled_note_title, "
                + "u.name AS fulfilled_by "
                + "FROM notes_requests nr "
                + "JOIN students s ON nr.student_id = s.student_id "
                + "LEFT JOIN notes n ON nr.fulfilled_note_id = n.note_id "
                + "LEFT JOIN students u ON n.uploaded_by = u.student_id "
                + "ORDER BY nr.requested_at DESC";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return requests;

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> request = new HashMap<>();

                    request.put("requestId", rs.getInt("request_id"));
                    request.put("studentName", rs.getString("student_name"));
                    request.put("subject", rs.getString("subject"));
                    request.put("unitNumber", rs.getInt("unit_number"));
                    request.put("topic", rs.getString("topic"));
                    request.put("description", rs.getString("description"));
                    request.put("status", rs.getString("status"));
                    request.put("requestedAt", rs.getString("requested_at"));

                    int noteId = rs.getInt("fulfilled_note_id");
                    request.put("fulfilledNoteId",
                            rs.wasNull() ? null : noteId);

                    request.put("fulfilledNoteTitle",
                            rs.getString("fulfilled_note_title"));

                    request.put("fulfilledBy",
                            rs.getString("fulfilled_by"));

                    requests.add(request);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // FULFIL COMMUNITY REQUEST WITH AN UPLOADED NOTE
    public boolean fulfillRequest(int requestId, Notes note) {

        String insertSql = "INSERT INTO notes "
                + "(title, subject, unit_number, file_path, uploaded_by) "
                + "VALUES (?, ?, ?, ?, ?)";

        String updateSql = "UPDATE notes_requests "
                + "SET fulfilled_note_id = ?, status = 'Fulfilled' "
                + "WHERE request_id = ? "
                + "AND fulfilled_note_id IS NULL "
                + "AND status IN ('Pending', 'Approved') "
                + "AND student_id <> ?";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return false;

            con.setAutoCommit(false);

            try {

                int noteId;

                // INSERT UPLOADED NOTE
                try (PreparedStatement ps = con.prepareStatement(
                        insertSql, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, note.getTitle());
                    ps.setString(2, note.getSubject());
                    ps.setInt(3, note.getUnitNumber());
                    ps.setString(4, note.getFilePath());
                    ps.setInt(5, note.getUploadedBy());

                    if (ps.executeUpdate() != 1) {
                        con.rollback();
                        return false;
                    }

                    try (ResultSet keys = ps.getGeneratedKeys()) {

                        if (!keys.next()) {
                            con.rollback();
                            return false;
                        }

                        noteId = keys.getInt(1);
                    }
                }

                // LINK NOTE TO REQUEST
                try (PreparedStatement ps = con.prepareStatement(updateSql)) {

                    ps.setInt(1, noteId);
                    ps.setInt(2, requestId);
                    ps.setInt(3, note.getUploadedBy());

                    if (ps.executeUpdate() != 1) {
                        con.rollback();
                        return false;
                    }
                }

                con.commit();
                return true;

            } catch (SQLException e) {

                con.rollback();
                e.printStackTrace();
                return false;

            } finally {

                con.setAutoCommit(true);
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}

   

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
                + "nr.topic, nr.description, nr.status, nr.requested_at "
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

                        requests.add(request);
                    }
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // NEW: GET ALL STUDENTS' REQUESTS FOR ADMIN
    public List<Map<String, Object>> getAllRequests() {

        List<Map<String, Object>> requests = new ArrayList<>();

        String sql = "SELECT nr.request_id, s.name, s.email, "
                + "nr.subject, nr.unit_number, nr.topic, "
                + "nr.description, nr.status, nr.requested_at "
                + "FROM notes_requests nr "
                + "JOIN students s ON nr.student_id = s.student_id "
                + "ORDER BY nr.requested_at DESC";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return requests;

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> request = new HashMap<>();

                    request.put("requestId", rs.getInt("request_id"));
                    request.put("studentName", rs.getString("name"));
                    request.put("email", rs.getString("email"));
                    request.put("subject", rs.getString("subject"));
                    request.put("unitNumber", rs.getInt("unit_number"));
                    request.put("topic", rs.getString("topic"));
                    request.put("description", rs.getString("description"));
                    request.put("status", rs.getString("status"));
                    request.put("requestedAt", rs.getString("requested_at"));

                    requests.add(request);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return requests;
    }

    // NEW: UPDATE REQUEST STATUS
    public boolean updateRequestStatus(int requestId, String status) {

        if (status == null ||
                !(status.equals("Pending") ||
                  status.equals("Approved") ||
                  status.equals("Completed"))) {
            return false;
        }

        String sql = "UPDATE notes_requests SET status = ? "
                + "WHERE request_id = ?";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return false;

            try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, status);
                ps.setInt(2, requestId);

                return ps.executeUpdate() > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}


import java.sql.*;
import java.util.*;

public class BookmarkService {

    // ADD BOOKMARK
    public boolean addBookmark(int studentId, int noteId) {

        String sql =
            "INSERT INTO bookmarks (student_id, note_id) VALUES (?, ?)";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ps.setInt(2, noteId);

            return ps.executeUpdate() > 0;

        } catch (SQLIntegrityConstraintViolationException e) {
            // Already bookmarked or invalid student/note
            return false;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // REMOVE BOOKMARK
    public boolean removeBookmark(int studentId, int noteId) {

        String sql =
            "DELETE FROM bookmarks WHERE student_id = ? AND note_id = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ps.setInt(2, noteId);

            return ps.executeUpdate() > 0;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // GET STUDENT BOOKMARKS
    public List<Map<String, Object>> getBookmarks(int studentId) {

        List<Map<String, Object>> bookmarks = new ArrayList<>();

        String sql =
            "SELECT b.bookmark_id, b.note_id, b.bookmarked_at, " +
            "n.title, n.subject, n.unit_number " +
            "FROM bookmarks b " +
            "JOIN notes n ON b.note_id = n.note_id " +
            "WHERE b.student_id = ? " +
            "ORDER BY b.bookmarked_at DESC";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, studentId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> item = new HashMap<>();

                    item.put("bookmarkId", rs.getInt("bookmark_id"));
                    item.put("noteId", rs.getInt("note_id"));
                    item.put("title", rs.getString("title"));
                    item.put("subject", rs.getString("subject"));
                    item.put("unitNumber", rs.getInt("unit_number"));
                    item.put("bookmarkedAt",
                        rs.getTimestamp("bookmarked_at").toString());

                    bookmarks.add(item);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return bookmarks;
    }

    // CHECK WHETHER NOTE IS BOOKMARKED
    public boolean isBookmarked(int studentId, int noteId) {

        String sql =
            "SELECT COUNT(*) FROM bookmarks " +
            "WHERE student_id = ? AND note_id = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ps.setInt(2, noteId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}


import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.util.Map;
import java.util.HashMap;

public class StudentService {

    // STUDENT REGISTRATION
    public boolean registerStudent(Student student) {

        String sql = "INSERT INTO students "
            + "(name, email, password, department, semester) "
            + "VALUES (?, ?, ?, ?, ?)";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return false;

            try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, student.getName());
                ps.setString(2, student.getEmail().trim().toLowerCase());
                ps.setString(3, hashPassword(student.getPassword()));
                ps.setString(4, student.getDepartment());
                ps.setInt(5, student.getSemester());

                return ps.executeUpdate() > 0;
            }

        } catch (SQLException e) {
            System.out.println("Registration failed: " + e.getMessage());
            return false;
        }
    }

    // STUDENT LOGIN
    public boolean loginStudent(String email, String password) {

        String sql = "SELECT password FROM students WHERE email = ?";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return false;

            try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, email.trim().toLowerCase());

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        String storedPassword = rs.getString("password");
                        String enteredPassword = hashPassword(password);

                        boolean matched = MessageDigest.isEqual(
                            storedPassword.getBytes(StandardCharsets.UTF_8),
                            enteredPassword.getBytes(StandardCharsets.UTF_8)
                        );

                        System.out.println("Student email found: true");
                        System.out.println("Password verification: " + matched);

                        return matched;
                    } else {
                        System.out.println("Student email found: false");
                    }
                }
            }

        } catch (SQLException e) {
            System.out.println("Login Error: " + e.getMessage());
        }

        return false;
    }

    // GET STUDENT PROFILE
    public Map<String, Object> getStudentProfile(String email) {

        String sql = "SELECT name, email, department, semester "
                   + "FROM students WHERE email = ?";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return null;

            try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, email.trim().toLowerCase());

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        Map<String, Object> profile = new HashMap<>();

                        profile.put("name", rs.getString("name"));
                        profile.put("email", rs.getString("email"));
                        profile.put("department", rs.getString("department"));
                        profile.put("semester", rs.getInt("semester"));

                        return profile;
                    }
                }
            }

        } catch (SQLException e) {
            System.out.println("Profile Error: " + e.getMessage());
        }

        return null;
    }

    // GET STUDENT ID
    public int getStudentId(String email) {

        String sql = "SELECT student_id FROM students WHERE email = ?";

        try (Connection con = DatabaseConnection.getConnection()) {

            if (con == null) return -1;

            try (PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, email.trim().toLowerCase());

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {
                        return rs.getInt("student_id");
                    }
                }
            }

        } catch (SQLException e) {
            System.out.println("Student ID Error: " + e.getMessage());
        }

        return -1;
    }

    // PASSWORD HASHING
    private String hashPassword(String password) {

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");

            byte[] bytes = md.digest(
                password.getBytes(StandardCharsets.UTF_8)
            );

            StringBuilder result = new StringBuilder();

            for (byte b : bytes) {
                result.append(String.format("%02x", b));
            }

            return result.toString();

        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}

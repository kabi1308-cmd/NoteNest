
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String URL =
        "jdbc:mysql://localhost:3306/notenest";

    private static final String USER =
        System.getenv("DB_USER") != null
        ? System.getenv("DB_USER") : "root";

    private static final String PASSWORD =
        System.getenv("DB_PASSWORD");

    public static Connection getConnection() {
        try {
            if (PASSWORD == null || PASSWORD.isEmpty()) {
                throw new SQLException("DB_PASSWORD environment variable is missing.");
            }

            Connection con = DriverManager.getConnection(
                URL, USER, PASSWORD
            );

            System.out.println("Database Connected Successfully!");
            return con;

        } catch (SQLException e) {
            System.out.println("Database Connection Failed!");
            e.printStackTrace();
            return null;
        }
    }
}


public class Student {

    private int studentId;
    private String name;
    private String email;
    private String password;
    private String department;
    private int semester;

    public Student(String name, String email,
                   String password, String department,
                   int semester) {

        this.name = name;
        this.email = email;
        this.password = password;
        this.department = department;
        this.semester = semester;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public String getDepartment() {
        return department;
    }

    public int getSemester() {
        return semester;
    }
}

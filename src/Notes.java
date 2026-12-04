
public class Notes {
    private String title;
    private String subject;
    private int unitNumber;
    private String filePath;
    private int uploadedBy;

    public Notes(String title, String subject, int unitNumber,
                 String filePath, int uploadedBy) {
        this.title = title;
        this.subject = subject;
        this.unitNumber = unitNumber;
        this.filePath = filePath;
        this.uploadedBy = uploadedBy;
    }

    public String getTitle() {
        return title;
    }

    public String getSubject() {
        return subject;
    }

    public int getUnitNumber() {
        return unitNumber;
    }

    public String getFilePath() {
        return filePath;
    }

    public int getUploadedBy() {
        return uploadedBy;
    }
}

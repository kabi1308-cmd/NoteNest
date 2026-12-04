public class Bookmark {

    private int bookmarkId;
    private int studentId;
    private int noteId;
    private String bookmarkedAt;

    public Bookmark(int studentId, int noteId) {
        this.studentId = studentId;
        this.noteId = noteId;
    }

    public Bookmark(int bookmarkId, int studentId,
                    int noteId, String bookmarkedAt) {

        this.bookmarkId = bookmarkId;
        this.studentId = studentId;
        this.noteId = noteId;
        this.bookmarkedAt = bookmarkedAt;
    }

    public int getBookmarkId() {
        return bookmarkId;
    }

    public int getStudentId() {
        return studentId;
    }

    public int getNoteId() {
        return noteId;
    }

    public String getBookmarkedAt() {
        return bookmarkedAt;
    }
}
# 📚 NoteNest – Student Notes Sharing Platform

NoteNest is a web-based Student Notes Sharing and Management System that helps students upload, access, download, search, and manage academic study materials in one place.

## 🚀 Features

### Student Features

- Student Registration and Login
- Student Dashboard
- Upload Academic Notes (PDF)
- Search and Download Notes
- View My Uploads
- Bookmark Important Notes
- View Syllabus
- Request Missing Study Notes
- View Community Requests
- Fulfil Other Students' Requests by Uploading PDFs
- Track Request Fulfilment Status

## 🛠️ Technologies Used

| Technology | Purpose |
|---|---|
| HTML | Frontend Structure |
| CSS | Styling |
| JavaScript | Frontend Functionality |
| Java | Backend |
| MySQL | Database |
| JDBC | Database Connectivity |

## 📂 Project Structure

```text
NoteNest/
│
├── src/
│   ├── Main.java
│   ├── Student.java
│   ├── Notes.java
│   ├── DatabaseConnection.java
│   ├── StudentService.java
│   ├── NotesService.java
│   ├── Bookmark.java
│   └── BookmarkService.java
│
├── lib/
│   └── mysql-connector-j.jar
│
├── frontend/
│   ├── index.html
│   ├── dashboard.html
│   ├── bookmarks.html
│   ├── upload.html
│   ├── my-uploads.html
│   ├── syllabus.html
│   ├── request-notes.html
│   ├── script.js
│   └── style.css
│
├── uploads/
├── out/
└── README.md
```

## ⚙️ Requirements

- Java JDK 17 or later
- MySQL 8
- MySQL Connector/J
- Visual Studio Code
- Live Server Extension

## ▶️ How to Run

1. Install Java JDK and MySQL.
2. Create the required MySQL database and tables.
3. Configure database credentials in `DatabaseConnection.java`.
4. Compile the Java source files:

```bash
javac --add-modules jdk.httpserver -cp "lib/mysql-connector-j.jar" -d out src/*.java
```

5. Start the backend:

```bash
java --add-modules jdk.httpserver -cp "out;lib/mysql-connector-j.jar" Main
```

6. Open `frontend/index.html` using VS Code Live Server.
7. Register or log in to access NoteNest.

## 🎯 Project Goal

The main goal of NoteNest is to make academic resource sharing easier, faster, and more organized for students through a common platform.

## 👨‍💻 Developed By

Name: KABILESH SAKTHI S

Department: Information Technology

Project: NoteNest
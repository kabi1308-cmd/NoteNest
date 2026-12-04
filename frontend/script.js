
const API_URL = "http://localhost:8000/api";

// SHOW LOGIN FORM
function showLogin() {
    document.getElementById("loginForm").style.display = "block";
    document.getElementById("registerForm").style.display = "none";

    document.getElementById("loginTab").classList.add("active");
    document.getElementById("registerTab").classList.remove("active");

    document.getElementById("message").textContent = "";
}

// SHOW REGISTER FORM
function showRegister() {
    document.getElementById("loginForm").style.display = "none";
    document.getElementById("registerForm").style.display = "block";

    document.getElementById("registerTab").classList.add("active");
    document.getElementById("loginTab").classList.remove("active");

    document.getElementById("message").textContent = "";
}

// LOGIN API
document.getElementById("loginForm").addEventListener("submit", async function(event) {
    event.preventDefault();

    const email = document.getElementById("loginEmail").value;
    const password = document.getElementById("loginPassword").value;
    const message = document.getElementById("message");

    try {
        // VERIFY LOGIN
        const response = await fetch(API_URL + "/login", {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded"
            },
            body: new URLSearchParams({ email, password })
        });

        const data = await response.json();

        message.textContent = data.message;
        message.style.color = data.success ? "green" : "red";

        // LOGIN SUCCESS - FETCH STUDENT PROFILE
        if (data.success) {

            const profileResponse = await fetch(API_URL + "/profile", {
                method: "POST",
                headers: {
                    "Content-Type": "application/x-www-form-urlencoded"
                },
                body: new URLSearchParams({ email })
            });

            const profile = await profileResponse.json();

            if (profile.success) {

                // STORE STUDENT DETAILS
                sessionStorage.setItem("studentName", profile.name);
                sessionStorage.setItem("studentEmail", profile.email);
                sessionStorage.setItem("studentDepartment", profile.department);
                sessionStorage.setItem("studentSemester", profile.semester);

                message.textContent = "Login successful!";

                // REDIRECT TO DASHBOARD
                setTimeout(() => {
                    window.location.href = "dashboard.html";
                }, 1000);

            } else {
                message.textContent = "Unable to load student profile!";
                message.style.color = "red";
            }
        }

    } catch (error) {
        console.error("Login Error:", error);
        message.textContent = "Server connection failed!";
        message.style.color = "red";
    }
});

// REGISTER API
document.getElementById("registerForm").addEventListener("submit", async function(event) {
    event.preventDefault();

    const name = document.getElementById("name").value;
    const email = document.getElementById("email").value;
    const password = document.getElementById("password").value;
    const department = document.getElementById("department").value;
    const semester = document.getElementById("semester").value;

    const message = document.getElementById("message");

    try {
        const response = await fetch(API_URL + "/register", {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded"
            },
            body: new URLSearchParams({
                name, email, password, department, semester
            })
        });

        const data = await response.json();

        message.textContent = data.message;
        message.style.color = data.success ? "green" : "red";

        if (data.success) {
            document.getElementById("registerForm").reset();
        }

    } catch (error) {
        console.error("Registration Error:", error);
        message.textContent = "Server connection failed!";
        message.style.color = "red";
    }
});

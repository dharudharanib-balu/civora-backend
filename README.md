# CIVORA Backend — Smart Citizen Grievance System (Stage B1 + B2 + AI-1)

Spring Boot 3 (Java 17) REST API backend for the CIVORA Smart Citizen Grievance System.
Stage B1 provides MySQL user persistence, BCrypt password hashing, citizen registration, role-verified login, CORS configuration for the Vite React frontend, and startup seeding for demo Admin and Officer accounts.
Stage B2 adds complaint persistence, timeline tracking, optional image uploads (max 5 MB), status workflow enforcement, and complaint management APIs.
Stage AI-1 adds AI-powered bilingual (Tamil and English) complaint classification via the Google Gemini REST API.

> **Stage Scope:** Stage B1 + B2 implement authentication, user persistence, and complaint workflows (JWT & role-based endpoint security will be added in Stage B3).

---

## Tech Stack

- Java 17
- Spring Boot 3.4.3 (Maven)
- Spring Web
- Spring Data JPA
- MySQL Connector/J (`civora_db`)
- Jakarta Bean Validation
- Spring Security (BCrypt password hashing + CORS)
- Lombok

---

## Package Structure

```text
civora-backend/
├── pom.xml
├── README.md
└── src/
    ├── main/
    │   ├── java/com/civora/backend/
    │   │   ├── CivoraBackendApplication.java
    │   │   ├── config/
    │   │   │   ├── DataSeeder.java
    │   │   │   ├── GlobalExceptionHandler.java
    │   │   │   ├── SecurityConfig.java
    │   │   │   └── WebConfig.java
    │   │   ├── controller/
    │   │   │   ├── AiController.java
    │   │   │   ├── AuthController.java
    │   │   │   └── ComplaintController.java
    │   │   ├── dto/
    │   │   │   ├── AiClassifyRequest.java
    │   │   │   ├── AiClassifyResponse.java
    │   │   │   ├── ApiErrorResponse.java
    │   │   │   ├── AssignComplaintRequest.java
    │   │   │   ├── AuthResponse.java
    │   │   │   ├── CitizenSummaryResponse.java
    │   │   │   ├── ComplaintResponse.java
    │   │   │   ├── CreateComplaintRequest.java
    │   │   │   ├── LoginRequest.java
    │   │   │   ├── RegisterRequest.java
    │   │   │   ├── TimelineEntryResponse.java
    │   │   │   ├── UpdateComplaintStatusRequest.java
    │   │   │   └── VerifyComplaintRequest.java
    │   │   ├── entity/
    │   │   │   ├── Complaint.java
    │   │   │   ├── ComplaintCategory.java
    │   │   │   ├── ComplaintStatus.java
    │   │   │   ├── Department.java
    │   │   │   ├── Role.java
    │   │   │   ├── TimelineEntry.java
    │   │   │   └── User.java
    │   │   ├── repository/
    │   │   │   ├── ComplaintRepository.java
    │   │   │   └── UserRepository.java
    │   │   └── service/
    │   │       ├── AiClassificationService.java
    │   │       ├── AiServiceException.java
    │   │       ├── AuthException.java
    │   │       ├── AuthService.java
    │   │       ├── ComplaintException.java
    │   │       ├── ComplaintService.java
    │   │       ├── FileStorageService.java
    │   │       └── GeminiClient.java
    │   └── resources/
    │       ├── application.properties
    │       └── application.properties.example
    └── test/
        └── java/com/civora/backend/
            ├── controller/
            │   ├── AiControllerTest.java
            │   └── ComplaintControllerTest.java
            └── service/
                ├── AiClassificationServiceTest.java
                ├── AuthServiceTest.java
                ├── ComplaintServiceTest.java
                ├── FileStorageServiceTest.java
                └── GeminiClientTest.java
```

---

## Prerequisites & Setup

1. Ensure **Java 17+**, **Maven 3.9+**, and **MySQL 8+** are installed and running locally.
2. Copy `src/main/resources/application.properties.example` to `src/main/resources/application.properties` (which is ignored by Git) if not already present, and update:
   - `spring.datasource.password` with your local MySQL `root` password.
   - `gemini.api.key` with your Google Gemini API key (or set the `GEMINI_API_KEY` environment variable) and `gemini.model` if you want a different Gemini Flash model.

   ```properties
   spring.datasource.username=root
   spring.datasource.password=YOUR_PASSWORD_HERE

   gemini.api.key=YOUR_GEMINI_KEY_HERE
   gemini.model=gemini-3.8-flash
   ```

   The datasource URL uses `createDatabaseIfNotExist=true` for `civora_db` and `spring.jpa.hibernate.ddl-auto=update`.

---

## Run Commands

```bash
# Build and run unit tests
mvn clean package

# Start the backend server (http://localhost:8080)
mvn spring-boot:run
```

---

## Deployment

A multi-stage `Dockerfile` (Maven build + Java 17 JRE runtime) and `.dockerignore` are included for container deployments. All runtime settings can be configured with environment variables:

| Variable | Description | Default |
| :--- | :--- | :--- |
| `PORT` | HTTP port the server listens on. | `8080` |
| `SPRING_DATASOURCE_URL` | MySQL JDBC URL (add SSL params like `sslMode=REQUIRED` for managed MySQL). | `jdbc:mysql://localhost:3306/civora_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `SPRING_DATASOURCE_USERNAME` | MySQL database username. | `root` |
| `SPRING_DATASOURCE_PASSWORD` | MySQL database password. | *(local value in `application.properties`)* |
| `CORS_ALLOWED_ORIGINS` | Comma-separated list of allowed frontend origins. | `http://localhost:5173,http://localhost:4173` |
| `GEMINI_API_KEY` | Google Gemini API key for AI classification. | *(local value in `application.properties`)* |
| `GEMINI_MODEL` | Gemini model name to use for classification. | `gemini-3.8-flash` (in `application.properties.example`) |

Note: `src/main/resources/application.properties` is excluded from Git and Docker builds; set these environment variables in your deployment platform.

---

## Seeded Demo Accounts

On startup, `DataSeeder` creates one demo Admin and one demo Officer if they do not already exist:

| Role | Email | Password |
| :--- | :--- | :--- |
| **ADMIN** | `admin@civora.demo` | *credentials are provided in the project report* |
| **OFFICER** | `officer@civora.demo` | *credentials are provided in the project report* |

Citizens register through `POST /api/auth/register` (always assigned `CITIZEN`).

---

## API Reference (Stage B1)

Base URL: `http://localhost:8080`
CORS Allowed Origins: `http://localhost:5173`, `http://localhost:4173`

### 1. Register Citizen — `POST /api/auth/register`

Always creates a user with role `CITIZEN` and a BCrypt-hashed password.

**Request Body:**

```json
{
  "fullName": "Aarav Mehta",
  "email": "aarav@civora.demo",
  "mobile": "9876543210",
  "password": "<your-password>",
  "confirmPassword": "<your-password>",
  "address": "Ward 12, North Avenue"
}
```

**Success (`201 Created`):**

```json
{
  "id": 3,
  "fullName": "Aarav Mehta",
  "email": "aarav@civora.demo",
  "mobile": "9876543210",
  "address": "Ward 12, North Avenue",
  "role": "CITIZEN",
  "createdAt": "2026-12-08T23:35:00",
  "message": "Citizen registration successful."
}
```

**Error Responses:**
- `400 Bad Request`: Validation errors (`fieldErrors`) or mismatched `password` / `confirmPassword`.
- `409 Conflict`: Email already registered.

### 2. Login — `POST /api/auth/login`

Validates email, BCrypt password, and verifies that the selected role matches the user's stored role.

**Request Body:**

```json
{
  "email": "admin@civora.demo",
  "password": "<credentials are provided in the project report>",
  "role": "ADMIN"
}
```

(`role` accepts `CITIZEN`, `ADMIN`, or `OFFICER`, case-insensitive.)

**Success (`200 OK`):**

```json
{
  "id": 1,
  "fullName": "Vikram Rao",
  "email": "admin@civora.demo",
  "mobile": "9876500990",
  "address": "Municipal Command Desk, Sector 4",
  "role": "ADMIN",
  "createdAt": "2026-12-08T23:30:00",
  "message": "Login successful."
}
```

**Error Responses:**
- `400 Bad Request`: Missing fields or invalid role string.
- `401 Unauthorized`: Email not found or incorrect password.
- `403 Forbidden`: Credentials valid, but selected `role` does not match the account's role.

---

## API Reference (Stage B2 — Complaints)

Allowed domain values (matching the CIVORA frontend):
- **Categories:** `Road Damage`, `Streetlight Failure`, `Water Leakage`, `Garbage Problem`, `Drainage Issue`, `Other`
- **Departments:** `Roads`, `Electricity`, `Water Supply`, `Sanitation`, `Drainage`
- **Statuses (strict transition order):** `Submitted` -> `Verified` -> `Assigned` -> `In Progress` -> `Resolved`

### 3. Create Complaint — `POST /api/complaints`

Creates a new complaint in `Submitted` status, generates a unique `CVR-2026-xxxxx` complaint code, and records the initial timeline entry. Supports both `application/json` and `multipart/form-data` (for optional image uploads up to **5 MB**; allowed types: JPG, JPEG, PNG, WEBP, GIF; saved to `uploads/`).

**Example JSON Request (`application/json`):**

```json
{
  "userId": 3,
  "title": "Streetlight failure near North Avenue Bus Stop",
  "description": "Three consecutive LED streetlights along North Avenue junction have been non-functional for four nights.",
  "category": "Streetlight Failure",
  "location": "Ward 12, North Avenue Junction"
}
```

**Example Multipart Request (`multipart/form-data`):**

```bash
curl -X POST http://localhost:8080/api/complaints \
  -F "userId=3" \
  -F "title=Streetlight failure near North Avenue Bus Stop" \
  -F "description=Three consecutive LED streetlights along North Avenue junction have been non-functional for four nights." \
  -F "category=Streetlight Failure" \
  -F "location=Ward 12, North Avenue Junction" \
  -F "image=@/path/to/photo.jpg"
```

**Success (`201 Created`):**

```json
{
  "id": 1,
  "complaintCode": "CVR-2026-00001",
  "title": "Streetlight failure near North Avenue Bus Stop",
  "description": "Three consecutive LED streetlights along North Avenue junction have been non-functional for four nights.",
  "category": "Streetlight Failure",
  "location": "Ward 12, North Avenue Junction",
  "imagePath": "/uploads/4f2d8c9a-9b1c-4a0d-b56d-8d6b23e4a123.jpg",
  "status": "Submitted",
  "assignedDepartment": null,
  "remarks": null,
  "createdAt": "2026-12-09T10:15:30",
  "updatedAt": "2026-12-09T10:15:30",
  "citizen": {
    "id": 3,
    "fullName": "Aarav Mehta",
    "email": "aarav@civora.demo",
    "mobile": "9876543210",
    "address": "Ward 12, North Avenue"
  },
  "timeline": [
    {
      "id": 1,
      "status": "Submitted",
      "message": "Complaint submitted and queued for verification.",
      "timestamp": "2026-12-09T10:15:30"
    }
  ]
}
```

**Error Responses:**
- `400 Bad Request`: Validation errors (`fieldErrors`), invalid category, unsupported image type, or image larger than 5 MB.
- `404 Not Found`: Citizen `userId` does not exist.

### 4. List Complaints — `GET /api/complaints`

Returns complaints sorted newest-first. Supports optional query parameters:
- `userId`: Citizen's own complaints (`GET /api/complaints?userId=3`)
- `search`: Case-insensitive text search across complaint code, title, description, and location
- `category`: Filter by category (`Road Damage`, `Streetlight Failure`, etc.)
- `status`: Filter by status (`Submitted`, `Verified`, `Assigned`, `In Progress`, `Resolved`)

**Examples:**

```bash
# Citizen's own complaints
curl "http://localhost:8080/api/complaints?userId=3"

# Admin search & filter
curl "http://localhost:8080/api/complaints?search=North%20Avenue&category=Streetlight%20Failure&status=Submitted"
```

### 5. Get Complaint Details — `GET /api/complaints/{id}`

Returns complaint details and full timeline. Accepts either numeric database `id` (e.g. `1`) or `complaintCode` (e.g. `CVR-2026-00001`).

```bash
curl http://localhost:8080/api/complaints/1
```

**Error Response (`404 Not Found`):**

```json
{
  "timestamp": "2026-12-09T10:20:00",
  "status": 404,
  "error": "Not Found",
  "message": "Complaint not found with id: 999",
  "path": "/api/complaints/999"
}
```

### 6. Verify Complaint (Admin) — `PUT /api/complaints/{id}/verify`

Transitions complaint from `Submitted` -> `Verified` and adds a timeline entry. Request body is optional (`{ "remarks": "..." }`).

```bash
curl -X PUT http://localhost:8080/api/complaints/1/verify \
  -H "Content-Type: application/json" \
  -d '{"remarks": "Location and photo verified by ward desk."}'
```

**Error Responses:**
- `400 Bad Request`: Complaint is not in `Submitted` status.
- `404 Not Found`: Complaint not found.

### 7. Assign Department (Admin) — `PUT /api/complaints/{id}/assign`

Transitions complaint from `Verified` -> `Assigned`, sets `assignedDepartment`, and adds a timeline entry containing the department name.

**Request Body:**

```json
{
  "department": "Electricity",
  "remarks": "Routed to Zone B electrical maintenance team."
}
```

**Error Responses:**
- `400 Bad Request`: Complaint is not in `Verified` status, or invalid department.
- `404 Not Found`: Complaint not found.

### 8. Update Status (Officer) — `PUT /api/complaints/{id}/status`

Updates complaint status to `In Progress` (from `Assigned`) or `Resolved` (from `In Progress`). **Officer `remarks` are required when marking `Resolved`.**

**Request Body (In Progress):**

```json
{
  "status": "In Progress",
  "remarks": "Crew dispatched to inspect feeder relay."
}
```

**Request Body (Resolved):**

```json
{
  "status": "Resolved",
  "remarks": "Replaced faulty relay and verified streetlighting overnight."
}
```

**Error Responses:**
- `400 Bad Request`: Invalid transition (e.g. `Assigned` -> `Resolved`), invalid target status, or missing `remarks` when status is `Resolved`.
- `404 Not Found`: Complaint not found.

---

## API Reference (Stage AI-1 — AI Classification)

### 9. Classify Complaint Description — `POST /api/ai/classify`

Calls the Google Gemini `generateContent` REST API (10-second timeout) to classify a Tamil or English complaint description into an allowed category, department, short English title (max 8 words), and detected language (`"ta"` or `"en"`).

**Request Body:**

```json
{
  "description": "Three LED streetlights near the North Avenue bus stop have been off for four nights."
}
```

(`description` is required and must be between 10 and 1000 characters.)

**Example Request:**

```bash
curl -X POST http://localhost:8080/api/ai/classify \
  -H "Content-Type: application/json" \
  -d '{"description": "Three LED streetlights near the North Avenue bus stop have been off for four nights."}'
```

**Success (`200 OK`):**

```json
{
  "category": "Streetlight Failure",
  "department": "Electricity",
  "title": "Broken streetlights near North Avenue bus stop",
  "language": "en"
}
```

**Error Responses:**
- `400 Bad Request`: Validation error (`description` missing, shorter than 10 characters, or longer than 1000 characters).
- `503 Service Unavailable`: Gemini API key is missing, rate-limited, timed out, or returned an invalid response.

```json
{
  "timestamp": "2026-12-16T11:30:00",
  "status": 503,
  "error": "Service Unavailable",
  "message": "AI classification service timed out or could not be reached. Please try again.",
  "path": "/api/ai/classify"
}
```

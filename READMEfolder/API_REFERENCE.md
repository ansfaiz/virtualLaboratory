# Virtual Laboratory Software (VLS) — Backend API Reference

**Base URL:** `http://localhost:8080` (configurable via `server.port=${PORT:8080}`)  
**Source of Truth:** Current Spring Boot backend under `backend/src/main/java/com/virtualLaboratory/`.

---

## 1. Security, Authentication & Token Lifecycle

### 1.1 Route-Level Security (`SecurityConfig`)

Stateless JWT security (`SessionCreationPolicy.STATELESS`, CSRF disabled, CORS enabled via `app.cors.allowed-origins`):

| Route Pattern | HTTP Method | Route Security (`SecurityConfig`) |
| --- | --- | --- |
| `/**` | `OPTIONS` | `permitAll` |
| `/api/users`, `/api/users/` | `POST` | `permitAll` (also skipped by `JwtAuthenticationFilter.shouldNotFilter`) |
| `/api/auth/**` | `POST` | `permitAll` (`/api/auth/login` and `/api/auth/login/` skipped by `JwtAuthenticationFilter.shouldNotFilter`) |
| `/api/system/judge0-health` | `GET` | `permitAll` (**Note:** no controller currently implements this path) |
| `/error` | Any | `permitAll` |
| All other endpoints (including `GET /api/auth/me`, `POST /api/users/admin`, `PUT /api/users/me`, etc.) | Any | `authenticated()` + method-level `@PreAuthorize` (`@EnableMethodSecurity`) |

### 1.2 JWT Authentication, `tokenVersion`, and Logout Blacklist

- **Token format:** HS256 JWT signed with `app.jwt.secret`, expiration `app.jwt.expiration-ms` (default `86400000` ms / 24 hours).
- **Claims:** `sub` = user email, `tv` = integer `tokenVersion` (from `User.currentTokenVersion()`), `iat`, `exp`.
- **Filter validation (`JwtAuthenticationFilter`):**
  1. Checks `Authorization: Bearer <token>`.
  2. Rejects tokens present in `revoked_tokens` (`TokenBlacklistService.isBlacklisted(token)` — SHA-256 hash stored until `expiresAt`, cleaned up on `@Scheduled`).
  3. Loads `VlsUserDetails` via `UserDetailsServiceImpl.loadUserByUsername(email)`. Missing or inactive (`!user.isActive()`) users cause the request to proceed unauthenticated.
  4. Validates signature, expiration, username match, and `tv == user.currentTokenVersion()`. Tokens missing `"tv"` or with a mismatched `"tv"` are rejected.
  5. Unauthenticated requests to protected routes hit `SecurityConfig.unauthorizedEntryPoint()` and return `401 Unauthorized`:
     ```json
     {"error":"Unauthorized","message":"Authentication required"}
     ```
- **Automatic token revocation (`tokenVersion` increment):** Existing JWTs for a user are immediately invalidated when:
  - The user changes their own password (`PUT /api/users/me/password`).
  - An `ADMIN` resets the user's password (`PUT /api/users/{id}/password`).
  - The user changes their email (`PUT /api/users/me`).
  - An `ADMIN` updates the user's email or role (`PUT /api/users/{id}`).
  - An `ADMIN` deactivates the user (`PUT /api/users/{id}/status` with `{"active": false}`).
- **Note:** There is no refresh-token endpoint (`Not implemented`).

### 1.3 Roles & Legacy Roles (`User.Role`)

Valid enum values in `User.Role`: `ADMIN`, `TEACHER`, `STUDENT`, `Deen`, `Coordinator`.

- **Standard active roles:** `ADMIN`, `TEACHER`, `STUDENT`.
- **Legacy roles (`Deen`, `Coordinator`):** Retained in `User.Role` for backward compatibility with existing database records, but:
  - Cannot be created or assigned via `POST /api/users/admin` or `PUT /api/users/{id}` (`400 Bad Request`).
  - Blocked (`403 Forbidden`) by controller `@PreAuthorize` and service role checks across all business endpoints (`Batch`, `Section`, `Language`, `Assignment`, `Submission`, `Analytics`, and ADMIN-only `User` endpoints).
  - May only access self-service auth/profile endpoints (`/api/auth/me`, `/api/auth/logout`, `GET /api/users/{ownId}`, `PUT /api/users/me`, `PUT /api/users/me/password`).

---

## 2. Authentication Module (`AuthController`)

Controller: `com.virtualLaboratory.controllers.AuthController` (`/api/auth`)

### `POST /api/auth/login`

- **Controller / Method:** `AuthController#login(LoginRequest)`
- **Purpose:** Authenticate with email and password and issue a JWT token.
- **Access:** Public (`permitAll`)
- **Roles / Ownership:** Any active user account
- **Headers:** `Content-Type: application/json`
- **Request Body (`LoginRequest`):**
  - `email` (`String`, required, `@NotBlank`, `@Email`)
  - `password` (`String`, required, `@NotBlank`)
  ```json
  {
    "email": "user@example.com",
    "password": "Password123"
  }
  ```
- **Response (`200 OK`, `LoginResponse`):**
  ```json
  {
    "user": {
      "id": 1,
      "name": "Alice Smith",
      "email": "user@example.com",
      "role": "STUDENT",
      "batchId": 2,
      "active": true
    },
    "token": "<jwt-token>"
  }
  ```
- **Errors:**
  - `400` Validation failure (`@Email` / `@NotBlank`) or malformed JSON.
  - `401` Wrong email/password (`"Invalid email or password"`) or inactive account (`"Account is disabled"`).

### `POST /api/auth/logout`

- **Controller / Method:** `AuthController#logout(String authHeader)`
- **Purpose:** Revoke the current Bearer JWT by adding its SHA-256 hash to `revoked_tokens`.
- **Access:** Public (`permitAll` in `SecurityConfig`)
- **Headers:** `Authorization: Bearer <jwt-token>` (optional at route level; if absent or not starting with `Bearer `, returns `204` as a no-op)
- **Request Body:** None
- **Response:** `204 No Content`
- **Business Rules:** Idempotent; expired or malformed tokens are ignored safely.

### `GET /api/auth/me`

- **Controller / Method:** `AuthController#me()`
- **Purpose:** Return the currently authenticated user's profile.
- **Access:** Authenticated (no `@PreAuthorize`)
- **Headers:** `Authorization: Bearer <jwt-token>` (required)
- **Response (`200 OK`, `UserDTO`):**
  ```json
  {
    "id": 1,
    "name": "Alice Smith",
    "email": "user@example.com",
    "role": "STUDENT",
    "batchId": 2,
    "active": true
  }
  ```
- **Errors:** `401` if unauthenticated or token invalidated.

---

## 3. User Management Module (`UserController`)

Controller: `com.virtualLaboratory.controllers.UserController` (`/api/users`, `@Validated`)

### `POST /api/users` (and `POST /api/users/`)

- **Controller / Method:** `UserController#createUser(UserCreateRequest)`
- **Purpose:** Public self-registration. Always creates a `STUDENT` account.
- **Access:** Public (`permitAll`)
- **Headers:** `Content-Type: application/json`
- **Request Body (`UserCreateRequest`):**
  - `name` (`String`, required, `@NotBlank`)
  - `email` (`String`, required, `@NotBlank`, `@Email`)
  - `password` (`String`, required, `@NotBlank`, `@Size(min = 8)`)
  - `role` (`String`, optional — **completely ignored**; always creates `STUDENT`)
  - `batchId` (`Long`, optional — **ignored** on public signup; student starts with `batchId = null`)
  ```json
  {
    "name": "Jane Student",
    "email": "jane@university.edu",
    "password": "Password123"
  }
  ```
- **Response (`201 Created`, `UserDTO`):**
  ```json
  {
    "id": 10,
    "name": "Jane Student",
    "email": "jane@university.edu",
    "role": "STUDENT",
    "batchId": null,
    "active": true
  }
  ```
- **Business Rules:** Creates a `User` (`active = true`, `tokenVersion = 0`) and a linked `Student` row with `batch = null`.
- **Errors:**
  - `400` Validation failure (e.g., invalid email, password `< 8` chars) or malformed JSON.
  - `409` `"Email already registered"`.

### `POST /api/users/admin`

- **Controller / Method:** `UserController#createUserByAdmin(AdminUserCreateRequest)`
- **Purpose:** Create an `ADMIN`, `TEACHER`, or `STUDENT` account (with optional `batchId` for `STUDENT`).
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`AdminUserCreateRequest`):**
  - `name` (`String`, required, `@NotBlank`)
  - `email` (`String`, required, `@NotBlank`, `@Email`)
  - `password` (`String`, required, `@NotBlank`, `@Size(min = 8)`)
  - `role` (`String`, required, `@NotBlank` — must be `ADMIN`, `TEACHER`, or `STUDENT`)
  - `batchId` (`Long`, optional — applied only when `role == STUDENT`)
  ```json
  {
    "name": "Dr. Alan",
    "email": "alan@university.edu",
    "password": "Password123",
    "role": "TEACHER"
  }
  ```
- **Response (`201 Created`, `UserDTO`):** Created user record.
- **Business Rules:** Creates `Student` row (for `STUDENT`), `Teacher` row (for `TEACHER`), or no profile row (for `ADMIN`).
- **Errors:**
  - `400` Invalid role or attempting to assign `Deen`/`Coordinator`, or validation failure.
  - `401` / `403` Missing/invalid token or caller is not `ADMIN`.
  - `404` Specified `batchId` not found (`STUDENT` only).
  - `409` `"Email already registered"`.

### `GET /api/users` (and `GET /api/users/`)

- **Controller / Method:** `UserController#getAllUsers(role, batchId, pageable)`
- **Purpose:** Paginated list of users with optional `role` and `batchId` filtering and DB-level sorting.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Query Params:**
  - `role` (`String`, optional — any `User.Role` enum name)
  - `batchId` (`Long`, optional — filters to students in that batch; combined with non-`STUDENT` role returns an empty page)
  - Spring `Pageable`: `page`, `size`, `sort` (e.g., `page=0&size=20&sort=id,desc`)
- **Response (`200 OK`, `Page<UserDTO>`):** Standard Spring `Page` JSON with `content` of `UserDTO` items.
- **Errors:** `400` invalid `role` or invalid query param type; `401` / `403` unauthorized.

### `GET /api/users/{id}`

- **Controller / Method:** `UserController#getUserById(id)`
- **Purpose:** Retrieve a single user profile.
- **Access:** Authenticated (no `@PreAuthorize`)
- **Ownership Restrictions (Service):** `ADMIN` can retrieve any user; all other authenticated users can retrieve **only their own** user ID (email match against `SecurityContextHolder`).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `UserDTO`)**
- **Errors:** `400` invalid `id` type; `401` unauthenticated; `403` non-admin requesting another user; `404` `"User not found"`.

### `PUT /api/users/{id}`

- **Controller / Method:** `UserController#updateUser(id, UserUpdateRequest)`
- **Purpose:** Update a user's `name`, `email`, `role`, and/or `batchId`.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`UserUpdateRequest`):** All fields optional (`null` = leave unchanged):
  - `name` (`String`, optional)
  - `email` (`String`, optional, `@Pattern(regexp = ".*\\S.*")`, `@Email` — `null` allowed; empty/whitespace rejected)
  - `role` (`String`, optional — `ADMIN`, `TEACHER`, `STUDENT`; `Deen`/`Coordinator` rejected)
  - `batchId` (`Long`, optional — applied only when resulting role is `STUDENT`)
  ```json
  {
    "name": "Updated Name",
    "email": "updated@university.edu",
    "role": "STUDENT",
    "batchId": 1
  }
  ```
- **Response (`200 OK`, `UserDTO`)**
- **Business Rules:**
  - Synchronizes `Student` / `Teacher` profile rows when `role` changes (`reconcileProfileRows`).
  - Blocks changing away from `STUDENT` if student has submissions (`409`), or away from `TEACHER` if teacher owns sections or assignments (`409`).
  - Blocks an `ADMIN` from removing their own `ADMIN` role (`409`) and uses pessimistic write locking (`findActiveByRoleForUpdate`) to block demoting the last active `ADMIN` (`409`).
  - Increments `tokenVersion` (revoking existing JWTs) if `email` or `role` changes.
  - Note: `active` status cannot be changed here; use `PUT /api/users/{id}/status`.
- **Errors:** `400` blank/invalid email or invalid role; `401` / `403`; `404` user or batch not found; `409` duplicate email, dependent records, self-demotion, or last active admin.

### `PUT /api/users/{id}/status`

- **Controller / Method:** `UserController#updateUserStatus(id, UserStatusUpdateRequest)`
- **Purpose:** Activate or deactivate a user account.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`UserStatusUpdateRequest`):**
  - `active` (`Boolean`, required, `@NotNull`)
  ```json
  {
    "active": false
  }
  ```
- **Response (`200 OK`, `UserDTO`)**
- **Business Rules:**
  - Deactivating blocks self-deactivation (`409`) and uses `findActiveByRoleForUpdate` pessimistic locking to block deactivating the last active `ADMIN` (`409`).
  - Deactivating an active user increments `tokenVersion`, immediately invalidating existing tokens, and `UserDetailsServiceImpl` rejects future logins with `401`.
- **Errors:** `400` missing `active`; `401` / `403`; `404` `"User not found"`; `409` self-deactivation or last active admin.

### `PUT /api/users/me`

- **Controller / Method:** `UserController#updateMyProfile(SelfProfileUpdateRequest)`
- **Purpose:** Allow any authenticated user to update their own `name` and/or `email`.
- **Access:** Authenticated (no `@PreAuthorize`; operates strictly on `SecurityContextHolder` caller)
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`SelfProfileUpdateRequest`):**
  - `name` (`String`, optional; if present, must not be blank)
  - `email` (`String`, optional, `@Email`; if present, must not be blank)
  ```json
  {
    "name": "My New Name",
    "email": "my.new.email@university.edu"
  }
  ```
- **Response (`200 OK`, `UserDTO`)**
- **Business Rules:**
  - Privileged fields (`role`, `active`, `batchId`) are not accepted/applied.
  - Changing `email` checks uniqueness (`409` if taken) and increments `tokenVersion` (user must log in again with the new email).
- **Errors:** `400` blank `name`/`email` or invalid `@Email`; `401` unauthenticated; `404` user not found; `409` `"Email already in use"`.

### `DELETE /api/users/{id}`

- **Controller / Method:** `UserController#deleteUser(id)`
- **Purpose:** Permanently delete a user without dependent academic records.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response:** `204 No Content`
- **Business Rules:**
  - Blocks self-deletion (`409`).
  - Uses `findActiveByRoleForUpdate` pessimistic locking to block deleting the last active `ADMIN` (`409`).
  - Rejects deletion (`409`) if the user has dependent submissions, sections, or assignments (admin should deactivate via `PUT /api/users/{id}/status` instead).
  - Removes linked `Student`, `Teacher`, or `Admin` profile rows before deleting the `User`.
- **Errors:** `401` / `403`; `404` `"User not found"`; `409` self/last-admin or dependent academic records.

### `PUT /api/users/{id}/password`

- **Controller / Method:** `UserController#resetPassword(id, PasswordResetRequest)`
- **Purpose:** Administrative password reset for any user without requiring current password.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`PasswordResetRequest`):**
  - `newPassword` (`String`, required, `@NotBlank`, `@Size(min = 8)`)
  ```json
  {
    "newPassword": "NewSecurePassword123"
  }
  ```
- **Response:** `204 No Content`
- **Business Rules:** Increments `tokenVersion`, invalidating all existing tokens for the target user.
- **Errors:** `400` validation failure; `401` / `403`; `404` `"User not found"`.

### `PUT /api/users/me/password`

- **Controller / Method:** `UserController#changeMyPassword(PasswordChangeRequest)`
- **Purpose:** Self-service password change requiring verification of the current password.
- **Access:** Authenticated (no `@PreAuthorize`; operates on authenticated caller)
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`PasswordChangeRequest`):**
  - `currentPassword` (`String`, required, `@NotBlank`)
  - `newPassword` (`String`, required, `@NotBlank`, `@Size(min = 8)`)
  ```json
  {
    "currentPassword": "OldPassword123",
    "newPassword": "NewSecurePassword123"
  }
  ```
- **Response:** `204 No Content`
- **Business Rules:** Increments `tokenVersion`, invalidating previously issued tokens for the user.
- **Errors:** `400` wrong current password (`"Current password is incorrect"`) or validation failure; `401` unauthenticated; `404` `"User not found"`.

---

## 4. Admin Management Overview

There is **no separate `AdminController`**; administrative capabilities are exposed via:

1. **Startup First-Admin Bootstrap (`AdminBootstrapRunner`):**
   - Runs automatically on application startup (`ApplicationRunner`), not as an HTTP endpoint.
   - Creates the first `ADMIN` user (`active = true`, `tokenVersion = 0`) **only** if:
     - `userRepository.countByRole(ADMIN) == 0`,
     - `BOOTSTRAP_ADMIN_NAME`, `BOOTSTRAP_ADMIN_EMAIL`, and `BOOTSTRAP_ADMIN_PASSWORD` (`app.bootstrap.admin.*`) are all non-blank,
     - Password is at least 8 characters, and
     - No user already exists with the configured email (prevents privilege escalation).
   - Safe and idempotent on repeated startups.
2. **ADMIN-Only Endpoints across Modules:**
   - User Management: `POST /api/users/admin`, `GET /api/users`, `PUT /api/users/{id}`, `PUT /api/users/{id}/status`, `DELETE /api/users/{id}`, `PUT /api/users/{id}/password`.
   - Batch Management: `POST /api/batches`, `PUT /api/batches/{id}`, `DELETE /api/batches/{id}`.
   - Section Management: `POST /api/sections`, `PUT /api/sections/{id}`, `DELETE /api/sections/{id}`, `POST /api/sections/{id}/students/{studentId}`, `DELETE /api/sections/{id}/students/{studentId}`.
   - Language Management: `POST /api/languages`, `PUT /api/languages/{id}`, `DELETE /api/languages/{id}`.
   - Assignment & Submission Administration: `GET/PUT/DELETE /api/assignments/{id}`, `PUT /api/assignments/{id}/publish`, `POST/DELETE /api/assignments/{id}/sections/{sectionId}`, `GET /api/assignments/{id}/submissions`, `GET /api/submissions`, `GET /api/submissions/{id}`, `PUT /api/submissions/{id}/grade`. (Note: `ADMIN` is intentionally blocked from `POST /api/assignments` and `GET /api/analytics/teacher`.)
   - Analytics: `GET /api/analytics/admin`, `GET /api/analytics/sections/{sectionId}`.

---

## 5. Batch Management Module (`BatchController`)

Controller: `com.virtualLaboratory.controllers.BatchController` (`/api/batches`)

### `GET /api/batches`

- **Controller / Method:** `BatchController#getAllBatches()`
- **Purpose:** List all batches with `sectionCount`, `studentCount`, and `sectionIds` (fetched via bulk queries).
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Response (`200 OK`, `List<BatchDTO>`):**
  ```json
  [
    {
      "id": 1,
      "name": "CSE 2026",
      "year": 2026,
      "startDate": "2026-01-10",
      "sectionCount": 2,
      "studentCount": 45,
      "sectionIds": [10, 11]
    }
  ]
  ```
- **Errors:** `401` / `403` (including legacy roles `Deen`, `Coordinator`).

### `POST /api/batches`

- **Controller / Method:** `BatchController#createBatch(BatchCreateRequest)`
- **Purpose:** Create a new batch.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`BatchCreateRequest`):**
  - `name` (`String`, required, `@NotBlank`)
  - `year` (`Integer`, required, `@NotNull`)
  - `startDate` (`LocalDate`, required, `@NotNull`, ISO `YYYY-MM-DD`)
  ```json
  {
    "name": "CSE 2026",
    "year": 2026,
    "startDate": "2026-01-10"
  }
  ```
- **Response (`201 Created`, `BatchDTO`)**
- **Errors:** `400` validation/date format error; `401` / `403`.

### `GET /api/batches/{id}`

- **Controller / Method:** `BatchController#getBatch(id)`
- **Purpose:** Get one batch by ID.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `BatchDTO`)**
- **Errors:** `400` invalid `id` type; `401` / `403`; `404` `"Batch not found"`.

### `PUT /api/batches/{id}`

- **Controller / Method:** `BatchController#updateBatch(id, BatchUpdateRequest)`
- **Purpose:** Update batch `name` and/or `year` (`startDate` is not updatable).
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`BatchUpdateRequest`):** `name` (`String`, optional), `year` (`Integer`, optional)
  ```json
  {
    "name": "CSE 2026 Updated",
    "year": 2027
  }
  ```
- **Response (`200 OK`, `BatchDTO`)**
- **Errors:** `400` malformed body/param; `401` / `403`; `404` `"Batch not found"`.

### `DELETE /api/batches/{id}`

- **Controller / Method:** `BatchController#deleteBatch(id)`
- **Purpose:** Delete a batch if it has no enrolled students.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response:** `204 No Content`
- **Business Rules:** Rejects deletion if `studentRepository.findByBatchId(id)` is non-empty.
- **Errors:** `401` / `403`; `404` `"Batch not found"`; `409` `"Batch has enrolled students"`.

---

## 6. Section Management Module (`SectionController`)

Controller: `com.virtualLaboratory.controllers.SectionController` (`/api/sections`)

### `GET /api/sections`

- **Controller / Method:** `SectionController#getAllSections(batchId, teacherId, pageable)`
- **Purpose:** Get paginated sections with DB-level filtering, sorting, and `studentCount`.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):**
  - `ADMIN`: may query all sections or filter by `batchId` and/or `teacherId`.
  - `TEACHER`: always scoped to their own `teacher.id` (even when `batchId` is provided). Supplying a different `teacherId` returns `403 Forbidden`.
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Query Params:** `batchId` (`Long`, optional), `teacherId` (`Long`, optional), Spring `Pageable` (`page`, `size`, `sort`).
- **Response (`200 OK`, `Page<SectionDTO>`):** Note that in list responses, `students` is returned as `[]` to avoid N+1 / large roster payloads, while `studentCount` is populated accurately via bulk count query.
  ```json
  {
    "content": [
      {
        "id": 10,
        "name": "CS301-A",
        "batchId": 1,
        "teacherId": 5,
        "studentCount": 30,
        "students": []
      }
    ]
  }
  ```
- **Errors:** `401` / `403`; `404` `"Teacher profile not found"` (if teacher row missing).

### `POST /api/sections`

- **Controller / Method:** `SectionController#createSection(SectionCreateRequest)`
- **Purpose:** Create a section assigned to a batch and a teacher.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`SectionCreateRequest`):**
  - `name` (`String`, required, `@NotBlank`)
  - `batchId` (`Long`, required, `@NotNull`)
  - `teacherId` (`Long`, required, `@NotNull`)
  ```json
  {
    "name": "CS301-A",
    "batchId": 1,
    "teacherId": 5
  }
  ```
- **Response (`201 Created`, `SectionDTO`)**
- **Errors:** `400` validation failure; `401` / `403`; `404` `"Batch not found"` or `"Teacher not found"`.

### `GET /api/sections/{id}`

- **Controller / Method:** `SectionController#getSection(id)`
- **Purpose:** Get a single section including its full enrolled `students` list (`List<UserDTO>`).
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` can read any section; `TEACHER` can read only sections where `section.teacher.id == currentTeacher.id` (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `SectionDTO` with populated `students` array)**
- **Errors:** `401` / `403`; `404` `"Section not found"`.

### `PUT /api/sections/{id}`

- **Controller / Method:** `SectionController#updateSection(id, SectionUpdateRequest)`
- **Purpose:** Update section `name` and/or assigned `teacherId`.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`SectionUpdateRequest`):** `name` (`String`, optional), `teacherId` (`Long`, optional)
- **Response (`200 OK`, `SectionDTO`)**
- **Errors:** `401` / `403`; `404` `"Section not found"` or `"Teacher not found"`.

### `DELETE /api/sections/{id}`

- **Controller / Method:** `SectionController#deleteSection(id)`
- **Purpose:** Delete a section after removing it from assignment join-table references and unlinking enrolled students (`student.section = null`).
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response:** `204 No Content`
- **Errors:** `401` / `403`; `404` `"Section not found"`.

### `GET /api/sections/{id}/students`

- **Controller / Method:** `SectionController#getSectionStudents(id)`
- **Purpose:** List enrolled students in a section.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any section; `TEACHER` own sections only (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `List<UserDTO>`)**
- **Errors:** `401` / `403`; `404` `"Section not found"`.

### `POST /api/sections/{id}/students/{studentId}`

- **Controller / Method:** `SectionController#enrollStudent(id, studentId)`
- **Purpose:** Enroll a student in a section.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long` sectionId), `studentId` (`Long`)
- **Response:** `204 No Content`
- **Business Rules:** If both student and section have a non-null `batch`, their `batch.id` must match (`400` otherwise).
- **Errors:** `400` `"Student batch does not match section batch"`; `401` / `403`; `404` `"Section not found"` or `"Student not found"`; `409` `"Student already enrolled"`.

### `DELETE /api/sections/{id}/students/{studentId}`

- **Controller / Method:** `SectionController#unenrollStudent(id, studentId)`
- **Purpose:** Unenroll a student from a section (`student.section = null`).
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long` sectionId), `studentId` (`Long`)
- **Response:** `204 No Content` (no-op if student is not currently in `id`)
- **Errors:** `401` / `403`; `404` `"Student not found"`.

---

## 7. Language Management Module (`LanguageController`)

Controller: `com.virtualLaboratory.controllers.LanguageController` (`/api/languages`)

### `GET /api/languages`

- **Controller / Method:** `LanguageController#getAllLanguages()`
- **Purpose:** List all configured programming languages (used by assignment editor and student editor).
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Response (`200 OK`, `List<LanguageDTO>`):**
  ```json
  [
    {
      "id": 1,
      "name": "Java",
      "version": "21",
      "extension": "java",
      "icon": "java.svg",
      "active": true,
      "judge0LanguageId": 62
    }
  ]
  ```
- **Errors:** `401` / `403`.

### `POST /api/languages`

- **Controller / Method:** `LanguageController#createLanguage(LanguageCreateRequest)`
- **Purpose:** Create a programming language entry.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`LanguageCreateRequest`):**
  - `name` (`String`, required, `@NotBlank`)
  - `version` (`String`, required, `@NotBlank`)
  - `extension` (`String`, required, `@NotBlank`)
  - `active` (`boolean`, defaults to `false` if omitted in JSON primitive boolean)
  - `icon` (`String`, optional)
  - `judge0LanguageId` (`Integer`, optional — metadata field; Judge0 execution is not implemented)
- **Response (`201 Created`, `LanguageDTO`)**
- **Errors:** `400` validation failure; `401` / `403`.

### `GET /api/languages/{id}`

- **Controller / Method:** `LanguageController#getLanguage(id)`
- **Purpose:** Get one programming language by ID.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `LanguageDTO`)**
- **Errors:** `401` / `403`; `404` `"Language not found"`.

### `PUT /api/languages/{id}`

- **Controller / Method:** `LanguageController#updateLanguage(id, LanguageUpdateRequest)`
- **Purpose:** Update `version`, `active`, `icon`, and/or `judge0LanguageId` (`name` and `extension` are not in `LanguageUpdateRequest`).
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`LanguageUpdateRequest`):** `version` (`String`), `active` (`Boolean`), `icon` (`String`), `judge0LanguageId` (`Integer`) — all optional.
- **Response (`200 OK`, `LanguageDTO`)**
- **Errors:** `401` / `403`; `404` `"Language not found"`.

### `DELETE /api/languages/{id}`

- **Controller / Method:** `LanguageController#deleteLanguage(id)`
- **Purpose:** Delete a language if not referenced by any assignment.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response:** `204 No Content` (**Note:** `languageRepository.deleteById(id)` does not check existence first, so deleting a non-existent ID returns `204` rather than `404`.)
- **Errors:** `401` / `403`; `409` `"Language is referenced by assignments"`.

---

## 8. Assignment Lifecycle & Management Module (`AssignmentController`)

Controller: `com.virtualLaboratory.controllers.AssignmentController` (`/api/assignments`)

### 8.1 Complete Teacher & Student Assignment Workflow

1. **Creation (`POST /api/assignments`, `TEACHER` only):**
   - Assignment always starts with `status = DRAFT`.
   - `TEACHER` must own every section in `sectionIds`; sections owned by another teacher or with `teacher == null` are rejected with `403 Forbidden`.
   - `maxScore` defaults to `100` if omitted (`null`), otherwise must be `> 0`.
2. **Draft Editing (`PUT /api/assignments/{id}`, `POST/DELETE /api/assignments/{id}/sections/{sectionId}`):**
   - While `DRAFT`, the owning `TEACHER` (or `ADMIN`) can freely update `title`, `description`, `starterCode`, `dueDate`, `maxScore`, `languageId`, and `sectionIds`, and can call `/sections/{sectionId}` assign/unassign endpoints.
3. **Publishing (`PUT /api/assignments/{id}/publish`):**
   - Validates all three prerequisites before transitioning `DRAFT -> PUBLISHED`:
     - At least one section is assigned (`400` if empty).
     - `dueDate` is non-null and strictly in the future relative to `LocalDateTime.now()` (`400` otherwise).
     - `language` is non-null and `language.isActive() == true` (`400` otherwise).
   - **Limitation:** There is **no unpublish or archive endpoint/status** (`Assignment.Status` only has `DRAFT` and `PUBLISHED`).
4. **Published Restrictions:**
   - Once `PUBLISHED`, `languageId` and `sectionIds` **cannot be changed** via `PUT /api/assignments/{id}` (`409 Conflict` if a different `languageId` or section set is sent; sending unchanged values is permitted).
   - `POST /api/assignments/{id}/sections/{sectionId}` and `DELETE /api/assignments/{id}/sections/{sectionId}` are rejected with `409 Conflict` once `PUBLISHED`.
   - Reducing `maxScore` on a `PUBLISHED` assignment below any existing `GRADED` submission's `marks` is rejected with `409 Conflict`.
   - Deleting a `PUBLISHED` assignment that already has submissions is rejected with `409 Conflict`.
5. **Student Submission & Grading Rules:**
   - Students only see `PUBLISHED` assignments assigned to their `student.section` (`GET /api/assignments/student`, `GET /api/assignments/{id}`).
   - Single-submission model: at most one `Submission` per `(assignment, student)` is used in normal flow (serialized via pessimistic lock on `Student`).
   - Submitting after `assignment.dueDate` is rejected with `409 Conflict`.
   - Resubmitting while `status == SUBMITTED` updates the existing submission's `code`, `submitAt`, and `status = SUBMITTED`.
   - Once a submission is `GRADED`, student resubmission is rejected with `409 Conflict` (marks and feedback are preserved; there is no reopening endpoint or attempt history).
   - **Incomplete DB item:** A database-level unique constraint on `submission(assignment_id, student_id)` has not yet been added pending duplicate-data verification on production.

### 8.2 Assignment Endpoints

#### `GET /api/assignments`

- **Controller / Method:** `AssignmentController#getAssignments(status, sectionId, pageable)`
- **Purpose:** Paginated assignment list filtered at DB level.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` sees all assignments; `TEACHER` sees only assignments where `teacher.id == currentTeacher.id`.
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Query Params:** `status` (`DRAFT` or `PUBLISHED`, optional), `sectionId` (`Long`, optional), Spring `Pageable`.
- **Response (`200 OK`, `Page<AssignmentDTO>`):**
  ```json
  {
    "content": [
      {
        "id": 3,
        "title": "Binary Search Tree",
        "description": "Implement BST insert and search",
        "starterCode": "public class Main {}",
        "languageId": 1,
        "sectionIds": [10],
        "dueDate": "2026-12-20T23:59:00",
        "maxScore": 100,
        "status": "PUBLISHED",
        "teacherId": 5
      }
    ]
  }
  ```
- **Errors:** `400` invalid `status`; `401` / `403`.

#### `POST /api/assignments`

- **Controller / Method:** `AssignmentController#createAssignment(AssignmentCreateRequest)`
- **Purpose:** Create a new `DRAFT` assignment owned by the authenticated teacher.
- **Access:** Authenticated, `@PreAuthorize("hasRole('TEACHER')")` (`ADMIN` gets `403`)
- **Ownership Restrictions (Service):** Every section in `sectionIds` must be owned by the calling teacher (`section.teacher != null && section.teacher.id == teacher.id`).
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`AssignmentCreateRequest`):**
  - `title` (`String`, required, `@NotBlank`)
  - `description` (`String`, required, `@NotBlank`)
  - `starterCode` (`String`, optional)
  - `languageId` (`Long`, required, `@NotNull`)
  - `sectionIds` (`List<Long>`, required, `@NotEmpty`)
  - `dueDate` (`LocalDateTime`, required, `@NotNull`)
  - `maxScore` (`Integer`, optional, `@Positive` if provided; defaults to `100`)
- **Response (`201 Created`, `AssignmentDTO`)**
- **Errors:** `400` validation failure or unknown `sectionIds` entry; `401` / `403` non-teacher or unowned/unassigned section; `404` `"Language not found"`.

#### `GET /api/assignments/{id}`

- **Controller / Method:** `AssignmentController#getAssignment(id)`
- **Purpose:** Get a single assignment.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Ownership / Visibility Restrictions (Service):**
  - `ADMIN`: any assignment (draft or published).
  - `TEACHER`: own assignments only (`403` otherwise).
  - `STUDENT`: only `PUBLISHED` assignments assigned to their current section (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `AssignmentDTO`)**
- **Errors:** `401` / `403`; `404` `"Assignment not found"`.

#### `PUT /api/assignments/{id}`

- **Controller / Method:** `AssignmentController#updateAssignment(id, AssignmentUpdateRequest)`
- **Purpose:** Partially update an assignment.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any assignment; `TEACHER` own assignment only (`403` otherwise). When `TEACHER` updates `sectionIds` on a `DRAFT`, all sections must belong to that teacher.
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`AssignmentUpdateRequest`):** All fields optional:
  - `title` (`String`), `description` (`String`), `starterCode` (`String`), `dueDate` (`LocalDateTime`), `maxScore` (`Integer`, `@Positive`), `languageId` (`Long`), `sectionIds` (`List<Long>`).
- **Response (`200 OK`, `AssignmentDTO`)**
- **Errors:** `400` invalid `maxScore` or invalid `sectionIds`; `401` / `403`; `404` assignment/language not found; `409` changing `languageId` or `sectionIds` on a non-`DRAFT` assignment, or lowering `maxScore` below an existing `GRADED` submission's marks on a `PUBLISHED` assignment.

#### `DELETE /api/assignments/{id}`

- **Controller / Method:** `AssignmentController#deleteAssignment(id)`
- **Purpose:** Delete an assignment.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any; `TEACHER` own assignment only (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response:** `204 No Content`
- **Errors:** `401` / `403`; `404` `"Assignment not found"`; `409` `"Published assignment has submissions"`.

#### `PUT /api/assignments/{id}/publish`

- **Controller / Method:** `AssignmentController#publishAssignment(id)`
- **Purpose:** Transition assignment status to `PUBLISHED` after validation.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any; `TEACHER` own assignment only.
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `AssignmentDTO`)**
- **Errors:** `400` empty sections, non-future `dueDate`, or inactive/missing language; `401` / `403`; `404` `"Assignment not found"`.

#### `GET /api/assignments/student`

- **Controller / Method:** `AssignmentController#getStudentAssignments()`
- **Purpose:** List `PUBLISHED` assignments for the current student's section, enriched with `submissionStatus`.
- **Access:** Authenticated, `@PreAuthorize("hasRole('STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Response (`200 OK`, `List<AssignmentWithStatusDTO>`):** Returns `[]` if student has `section == null`. `submissionStatus` is `"PENDING"`, `"SUBMITTED"`, or `"GRADED"`.
  ```json
  [
    {
      "id": 3,
      "title": "Binary Search Tree",
      "description": "Implement BST insert and search",
      "starterCode": "public class Main {}",
      "languageId": 1,
      "sectionIds": [10],
      "dueDate": "2026-12-20T23:59:00",
      "maxScore": 100,
      "status": "PUBLISHED",
      "teacherId": 5,
      "submissionStatus": "PENDING"
    }
  ]
  ```
- **Errors:** `401` / `403`; `409` if student profile missing.

#### `POST /api/assignments/{id}/sections/{sectionId}`

- **Controller / Method:** `AssignmentController#assignSection(id, sectionId)`
- **Purpose:** Attach a section to a `DRAFT` assignment.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `TEACHER` must own both the assignment and the section (`section.teacher != null && section.teacher.id == teacher.id`).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long` assignmentId), `sectionId` (`Long`)
- **Response:** `204 No Content`
- **Errors:** `401` / `403`; `404` assignment or section not found; `409` assignment is not `DRAFT`.

#### `DELETE /api/assignments/{id}/sections/{sectionId}`

- **Controller / Method:** `AssignmentController#unassignSection(id, sectionId)`
- **Purpose:** Detach a section from a `DRAFT` assignment.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any; `TEACHER` own assignment only.
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long` assignmentId), `sectionId` (`Long`)
- **Response:** `204 No Content`
- **Errors:** `401` / `403`; `404` `"Assignment not found"`; `409` assignment is not `DRAFT`.

#### `GET /api/assignments/{id}/submissions`

- **Controller / Method:** `AssignmentController#getAssignmentSubmissions(id)`
- **Purpose:** List submissions for an assignment.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Ownership Restrictions (Service):**
  - `ADMIN`: all submissions for `id`.
  - `TEACHER`: all submissions for `id` if teacher owns the assignment (`403` otherwise).
  - `STUDENT`: returns a 0- or 1-element list containing only their own submission for `id`.
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long` assignmentId)
- **Response (`200 OK`, `List<SubmissionDTO>`)**
- **Errors:** `401` / `403`; `404` `"Assignment not found"` (for `TEACHER`).

---

## 9. Submission Management Module (`SubmissionController`)

Controller: `com.virtualLaboratory.controllers.SubmissionController` (`/api/submissions`)

### `GET /api/submissions`

- **Controller / Method:** `SubmissionController#getSubmissions(assignmentId, status, sectionId, pageable)`
- **Purpose:** Paginated submissions with DB-level filtering and sorting.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` sees all submissions; `TEACHER` sees only submissions belonging to their own assignments.
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Query Params:** `assignmentId` (`Long`, optional), `status` (`SUBMITTED` or `GRADED`, optional), `sectionId` (`Long`, optional), Spring `Pageable`.
- **Response (`200 OK`, `Page<SubmissionDTO>`):**
  ```json
  {
    "content": [
      {
        "id": 12,
        "assignmentId": 3,
        "studentId": 7,
        "studentName": "Jane Student",
        "code": "public class Main {}",
        "submitAt": "2026-12-06T14:30:00",
        "marks": 90,
        "feedback": "Good solution",
        "status": "GRADED",
        "stdout": null,
        "stderr": null,
        "exitCode": null,
        "executionMs": null
      }
    ]
  }
  ```
- **Errors:** `400` invalid `status`; `401` / `403`.

### `POST /api/submissions`

- **Controller / Method:** `SubmissionController#createSubmission(SubmissionCreateRequest)`
- **Purpose:** Submit or update (resubmit while ungraded) a student's code for a published assignment.
- **Access:** Authenticated, `@PreAuthorize("hasRole('STUDENT')")`
- **Ownership Restrictions (Service):** Student must belong to a section assigned to the `PUBLISHED` assignment.
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`SubmissionCreateRequest`):**
  - `assignmentId` (`Long`, required, `@NotNull`)
  - `code` (`String`, required, `@NotBlank`, `@Size(max = 65536)`)
  - `languageId` (`Long`, required, `@NotNull` — must match `assignment.language.id`)
  ```json
  {
    "assignmentId": 3,
    "code": "public class Main { public static void main(String[] args) {} }",
    "languageId": 1
  }
  ```
- **Response (`201 Created`, `SubmissionDTO`)**
- **Business Rules:**
  - Acquires pessimistic write lock on the `Student` row (`findLockedById`) to prevent concurrent duplicate inserts.
  - Rejects (`403`) if assignment is `DRAFT` or not assigned to student's section.
  - Rejects (`409`) if `LocalDateTime.now().isAfter(assignment.dueDate)`.
  - Rejects (`400`) if `languageId` does not match assignment's language.
  - Rejects (`409`) if any existing submission for `(assignment, student)` is already `GRADED`.
  - Otherwise updates the existing `SUBMITTED` submission or creates a new one.
- **Errors:** `400` validation failure or language mismatch; `401` / `403`; `404` assignment or language not found; `409` past due date or already graded.

### `POST /api/submissions/run`

- **Controller / Method:** `SubmissionController#runSubmission(SubmissionRunRequest)`
- **Purpose:** **Code execution stub** (Judge0 / live execution is **not implemented**).
- **Access:** Authenticated, `@PreAuthorize("hasRole('STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Request Body (`SubmissionRunRequest`):**
  - `code` (`String`, required, `@NotBlank`, `@Size(max = 65536)`)
  - `languageId` (`Long`, required, `@NotNull`)
  - `stdin` (`String`, optional)
- **Response (`200 OK`, `SubmissionRunResponse`):** Always returns fixed stub output:
  ```json
  {
    "stdout": "Code received successfully!\n\nCode execution is temporarily unavailable.",
    "stderr": "",
    "exitCode": -1,
    "executionMs": 0
  }
  ```
- **Errors:** `400` validation failure or inactive language (`"Language is not active"`); `401` / `403`; `404` `"Language not found"`.

### `GET /api/submissions/{id}`

- **Controller / Method:** `SubmissionController#getSubmission(id)`
- **Purpose:** Retrieve a single submission including submitted `code`.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")`
- **Ownership Restrictions (Service):**
  - `ADMIN`: any submission.
  - `TEACHER`: only submissions belonging to their own assignments (`403` otherwise).
  - `STUDENT`: only their own submission (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `id` (`Long`)
- **Response (`200 OK`, `SubmissionDTO`)**
- **Errors:** `401` / `403`; `404` `"Submission not found"`.

### `PUT /api/submissions/{id}/grade`

- **Controller / Method:** `SubmissionController#gradeSubmission(id, SubmissionGradeRequest)`
- **Purpose:** Grade (or re-grade) a submission, setting `marks`, `feedback`, and `status = GRADED`.
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any submission; `TEACHER` only submissions for their own assignments (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`, `Content-Type: application/json`
- **Path Params:** `id` (`Long`)
- **Request Body (`SubmissionGradeRequest`):**
  - `score` (`Integer`, required, `@NotNull`, `@Min(0)`)
  - `feedback` (`String`, optional)
  ```json
  {
    "score": 95,
    "feedback": "Clean and efficient solution"
  }
  ```
- **Response (`200 OK`, `SubmissionDTO`)**
- **Errors:** `400` validation failure or `score > assignment.maxScore` (`"Score exceeds max score"`); `401` / `403`; `404` `"Submission not found"`.

### `GET /api/submissions/my`

- **Controller / Method:** `SubmissionController#getMySubmissions()`
- **Purpose:** Return all submissions belonging to the authenticated student.
- **Access:** Authenticated, `@PreAuthorize("hasRole('STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Response (`200 OK`, `List<SubmissionDTO>`)**
- **Errors:** `401` / `403`.

---

## 10. Analytics Module (`AnalyticsController`)

Controller: `com.virtualLaboratory.controllers.AnalyticsController` (`/api/analytics`)

### `GET /api/analytics/admin`

- **Controller / Method:** `AnalyticsController#getAdminAnalytics()`
- **Purpose:** Platform-wide entity counts.
- **Access:** Authenticated, `@PreAuthorize("hasRole('ADMIN')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Response (`200 OK`, `AdminAnalyticsDTO`):**
  ```json
  {
    "totalUsers": 120,
    "totalTeachers": 10,
    "totalStudents": 108,
    "totalBatches": 3,
    "totalSections": 6,
    "totalLanguages": 4,
    "totalSubmissions": 340
  }
  ```
- **Errors:** `401` / `403`.

### `GET /api/analytics/teacher`

- **Controller / Method:** `AnalyticsController#getTeacherAnalytics(sectionId)`
- **Purpose:** Teacher dashboard metrics with optional section filter and percentage-normalized scores.
- **Access:** Authenticated, `@PreAuthorize("hasRole('TEACHER')")` (`ADMIN` gets `403`)
- **Ownership Restrictions (Service):** When `sectionId` is provided, verifies section exists (`404`) and belongs to the authenticated teacher (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Query Params:** `sectionId` (`Long`, optional)
- **Response (`200 OK`, `TeacherAnalyticsDTO`):**
  - `assignmentCount`: count of teacher's assignments (filtered by `sectionId` if supplied)
  - `submissionCount`: count of submissions on teacher's assignments (filtered by student's `sectionId` if supplied)
  - `pendingGrade`: count of `SUBMITTED` submissions
  - `avgScore`: average percentage `(marks * 100.0) / maxScore` (clamped `0..100`), or `null` if none graded
  - `scoreDistribution`: 5-element `List<Integer>` for percentage buckets `0-20%`, `21-40%`, `41-60%`, `61-80%`, `81-100%`
  ```json
  {
    "assignmentCount": 4,
    "submissionCount": 25,
    "pendingGrade": 5,
    "avgScore": 84.5,
    "scoreDistribution": [0, 1, 3, 8, 13]
  }
  ```
- **Errors:** `401` / `403`; `404` section not found.

### `GET /api/analytics/student`

- **Controller / Method:** `AnalyticsController#getStudentAnalytics()`
- **Purpose:** Student dashboard metrics.
- **Access:** Authenticated, `@PreAuthorize("hasRole('STUDENT')")`
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Response (`200 OK`, `StudentAnalyticsDTO`):**
  - `pending`: count of `PUBLISHED` assignments in student's section with no submission by this student
  - `submitted`: count of `SUBMITTED` submissions
  - `graded`: count of `GRADED` submissions
  - `avgScore`: average percentage `(marks * 100.0) / maxScore`, or `null`
  - `streak`: **`null`** (not implemented)
  - `rank`: **`null`** (not implemented)
  ```json
  {
    "pending": 2,
    "submitted": 1,
    "graded": 3,
    "avgScore": 88.33,
    "streak": null,
    "rank": null
  }
  ```
- **Errors:** `401` / `403`.

### `GET /api/analytics/sections/{sectionId}`

- **Controller / Method:** `AnalyticsController#getSectionAnalytics(sectionId)`
- **Purpose:** Detailed analytics for a specific section (bulk-loaded submissions, percentage-normalized metrics).
- **Access:** Authenticated, `@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")`
- **Ownership Restrictions (Service):** `ADMIN` any section; `TEACHER` own sections only (`403` otherwise).
- **Headers:** `Authorization: Bearer <jwt-token>`
- **Path Params:** `sectionId` (`Long`)
- **Response (`200 OK`, `SectionAnalyticsDTO`):**
  - `completionRate`: `min(100.0, uniqueStudentAssignmentPairs * 100.0 / (sectionStudents * publishedAssignments))`, or `null` if either count is `0`
  - `topStudentIds`: top 5 student IDs sorted by average normalized percentage (graded submissions)
  - `scoreHistogram`: 5 buckets (`"0-20%"`, `"21-40%"`, `"41-60%"`, `"61-80%"`, `"81-100%"`)
  - `languageUsage`: `[{ "languageId": ..., "count": ... }]` sorted by `languageId`
  ```json
  {
    "sectionId": 10,
    "completionRate": 75.0,
    "topStudentIds": [7, 12],
    "scoreHistogram": [
      {"bucket": "0-20%", "count": 0},
      {"bucket": "21-40%", "count": 1},
      {"bucket": "41-60%", "count": 2},
      {"bucket": "61-80%", "count": 5},
      {"bucket": "81-100%", "count": 7}
    ],
    "languageUsage": [
      {"languageId": 1, "count": 15}
    ]
  }
  ```
- **Errors:** `401` / `403`; `404` `"Section not found"`.

---

## 11. Global Error Handling & Pagination Reference (`ApiExceptionHandler`)

Standard JSON error body (`{"error": "<msg>", "message": "<msg>"}`), except Bean Validation / constraint violations which return field-to-message maps:

| Status | Trigger / Exception | Response Shape |
| --- | --- | --- |
| `400` | `MethodArgumentNotValidException` / `ConstraintViolationException` | `{ "<fieldOrPath>": "<validation message>" }` |
| `400` | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `MissingPathVariableException`, `BadRequestException`, `IllegalArgumentException` (without `"not found"`) | `{"error": "...", "message": "..."}` |
| `401` | Missing/invalid/revoked JWT (`AuthenticationEntryPoint`), `BadCredentialsException`, `DisabledException`, `AuthenticationException`, `UnauthorizedException` | `{"error": "...", "message": "..."}` |
| `403` | `AccessDeniedException` (`@PreAuthorize`) or service-level ownership/role check | `{"error": "Access denied", "message": "Access denied"}` (or specific `ResponseStatusException` reason) |
| `404` | `ResourceNotFoundException`, `NoResourceFoundException`, `NoHandlerFoundException`, `ResponseStatusException(404)`, `IllegalArgumentException` containing `"not found"` | `{"error": "...", "message": "..."}` |
| `405` | `HttpRequestMethodNotSupportedException` | `{"error": "HTTP method not supported", "message": "HTTP method not supported"}` |
| `409` | `ConflictException`, `IllegalStateException`, `DataIntegrityViolationException`, `ResponseStatusException(409)` | `{"error": "...", "message": "..."}` |
| `415` | `HttpMediaTypeNotSupportedException` | `{"error": "Unsupported media type", "message": "Unsupported media type"}` |
| `500` | Unhandled `Exception` (logged server-side with random `errorId`, no internal details returned) | `{"error": "Internal server error", "message": "Internal server error"}` |

Common Spring `Pageable` query parameters (used on `GET /api/users`, `GET /api/sections`, `GET /api/assignments`, `GET /api/submissions`):

```text
page=0&size=20&sort=id,desc
```

---

## 12. Known Incomplete Items & Implementation Notes

- **Judge0 / Code Execution (`POST /api/submissions/run`, `GET /api/system/judge0-health`):**
  - `POST /api/submissions/run` is a fixed stub returning `"Code execution is temporarily unavailable."` with `exitCode = -1`.
  - `SecurityConfig` permits `GET /api/system/judge0-health`, but no controller implements it (`404`).
- **Student Analytics `streak` and `rank` (`GET /api/analytics/student`):** Unimplemented; return `null`.
- **Assignment Unpublish / Archive & Submission Attempt History:** Not implemented (`DRAFT` and `PUBLISHED` only; single submission per `(assignment, student)`).
- **Database Schema Management:** `spring.jpa.hibernate.ddl-auto=update` is active with no Flyway/Liquibase migrations. The `(assignment_id, student_id)` uniqueness constraint on `submission` is enforced in service code via `Student` row locking and is awaiting production duplicate-data verification before adding a DB constraint.
- **Unused Legacy Class:** `TeacherService` exists as an empty class with no endpoints; `Admin` and `Deen` entities exist alongside `User.Role` legacy values (`Deen`, `Coordinator`).
- **Delete No-Op Edge Cases:** `DELETE /api/languages/{id}`, `DELETE /api/sections/{id}/students/{studentId}`, and `DELETE /api/assignments/{id}/sections/{sectionId}` return `204` even if the target language/enrollment/association is absent rather than `404`.

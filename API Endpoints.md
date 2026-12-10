# API Endpoints

## Authentication (`/api/v1/auth`)

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|----------------|
| POST | `/api/v1/auth/login` | Authenticates a user and issues a short-lived access token plus a long-lived refresh token. Creates a new session record tagged with device IP and User-Agent. | No |
| POST | `/api/v1/auth/refresh-token` | Exchanges a valid refresh token for a new access token. The refresh token is rotated (old one invalidated). | No |
| POST | `/api/v1/auth/logout` | Revokes all active sessions for the current authenticated user. | Yes |
| POST | `/api/v1/auth/logout-all` | Revokes every active refresh token belonging to the authenticated user, ending all sessions across every device. | Yes |
| GET | `/api/v1/auth/sessions` | Returns all currently active (non-expired, non-revoked) login sessions for the authenticated user, including device name, type, IP address, and creation time. | Yes |
| DELETE | `/api/v1/auth/sessions/{sessionId}` | Ends one specific device's session by its session ID, without affecting other active sessions. A user may only revoke their own sessions. | Yes |

## Current user (`/api/v1/users/me`)

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|----------------|
| GET | `/api/v1/users/me` | Returns the authenticated caller's own profile (`UserResponse`), resolved from the access token. The login response only contains tokens, so clients call this right after login to populate the session with id/name/roles/etc. | Yes |

## Tasks (`/api/v1/tasks`)

All endpoints require a bearer token (`Authorization: Bearer <accessToken>`). Every response is wrapped in the standard envelope:

```ts
type ApiResponse<T> = {
  status?: string
  message: string
  success: boolean
  data: T
  metadata?: unknown
  timestamp: string // ISO instant
}
```

Shared enums:

```ts
type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'IN_REVIEW' | 'APPROVED' | 'REJECTED' | 'DONE' | 'BLOCKED' | 'CANCELLED'
type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
```

`TaskResponse` (returned by every endpoint below, either alone or inside a page):

```ts
type TaskResponse = {
  id: string          // UUID
  taskCode: string
  title: string
  description: string | null
  status: TaskStatus
  priority: Priority
  creator: UserRef | null
  assignedBy: UserRef | null
  assignee: UserRef | null
  department: DepartmentRef
  parentTaskId: string | null   // UUID
  startDate: string | null      // LocalDateTime, e.g. "2026-08-15T09:00:00"
  dueDate: string | null        // LocalDate, e.g. "2026-08-20"
  completedAt: string | null    // LocalDate
  createdAt: string             // Instant
  updatedAt: string             // Instant
  progress: number | null
}

type UserRef = { id: string; name: string; email: string; avatarUrl: string | null }
type DepartmentRef = { id: string; name: string }
```

---

### 1. Create task

`POST /api/v1/tasks` — requires authority `tasks:create`

Request body (`CreateTaskRequest`):

```ts
type CreateTaskRequest = {
  title: string            // required, max 500 chars
  description?: string
  priority: Priority       // required
  status?: TaskStatus      // accepted but ignored — server always creates as TODO
  departmentId: string     // required, UUID
  assigneeId?: string      // UUID — if set, task is assigned immediately and an assignment notification fires
  parentTaskId?: string    // UUID
  startDate?: string       // LocalDate, must be today or future
  dueDate?: string         // LocalDate, must be today or future
  estimatedHours?: number
  tags?: string[]
}
```

Response: `201 Created`, `ApiResponse<TaskResponse>`.
Errors: `400` validation failure, `403` missing `tasks:create` (or missing assign permission when `assigneeId` is set), `404` department/assignee not found.

### 2. Search / list tasks

`GET /api/v1/tasks` — no explicit authority required; results are scoped server-side to what the caller is permitted to see (own tasks / team / department / all, based on their permissions).

Query params — all optional, combine with AND (`TaskFilterRequest`), plus standard Spring pagination/sort params:

```ts
type TaskSearchParams = {
  taskStatus?: TaskStatus
  priority?: Priority
  departmentId?: string   // UUID
  positionId?: string     // UUID, the primary assignee's position
  assigneeId?: string     // UUID
  createdById?: string    // UUID
  titleContains?: string  // case-insensitive substring match on title
  page?: number            // default 0
  size?: number             // default 20
  sort?: string             // e.g. "createdAt,desc"
}
```

Response: `200`, `ApiResponse<PageResponse<TaskResponse>>` where:

```ts
type PageResponse<T> = {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
  empty: boolean
}
```

### 3. Get a task

`GET /api/v1/tasks/{id}` — no explicit authority required; service rejects with `403` if the caller can't view this specific task (not creator/assignee/department/no view-all permission).

Response: `200`, `ApiResponse<TaskResponse>`.
Errors: `403`, `404` task not found.

### 4. Update a task

`PUT /api/v1/tasks/{id}` — does **not** change status or assignee; only editable fields below.

Request body (`UpdateTaskRequest`):

```ts
type UpdateTaskRequest = {
  title: string          // required, max 500 chars
  description?: string
  priority: Priority     // required
  dueDate?: string       // LocalDate — no future/present restriction, editing an overdue task is allowed
}
```

Response: `200`, `ApiResponse<TaskResponse>`.
Errors: `400` validation, `403` not permitted, `404` task not found.

### 5. Assign a task

`PATCH /api/v1/tasks/{id}/assignee` — requires authority `tasks:assign:all` or `tasks:assign:department`

Request body (`AssignTaskRequest`):

```ts
type AssignTaskRequest = {
  assigneeId: string   // required, UUID
}
```

Response: `200`, `ApiResponse<TaskResponse>`. Fires a "task assigned" notification to the new assignee.
Errors: `400` missing assigneeId, `403` not permitted (e.g. department-scoped assigner and assignee outside their department), `404` task/assignee not found.

### 6. Change task status

`PATCH /api/v1/tasks/{id}/status` — no explicit controller-level authority; the workflow engine enforces which transitions the caller may perform (e.g. only the assignee can move `TODO → IN_PROGRESS`, only a reviewer can move `IN_REVIEW → APPROVED/REJECTED`).

Request body — plain object, not a typed DTO:

```ts
type ChangeStatusRequest = {
  status: TaskStatus   // target status, e.g. "IN_PROGRESS"
}
```

Response: `200`, `ApiResponse<TaskResponse>`. Fires a "status changed" notification to the assignee if the actor isn't the assignee themselves.
Errors: `400` invalid/missing status or illegal transition, `403` not permitted for this transition, `404` task not found, `409` if the task was modified concurrently (optimistic-lock conflict — reload and retry).

Valid transitions:

```
TODO        → IN_PROGRESS, CANCELLED
IN_PROGRESS → IN_REVIEW, CANCELLED
IN_REVIEW   → APPROVED, REJECTED
REJECTED    → IN_PROGRESS, CANCELLED
APPROVED    → DONE
DONE        → (terminal)
CANCELLED   → (terminal)
```

---

## Reports and performance: department / position filter

Every report and performance endpoint accepts the same two optional query params (`ReportFilter`). They combine with AND, and either can be left out.

| Param | Type | Notes |
|---|---|---|
| `departmentId` | uuid | Only this department |
| `positionId` | uuid | Only this position |

### Who may use which values

Permission `reports:view:all` (seeded in `V35`, granted to ADMIN) controls the full view. The ADMIN role always counts as holding it. Grant it to any other role that needs the same view (HR, a reporting role).

| Caller | Allowed |
|---|---|
| ADMIN, or holds `reports:view:all` | Any department, any position, or both. With neither: the whole company. |
| Everyone else | Their own department or one they manage, optionally narrowed to a position in it. Default (no `departmentId`): their own department. |

Errors:
- `403`: a department, or a position, outside the caller's own and managed departments.
- `400`: `positionId` belongs to a different department than `departmentId`. Also returned when the caller has no department of their own and gives no `departmentId`, unless they manage exactly one department (that one is used).
- `404`: unknown `departmentId` or `positionId`.

The rule lives in one place on the server, `report/ReportScopeResolver`.

### Endpoints

| Endpoint | Who | `departmentId` means | `positionId` means | Other params | No filter gives |
|---|---|---|---|---|---|
| `GET /api/v1/performance/leaderboard` | signed in; the scope rule above applies | the person's department | the person's position | `from`, `to` (yyyy-MM-dd, inclusive; default: the current month), `limit` | whole company (full view) / own department (everyone else) |
| `GET /api/v1/dashboard/summary` | ADMIN or `reports:view:all` (`403` otherwise) | the task's department | the primary assignee's position | `managerId` (tasks that user assigned), `employeeId` (primary assignee or collaborator), `startDate`, `endDate` (created date, business timezone Asia/Phnom_Penh) | whole company |
| `GET /api/v1/tasks/me/assigned-kpi` | signed in; covers only tasks the caller assigned, so any value is allowed | the task's department | the primary assignee's position | `from`, `to` (due date, inclusive) | every task the caller assigned |
| `GET /api/v1/tasks`, `GET /api/v1/tasks/counts` | signed in; the usual task visibility scope applies | the task's department | the primary assignee's position | see Search tasks | — |

Examples:

```
GET /api/v1/performance/leaderboard?positionId=<uuid>&from=2026-12-01&to=2026-12-31
GET /api/v1/dashboard/summary?departmentId=<uuid>&positionId=<uuid>
GET /api/v1/tasks/me/assigned-kpi?departmentId=<uuid>&from=2026-12-01&to=2026-12-31
```

### Leaderboard response

`departmentId` / `departmentName` are `null` when the ranking isn't limited to one department, and `positionId` / `positionName` are `null` when it isn't limited to one position. `departmentAverage` is the average raw score of the people listed. Scores blend toward a fixed baseline for people with few tasks, so they compare fairly across departments.

```json
{
  "departmentId": "uuid | null",
  "departmentName": "string | null",
  "positionId": "uuid | null",
  "positionName": "string | null",
  "period": null,
  "from": "2026-12-01",
  "to": "2026-12-31",
  "departmentAverage": 78.4,
  "minTasksForRating": 3,
  "weights": { "onTime": 30, "quality": 25, "completion": 20, "overdue": 15, "speed": 10 },
  "entries": [ /* rated people by rank, then the unrated by name */ ]
}
```

### Pick lists

Use `GET /api/v1/departments/tree` (active departments → positions → members). Any signed-in user can read it. `GET /api/v1/positions` is ADMIN-only at the URL level, so a non-admin holding `reports:view:all` gets `403` there.

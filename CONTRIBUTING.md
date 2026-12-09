# Contributing

## Code conventions

Checkstyle (`config/checkstyle/checkstyle.xml`) enforces the mechanical rules; `./gradlew build` fails on a violation.

### Structure

- Each feature module (`task`, `booking`, `user`, …) has `controller / service / repository / dto / entity / exception`.
- Controllers stay thin: validate input, call one service method, wrap the result in `ApiResponse`.
- Controllers never use repositories or entities; they take request DTOs and return response DTOs.

### Services

- Every `@Service` is an interface plus an implementation:
  - `task/service/TaskService.java`: the interface, with the javadoc for each method.
  - `task/service/impl/TaskServiceImpl.java`: `@Service class TaskServiceImpl implements TaskService`, `@Override` on each method.
- Other classes depend on the interface (`private final TaskService taskService`), never on the `Impl`.
- Constants, nested types and static helpers that callers use (`TaskAuditService.values(...)`) go on the interface.
- Small `@Component` helpers in `service` (policies, resolvers, `PerformanceScoreCalculator`) stay plain classes.
- Tests of an implementation live in its `impl` test package and are named after it (`TaskServiceImplTest`).
- Constructor injection only (`@RequiredArgsConstructor` + `private final`), never `@Autowired` on fields.
- Don't modify request DTOs inside a service; compute a local value instead.
- Keep methods under 60 lines (Checkstyle enforces it). When a method does several things, give each a named private method.

### Shared rules: one home each

- Task status groups live on `TaskStatus`: `isCompleted()`, `isFinished()`, `owesWork()` and the matching sets.
  Don't write `status == DONE || status == APPROVED` again.
- Overdue: `task.isOverdueOn(today)` in memory, `TaskSpecifications.overdue(true, today)` in queries.
- "Today" and business-timezone dates come from `BusinessClock`. Never call `LocalDate.now()` or read
  `app.reminder.default-timezone` yourself.
- The current user: `SecurityUtils.getCurrentUser()`, or `SecurityUtils.orCurrentUser(principal)` when a
  principal may be passed in.

### Errors

Throw one of these; `GlobalExceptionHandler` turns each into a status and a stable `errorCode`.

| Status | Exception |
|---|---|
| 400 | `BadRequestException` (a business rule was broken; field format errors come from bean validation) |
| 403 | Spring's `AccessDeniedException`; for tasks, `UnauthorizedTaskAccessException` |
| 404 | `ResourceNotFoundException`, or a subclass such as `TaskNotFoundException` |
| 409 | `DuplicateResourceException`; task state: `TaskStateConflictException` with an error code |

Add a new exception class only when it needs a different status or `errorCode`, and make it a subclass of
the family above when it has the same meaning, so the existing handler covers it.

### Style

- Explicit imports, no `import x.*;` (static imports such as `Mockito.*` may use a wildcard).
- No inline fully qualified names (`java.util.List`) unless two types share a simple name.
- Comments explain *why*; the code shows *what*.

### Tests

- Every bug fix and new business rule gets a test.
- Run `./gradlew build` before pushing: it runs Checkstyle and the full test suite (needs PostgreSQL and MinIO;
  see `.github/workflows/ci.yml` for the settings CI uses).

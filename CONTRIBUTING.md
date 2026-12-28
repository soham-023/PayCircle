# Contributing to PayCircle

Thanks for helping improve PayCircle. This guide covers how to get a working setup, the conventions the codebase follows, and what a pull request needs before it is merged.

## Project layout

| Path | What lives there |
|---|---|
| `backend/` | Spring Boot 3 (Java 17) REST API, JPA entities, settlement engine |
| `frontend/` | React + Vite + Tailwind single-page app |
| `postman/` | Postman collection for the REST API |
| `.github/workflows/ci.yml` | CI: backend `mvn verify`, frontend `npm run build` |

## Getting set up

```bash
# Backend: tests run on in-memory H2, no Postgres needed
cd backend
mvn test

# Frontend
cd frontend
npm ci
npm run dev        # http://localhost:5173
npm run build      # what CI runs
```

To run the full stack locally, follow the Quick Start in the [README](README.md) (Docker Compose or local Postgres).

## Branches and commits

- Never push to `main` directly. Branch from `main` (`feature/...`, `fix/...`, `improve/...`) and open a pull request.
- Use [Conventional Commits](https://www.conventionalcommits.org/): `feat:`, `fix:`, `test:`, `refactor:`, `docs:`, `ci:`, `chore:`, with an optional scope such as `fix(payments): ...`.
- Keep each commit small and focused on one change, and make sure every commit compiles and passes tests on its own.

## Backend conventions

- **Authorization lives in the service layer.** Any endpoint that reads or changes group data must check membership with `GroupService.validateMembership(groupId, userId)` (403 when the caller is not a member). Data owned by one person (notifications, payment requests) is visible only to that person or the two parties on it.
- **Errors go through the exception types** in `com.paycircle.exception`: `BadRequestException` (400), `UnauthorizedException` (403), `ResourceNotFoundException` (404). `GlobalExceptionHandler` turns them into the standard error body; do not return ad-hoc error maps from controllers.
- **Money is `BigDecimal`, scale 2, `RoundingMode.HALF_UP`.** Never use `double` for amounts. Amount fields on request DTOs must keep the `@Digits(integer = 10, fraction = 2)` cap so they match the `NUMERIC(12,2)` columns.
- **Validate request DTOs with Bean Validation** (`@NotBlank`, `@Size`, `@Positive`, ...) and annotate the controller parameter with `@Valid`.
- **Tests:** plain Mockito unit tests (`@ExtendWith(MockitoExtension.class)`) for service logic; `@SpringBootTest` + MockMvc only when the HTTP layer itself is under test. Name test methods for the behaviour they check and add a `@DisplayName`.

## Frontend conventions

- Keep API calls in `src/services/api.js` and formatting helpers in `src/utils/formatters.js`.
- Run `npm run build` before opening a PR; CI fails on build errors.

## Pull request checklist

- [ ] `cd backend && mvn verify` passes
- [ ] `cd frontend && npm run build` passes (if the frontend changed)
- [ ] New behaviour has tests, and bug fixes have a test that failed before the fix
- [ ] README or API docs updated when an endpoint, rule or limit changes
- [ ] No secrets, `.env` files or build output committed

## Reporting bugs

Open an issue with the steps to reproduce, what you expected, what happened, and the API response or browser console output if there is one.

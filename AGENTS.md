# Repository Guidelines

## Project Structure & Module Organization

- `api/`: Java 25 / Spring Boot REST backend. Application code lives in `src/main/java/com/deso/api/`, configuration in `src/main/resources/`, and tests in `src/test/java/com/deso/api/`.
- `frontend/`: Next.js App Router with React, TypeScript, Tailwind CSS, `react-ui-lib` (installed from `react-ui-lib-0.1.4.tgz`), and `motion` for animations (import from `motion/react`). Routes, layouts, global styles, and favicon live in `src/app/`; system routes live in the `(sistema)` route group, `/login` sits outside it, and `src/proxy.ts` redirects to `/login` without a session. `@/*` resolves to `src/*`.
- `db/`: schema and seed script placeholders, `01-schema.sql` and `02-data.sql`.
- `diagramas/`: architecture, class, and database diagrams. `scrum/` contains backlog and sprint requirements; `git-conventions/` contains workflow guides.

Both applications currently contain starter code. Follow the planned backend separation: `controller` for HTTP, `service` for business rules, `dao` for persistence, and `model` for entities. Keep business rules in the backend.

## Build, Test, and Development Commands

Run commands inside the indicated application directory; there is no root build script.

- In `api/`, `./mvnw spring-boot:run` starts the API on port 8080; `./mvnw test` runs tests; `./mvnw clean package` tests and packages the application. Use `mvnw.cmd` on Windows.
- In `frontend/`, `npm install` installs dependencies; `npm run dev` starts development on port 3000; `npm run build` creates a production build; `npm start` serves that build; `npm run lint` runs ESLint.

## Coding Style & Naming Conventions

Match existing files: tabs in Java; two spaces, double quotes, and semicolons in TypeScript. Use PascalCase for Java classes and React components, camelCase for methods and variables, and lowercase Java packages. Preserve Next.js filenames such as `page.tsx` and `layout.tsx`. TypeScript uses strict mode; ESLint enables Next.js Core Web Vitals and TypeScript rules. No formatter is configured.

## Testing Guidelines

Use JUnit Jupiter and Spring Boot testing support; mirror production packages and name classes `*Tests`. The existing context test needs PostgreSQL available. The sprint plan targets JUnit/Mockito tests with at least 80% coverage in three services; coverage enforcement is not configured. No frontend test runner exists: run lint/build and manually verify affected flows.

## Commit & Pull Request Guidelines

History generally uses Conventional Commits: `feat:`, `fix:`, `test:`, `docs:`, and `chore:`. Use descriptive branches such as `feature/cu09-alta-puesto` or `core/entidades-y-daos-base`. PRs should reference the Jira/PBI or use case, describe behavior, record validation, and include screenshots for UI changes. Obtain teammate review before merging.

## Configuration

Configure PostgreSQL through `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`; defaults target local `deso_db`. Keep credentials in environment variables and ignored local files. Never put secrets in `NEXT_PUBLIC_*` variables, which are browser-visible.

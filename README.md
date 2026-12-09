# SiteSpend

![CI](../../actions/workflows/ci.yml/badge.svg) ![Deploy](../../actions/workflows/deploy.yml/badge.svg)

**Live demo: https://diljcsh390fss.cloudfront.net** (sign in with the demo accounts below, or create your own company)

Web app, native iOS app ([`ios/`](ios)), Spring Boot API and AWS infrastructure in one repository.

AI-native spend control for construction companies. Site teams photograph receipts and AI fills in the expense; finance approves against each project's budget; every project shows its budget runway: when the money runs out at the current pace.

The idea came from sales discovery calls with US construction and real estate firms. Their site teams paid for materials and subcontractors from the field, and finance only found out about budget overruns at month end.

## What it does

- **Companies and teams.** Anyone can sign up and create a company. Owners invite finance and site managers with one-time links (only a SHA-256 hash of each token is stored, links expire in 7 days). Every query is scoped to the caller's company, and the tests prove one company cannot read another's data.
- **Budget runway.** Each project shows approved and pending spend against its budget, plus a forecast of the run-out date from the last 30 days of approved spend. The arithmetic is deterministic and unit-tested; AI only explains it.
- **Budget enforcement.** Approving an expense locks the project row, sums what is already approved, and refuses with `409 Conflict` if it would exceed the budget. Nobody can review an expense they submitted.
- **Receipt scan (AI).** Upload a photo or PDF; the file is checked by its magic bytes, stored privately in S3, and read by Claude on Amazon Bedrock, which proposes vendor, amount, date and category. Every field the model returns is validated before it reaches the form.
- **Smart review flags (AI).** Exact duplicates are caught by a deterministic check at submit time. Everything else is reviewed in the background by Claude against the project's history, and anything odd is flagged in the approval queue with a one-line reason.
- **Ask your spend (AI).** Questions like "which project runs out first?" are answered from a read-only snapshot of the company's own data. The model never touches the database.
- **AI briefing.** A short, cached summary of which projects need attention and why.
- **AI cost cap.** Every model call goes through one gateway that meters token cost, enforces a hard monthly budget ($20) and per-company daily limits, and degrades gracefully: when AI is paused the rest of the app keeps working.

## Stack

| Layer | Technology |
| --- | --- |
| Frontend | React 19, TypeScript, Vite, Vitest, Testing Library |
| iOS | SwiftUI (iOS 17+), MVVM with `@Observable`, async/await, Swift Charts, Keychain, XCTest ([details](ios/README.md)) |
| Backend | Java 21, Spring Boot 3.5 (Web, Data JPA, Security, Validation), JWT (jjwt), AWS SDK v2 |
| AI | Claude Haiku 5.5 on Amazon Bedrock via the EU cross-Region inference profile (data stays in EU Regions), Converse API |
| Database | PostgreSQL 17, schema managed by Flyway migrations |
| Delivery | Docker multi-stage builds, Docker Compose, nginx, GitHub Actions CI |

```mermaid
flowchart LR
    U[Browser] --> N[nginx<br/>React app]
    N -- /api --> S[Spring Boot API<br/>JWT filter, role checks]
    S --> P[(PostgreSQL<br/>Flyway migrations)]
```

## Run it

You only need Docker:

```bash
docker compose up --build
```

Then open http://localhost:3000 and sign in with either demo account (password `demo1234`):

| Account | Role | Can |
| --- | --- | --- |
| `manager@sitespend.dev` | Site manager | Log expenses and scan receipts |
| `finance@sitespend.dev` | Finance | Create projects, approve or reject expenses, read AI flags |

Or create your own company from the sign-up page and invite teammates.

### Local development

```bash
# database
docker compose up db

# API on :8080 (needs JDK 21 and Maven)
cd backend && mvn spring-boot:run

# UI on :5173, proxies /api to :8080
cd frontend && npm install && npm run dev
```

## API

All endpoints except sign-in, sign-up and invite acceptance need `Authorization: Bearer <token>`. Every response is limited to the caller's company.

| Method | Path | Role | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/signup` | Anyone (rate limited) | Create a company and its owner |
| POST | `/api/auth/login` | Anyone (rate limited) | Get a JWT |
| GET | `/api/dashboard` | Any | Totals, monthly spend, categories, projects, recent activity |
| GET / POST | `/api/projects` | Any / Owner, finance | List or create projects, with budget runway forecasts |
| GET | `/api/expenses?status=` | Any | Company expenses, newest first |
| POST | `/api/projects/{id}/expenses` | Owner, site manager | Submit an expense (duplicate check runs here) |
| POST | `/api/receipts` | Owner, site manager | Upload a receipt; returns AI-extracted fields |
| GET | `/api/expenses/{id}/receipt` | Any | Five-minute link to the private receipt |
| GET | `/api/expenses/pending` | Owner, finance | Approval queue with AI flags |
| POST | `/api/expenses/{id}/approve` and `/reject` | Owner, finance | Review; `409` if over budget or your own expense |
| POST | `/api/ai/ask` | Any | Ask a question about the company's spend |
| GET | `/api/ai/insights` | Any | Cached AI briefing on budget risk |
| GET / POST | `/api/team`, `/api/team/invites` | Any / Owner | Members and one-time invite links |
| GET / POST | `/api/invites/preview`, `/api/invites/accept` | Anyone (rate limited) | Join a company from an invite link |
| DELETE | `/api/auth/account` | Any (not demo accounts) | Delete your account: personal data is anonymised, company records stay |

Errors share one shape: `{ status, message, fieldErrors, timestamp }`.

## Tests

```bash
cd backend && mvn verify      # JUnit 5: MockMvc integration tests on H2 + Mockito unit tests
cd frontend && npm test       # Vitest + Testing Library
cd ios && ./scripts/ci-test.sh  # XCTest on the iOS Simulator (macOS + Xcode)
```

CI runs all three suites (66 tests), the frontend linter, a secret scan and the Docker image builds on every push; the iOS tests run on GitHub's macOS runners.

## Deployment (AWS)

Production runs in `eu-central-1`, defined entirely as code in [`infra/`](infra) and deployed by GitHub Actions on every green build of `main`.

```mermaid
flowchart LR
    U[Browser] -- HTTPS --> CF[CloudFront<br/>TLS, security headers]
    CF -- /api/* --> ALB[Application Load Balancer<br/>accepts CloudFront only]
    CF -- everything else --> ALB
    ALB -- /api/* --> API[ECS Fargate<br/>Spring Boot API]
    ALB --> WEB[ECS Fargate<br/>nginx + React]
    API --> DB[(RDS PostgreSQL 17<br/>private subnets, encrypted)]
    API -.secrets.-> SM[Secrets Manager]
    GH[GitHub Actions] -- OIDC, no keys --> ECR[ECR] & CFN[CloudFormation]
```

| File | What it creates |
| --- | --- |
| `infra/bootstrap.yml` | One-time setup by an admin: ECR repositories, GitHub OIDC trust, a deploy role scoped to this repo's `production` environment, a CloudFormation execution role capped by a permissions boundary, and a monthly budget alert |
| `infra/app.yml` | VPC, security groups, RDS, ALB, CloudFront, ECS cluster, services and CPU autoscaling (1 to 2 API tasks) |
| `.github/workflows/deploy.yml` | Builds both images tagged with the commit SHA, pushes them to ECR and updates the stack |

### Security

- **No AWS keys anywhere.** GitHub Actions gets short-lived credentials through OpenID Connect, and only jobs in this repository's `production` environment can assume the deploy role.
- **Least privilege.** The deploy role can push to two ECR repositories and update one stack. CloudFormation runs as a separate role whose permissions boundary blocks creating IAM users or access keys and editing the deploy roles.
- **Secrets stay in AWS.** The database password is generated and rotated by RDS, the JWT key is generated by Secrets Manager, and both reach the containers as ECS secrets.
- **Layered network.** The database sits in subnets with no internet route and accepts only the API's security group. The API and web tasks accept only the load balancer, which accepts only CloudFront's address ranges.
- **Guard rails.** Encrypted storage, immutable image tags with scan-on-push, 7-day database backups, deletion protection, a final snapshot on delete, a deployment circuit breaker with automatic rollback, and a gitleaks secret scan on every push.

## Design decisions

- **Money is `BigDecimal` / `NUMERIC(14,2)`**, never floating point, so totals never pick up rounding errors.
- **Pessimistic lock on approval.** The budget check and the status change run in one transaction holding a row lock on the project, which closes the race where two approvals each pass the check separately.
- **Stateless JWT auth** with roles enforced by `@PreAuthorize` on each endpoint, so the API is safe even if the UI hides a button incorrectly.
- **Flyway owns the schema** and Hibernate never alters tables, so every schema change is a reviewed migration file.

## Roadmap

- Custom domain with an ACM certificate
- Per-category budgets and a monthly spend report export

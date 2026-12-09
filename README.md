# SiteSpend

![CI](../../actions/workflows/ci.yml/badge.svg) ![Deploy](../../actions/workflows/deploy.yml/badge.svg)

**Live demo: https://diljcsh390fss.cloudfront.net** (sign in with the demo accounts below)

Expense tracking for construction projects. Site managers log what they spend on each project, and finance approves or rejects every expense against the project's budget. The API refuses any approval that would take a project over budget.

The idea came from sales discovery calls with US construction and real estate firms. Their site teams paid for materials and subcontractors from the field, and finance only found out about budget overruns at month end.

## What it does

- **Two roles.** Site managers submit expenses. Finance creates projects and reviews the approval queue.
- **Budget enforcement.** Approving an expense locks the project row, sums what is already approved, and refuses the approval with `409 Conflict` if it would exceed the budget. Two reviewers approving at the same moment cannot both push a project over.
- **Live budget position.** Each project shows its approved spend, pending spend and remaining budget, with a green, amber or red bar once committed spend passes 80% or 100%.
- **Audit trail.** Every expense records who submitted it, who reviewed it, when, and the reason for any rejection.

## Stack

| Layer | Technology |
| --- | --- |
| Frontend | React 19, TypeScript, Vite, Vitest, Testing Library |
| Backend | Java 21, Spring Boot 3.5 (Web, Data JPA, Security, Validation), JWT (jjwt) |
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
| `manager@sitespend.dev` | Site manager | Submit expenses on any project |
| `finance@sitespend.dev` | Finance | Create projects, approve or reject expenses |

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

All endpoints except login need `Authorization: Bearer <token>`.

| Method | Path | Role | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | Anyone | Get a JWT |
| GET | `/api/auth/me` | Any signed-in user | Current user |
| GET | `/api/projects` | Any | Projects with budget position |
| GET | `/api/projects/{id}` | Any | One project |
| POST | `/api/projects` | Finance | Create a project |
| GET | `/api/projects/{id}/expenses` | Any | A project's expenses, newest first |
| POST | `/api/projects/{id}/expenses` | Site manager | Submit an expense |
| GET | `/api/expenses/pending` | Finance | Approval queue, oldest first |
| POST | `/api/expenses/{id}/approve` | Finance | Approve, or `409` if over budget |
| POST | `/api/expenses/{id}/reject` | Finance | Reject with a reason |

Errors share one shape: `{ status, message, fieldErrors, timestamp }`.

## Tests

```bash
cd backend && mvn verify      # JUnit 5: MockMvc integration tests on H2 + Mockito unit tests
cd frontend && npm test       # Vitest + Testing Library
```

CI runs both suites, the frontend linter and the Docker image builds on every push and pull request.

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
- Receipt photo upload to S3
- Per-category budgets and a monthly spend report export

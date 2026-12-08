# Architecture

```mermaid
flowchart LR
    B[Browser] --> N[Nginx / React SPA]
    N -->|/api/v1| S[Spring Security and REST controllers]
    S --> M[Feature services]
    M --> P[JPA repositories]
    M --> A[Audit service]
    P --> D[(MySQL 8.4)]
    A --> D
    F[Flyway] --> D
```

Controllers validate request DTOs and delegate to the relevant service. Services own transaction boundaries, map entities to DTOs, and persist administrative audit activity within the same transaction as the change. MySQL supplies unique and foreign-key constraints. Employee codes come from a locked transaction counter. Department, employee, and user updates require the caller’s version, backed by JPA optimistic locking. A separate database row serializes archive, account changes, session rotation, and last-administrator checks across backend instances. This limits parallelism on account writes in exchange for straightforward transaction ordering at portfolio scale.

Lists use an explicit pagination envelope and a stable ID tie-breaker. Cases such as organization counts and distribution are computed by database queries. Employee list responses omit salary. The self-profile endpoint derives the employee ID from the account associated with the bearer token.

```mermaid
erDiagram
    DEPARTMENTS ||--o{ EMPLOYEES : assigns
    EMPLOYEES o|--o| USERS : links
    USERS ||--o{ REFRESH_TOKENS : owns
    REFRESH_TOKENS o|--o| REFRESH_TOKENS : replaced_by
    USERS o|--o{ AUDIT_LOGS : acts
    DEPARTMENTS {
      bigint id PK
      varchar name UK
      bigint version
    }
    EMPLOYEES {
      bigint id PK
      varchar employee_code UK
      varchar email UK
      bigint department_id FK
      decimal salary
      varchar status
      bigint version
    }
    USERS {
      bigint id PK
      varchar email UK
      bigint employee_id FK
      varchar role
      boolean enabled
      boolean must_change_password
      bigint token_version
    }
    REFRESH_TOKENS {
      bigint id PK
      bigint user_id FK
      char token_hash UK
      varchar family_id
      timestamp expires_at
      timestamp revoked_at
    }
    AUDIT_LOGS {
      bigint id PK
      bigint actor_user_id FK
      varchar action
      varchar entity_type
      bigint entity_id
      varchar request_id
    }
```

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as EMS API
    participant D as MySQL
    B->>A: POST login with trusted Origin and credentials
    A->>D: Verify account and store opaque refresh hash
    A-->>B: Access JWT and HttpOnly refresh cookie
    B->>A: GET resource with bearer JWT
    A->>D: Check account, role, employment state and token version
    A-->>B: Authorized JSON result
    B->>A: POST refresh with cookie and trusted Origin
    A->>D: Lock and replace token within the same family
    A-->>B: New access JWT and refresh cookie
    B->>A: POST logout with refresh cookie and trusted Origin
    A->>D: Revoke refresh family
    A-->>B: 204 and expired cookie
```

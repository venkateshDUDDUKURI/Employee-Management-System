# REST API

The development base URL is `http://localhost:8080/api/v1`. The frontend reaches the same API at `/api/v1` via its own origin. Swagger UI serves the live contract, schemas, HTTP statuses, and examples. The [Postman collection](postman/EMS.postman_collection.json) includes an entry for every endpoint. Edit the local collection variables for credentials, resource IDs, and versions. Keep the cookie jar enabled for refresh and logout.

| Method and path | Access |
|---|---|
| POST `/auth/login`, `/auth/refresh`, `/auth/logout` | Trusted Origin or Referer. Refresh and logout use the session cookie. |
| GET `/auth/me`, POST `/auth/change-password` | Any bearer account, including temporary-password accounts |
| GET `/employees/me` | Any account with a linked employee |
| GET/POST `/employees`, GET/PUT `/employees/{id}` | Admin or HR. Archived records require Admin access. |
| PATCH `/employees/{id}/status` | Admin can archive and restore. HR can move between active and inactive. |
| DELETE `/employees/{id}?version=…` | Admin, soft archive |
| GET `/departments`, GET `/departments/{id}` | All roles |
| POST `/departments`, PUT/DELETE `/departments/{id}` | Admin. Delete requires a version and no referenced employees. |
| GET/POST `/users`, GET/PATCH `/users/{id}`, POST `/users/{id}/reset-password` | Admin |
| GET `/dashboard/summary` | Admin or HR. The archived count is restricted to Admin. |
| GET `/audit-logs` | Admin |

Account login email is independent of employee contact email. New non-demo accounts use a temporary password. Change it through `/auth/change-password` before making other protected requests. A successful own password change clears the cookie and invalidates past tokens. An admin reset also invalidates past tokens. Re-authenticate after a password change.

## Try with curl

Run from the project root after startup. The commands use Bash, curl, and jq. The cookie file is private and removed when the shell exits.

```bash
set -a
. ./.env
set +a
BASE="http://localhost:${BACKEND_PORT:-8080}"
umask 077
COOKIE=$(mktemp)
trap 'rm -f "$COOKIE"' EXIT

TOKEN=$(
  jq -n '{email:"admin@example.test",password:env.DEMO_ADMIN_PASSWORD}' |
    curl -fsS -c "$COOKIE" -H "Origin: $BASE" -H 'Content-Type: application/json' \
      --data-binary @- "$BASE/api/v1/auth/login" | jq -er .accessToken
)

curl -fsS -H "Authorization: Bearer $TOKEN" "$BASE/api/v1/dashboard/summary" | jq
curl -fsS -G -H "Authorization: Bearer $TOKEN" --data-urlencode 'search=Asha' \
  --data-urlencode 'sort=lastName,asc' "$BASE/api/v1/employees" | jq

TOKEN=$(
  curl -fsS -X POST -b "$COOKIE" -c "$COOKIE" -H "Origin: $BASE" \
    "$BASE/api/v1/auth/refresh" | jq -er .accessToken
)
curl -fsS -X POST -b "$COOKIE" -c "$COOKIE" -H "Origin: $BASE" "$BASE/api/v1/auth/logout"
unset TOKEN
```

In Swagger, execute login, copy the access token, and use **Authorize**. Browser requests supply the same-origin header automatically. In Postman or curl supply `Origin` explicitly on login, refresh, and logout. A Referer is accepted only when it resolves to a configured origin and Origin is absent. Bearer-only endpoints accept the Authorization header.

## Records, filters, and errors

Employee creation returns 201 and a Location header. Fields include names, email, optional phone, job title, department ID, hire date, decimal salary (INR), and an active/inactive status. Employees use server-generated codes. List responses omit salary. Fetch an authorized detail or self-profile endpoint for salary. PUT updates the record with a version, while PATCH changes status with a version. Restore an archived employee to active or inactive and separately enable the linked login if required. Department deletion checks references from all employees, including archived records.

Employee, account, and audit pagination uses zero-based `page` and `size` from 1 to 100, defaulting to 10. Results include `content`, `page`, `size`, `totalElements`, and `totalPages`. Employee filters are `search`, `departmentId`, and `status`. Employee sort permits `id`, `lastName`, `firstName`, `employeeCode`, `hireDate`, `email`, `jobTitle`, and `status` followed by `,asc` or `,desc`. Account sort permits `id`, `email`, `role`, and `enabled`. Audit accepts `entityType` and `action` and sorts newest first.

API rejections use `application/problem+json` with a title, status, detail, code, request ID, and optional validation field errors. Typical outcomes include 400 for invalid fields, 401 for missing, invalid, or invalidated credentials, 403 for unauthorized actions, 404 for an unavailable resource, 409 for stale versions or conflicts, 415 for an incorrect JSON content type, 429 for excessive sign-in attempts, and 500 for unexpected errors. On `STALE_VERSION`, reload the resource before retrying the update.

The five-minute login limit allows eight attempts per normalized email and socket client address and uses a bounded single-process map. A successful login clears its limit entry. JWTs have a 15-minute lifetime. Refresh tokens rotate within a seven-day absolute window. Reuse of a replaced token revokes the family. Logout revokes the cookie’s family, and an already issued access token remains valid until expiry unless account policy invalidates it sooner.

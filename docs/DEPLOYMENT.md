# Deployment and operations

## Profiles and bootstrap

The `dev` profile enables Swagger and a non-Secure refresh cookie for localhost HTTP. Demo data is opt-in via `DEMO_SEED`. Use `SPRING_PROFILES_ACTIVE=prod` with HTTPS origins. The production/default configuration uses Secure cookies and disables API documentation and demo seeding.

Inject `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_KEY`, and `ALLOWED_ORIGINS` through the service environment. Use a randomly generated database password and run `openssl rand -base64 32` for the HS256 key. On the initial production rollout, set `BOOTSTRAP_ADMIN_EMAIL` and a strong `BOOTSTRAP_ADMIN_PASSWORD`. Once an active admin exists, the bootstrap step is idempotent. Sign in, change the temporary password, and remove the two bootstrap inputs before subsequent deployments. Coordinate JWT key rotation with maintenance because it invalidates outstanding access tokens.

## Optional AWS architecture

1. Host the frontend and backend containers on a private Amazon EC2 instance. Use a public Application Load Balancer with an ACM certificate, an HTTPS listener, and an HTTP-to-HTTPS redirect. Set Strict-Transport-Security at the HTTPS edge. Route all public app traffic through Nginx and keep the backend on a private container network. Allow the frontend health and application port only from the load balancer’s security group. Use a host-local HTTPS reverse proxy if you require encryption from the load balancer to the target. [HTTPS listener](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/create-https-listener.html) · [Load balancer security](https://docs.aws.amazon.com/elasticloadbalancing/latest/userguide/infrastructure-security.html)
2. Use private RDS for MySQL in a DB subnet group. Permit TCP 3306 only from the application security group. Configure KMS-backed encryption at rest, enforce TLS in the MySQL parameter group, and configure Connector/J with `sslMode=VERIFY_IDENTITY` and a trust store containing the RDS CA. Enable automated backups and rehearse a point-in-time restore. [MySQL connection security](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/securing-mysql-connections.html) · [RDS encryption](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Overview.Encryption.html)
3. Use Systems Manager Session Manager for administration with IMDSv2 required and no inbound SSH. Fetch backend secrets from Secrets Manager or SSM Parameter Store at launch with an instance role scoped to the selected secret resources and KMS keys. Restrict access to logs and send structured container output to CloudWatch Logs with a retention policy. Configure readiness using `/actuator/health/readiness` on the backend internally and a frontend health check through the load balancer. [EC2 security](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/ec2-security.html)
4. Build the images from a verified Git revision and publish them to your approved private registry. Deploy immutable image digests. Take a database snapshot before deploying a schema change, apply the migration on an equivalent database first, then watch readiness and sign-in. Roll back the app image only while schema compatibility permits. For an incompatible migration, restore a snapshot to a new database and account for writes made after the snapshot.

The included Compose file is for local verification. For EC2, use your deployment configuration to bind the Nginx target port on the private interface and use RDS in place of the Compose MySQL service. Run a single backend instance until login throttling is shared. The backend uses the socket’s client address and ignores forwarded-IP headers. Behind one reverse proxy, requests to a given account therefore share the proxy address in the throttle.

AWS resources may incur costs. For cleanup, remove the DNS record, load balancer/listeners and target groups, terminate the instance and remove unused EBS volumes, and delete the RDS instance after explicitly deciding what data to retain. Review snapshots, automated backup retention, container registry storage, log groups, NAT gateways, and secrets so retained resources are intentional. Keep a record of backup and retention decisions.

## Troubleshooting

| Symptom | Diagnosis |
|---|---|
| Port already in use | Set `BACKEND_PORT` or `FRONTEND_PORT` and update the matching `ALLOWED_ORIGINS` entries. |
| Backend fails database authentication | Check `DB_URL`, user, and password. MySQL initialization variables apply when a new volume is first initialized. If the database already exists, update the database credentials deliberately and keep the existing volume. |
| Flyway migration fails | Inspect backend logs and `flyway_schema_history`. Correct the underlying permissions or schema issue before retrying. Add a new migration for schema changes after release. |
| Request returns 401 | Check the token, token age, and whether the account or linked employee is still eligible to sign in. To refresh, send the cookie and an allowed Origin. |
| Request returns 403 | Check role, the `PASSWORD_CHANGE_REQUIRED` flag, and the trusted Origin for cookie routes. |
| Frontend loads but API fails | Confirm backend readiness and check Nginx and backend logs. |

# EEI6369 – Student Management API on AWS (DevSecOps)

Java 17 · Spring Boot 4.1 · PostgreSQL (Amazon RDS) · Docker (EC2) · GitHub Actions · SonarCloud · Trivy · Amazon ECR

```
Internet ──► IGW ──► Public Subnet 10.0.1.0/24 (ap-southeast-2a)
                      └─ EC2 (Docker: student-api :8080)  [App-SG: 22 from admin IP, 8080 from 0.0.0.0/0]
                                │  TCP 5432, TLS (sslmode=require)
                      Private Subnets 10.0.2.0/24 (ap-southeast-2a) + 10.0.3.0/24 (ap-southeast-2b)   (no IGW route)
                      └─ RDS PostgreSQL 16, Publicly accessible = No  [DB-SG: 5432 from App-SG only]
VPC 10.0.0.0/16
```

## API
| Method | Path | Description |
|---|---|---|
| GET | `/api/students` | List students |
| GET | `/api/students/{id}` | Get one |
| POST | `/api/students` | Create (201) |
| PUT | `/api/students/{id}` | Update |
| DELETE | `/api/students/{id}` | Delete (204) |
| GET | `/actuator/health` | `{"status":"UP","components":{"db":{"status":"UP"},...}}` |

```bash
curl -X POST http://<EC2-PUBLIC-IP>:8080/api/students -H "Content-Type: application/json" \
  -d '{"registrationNo":"S12345","fullName":"Nimal Perera","email":"nimal@ou.ac.lk","programme":"BSc Software Engineering"}'
curl http://<EC2-PUBLIC-IP>:8080/api/students
curl http://<EC2-PUBLIC-IP>:8080/actuator/health
```

## Run locally
```bash
docker run -d --name pg -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=studentdb -p 5432:5432 postgres:16-alpine
mvn verify                                   # build + tests + coverage
DB_USER=postgres DB_PASSWORD=postgres DB_SSLMODE=disable mvn spring-boot:run
```

## AWS resource names (teardown.sh relies on these)
| Resource | Name / value |
|---|---|
| VPC (Name tag) | `eei6369-vpc` – `10.0.0.0/16` |
| Subnets | `eei6369-public-a` 10.0.1.0/24 · `eei6369-private-a` 10.0.2.0/24 · `eei6369-private-b` 10.0.3.0/24 |
| Route tables | `eei6369-public-rt` (0.0.0.0/0 → IGW) · `eei6369-private-rt` (local only) |
| Security groups | `eei6369-app-sg` · `eei6369-db-sg` |
| DB parameter group | `eei6369-pg16-ssl` (`rds.force_ssl = 1`) |
| DB subnet group | `eei6369-db-subnet-group` |
| RDS instance | `eei6369-postgres` – initial DB name **`studentdb`** |
| ECR repository | `eei6369-student-api` (tag immutability ON, scan on push ON) |

## GitHub configuration
**Settings → Secrets and variables → Actions**

| Type | Name | Value |
|---|---|---|
| Secret | `SONAR_TOKEN` | SonarCloud → My Account → Security → Generate token |
| Variable | `SONAR_ORGANIZATION` | your SonarCloud organization key |
| Variable | `SONAR_PROJECT_KEY` | your SonarCloud project key |
| Variable | `AWS_AUTH_MODE` | `oidc` (preferred) or `keys` |
| Secret | `AWS_ROLE_ARN` | only for `oidc` |
| Secret | `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` | only for `keys` |

SonarCloud: **Administration → Analysis Method → turn OFF Automatic Analysis** (CI analysis is used).

### OIDC role trust policy (if IAM identity providers are allowed)
Provider: `token.actions.githubusercontent.com`, audience `sts.amazonaws.com`. Role permission: `AmazonEC2ContainerRegistryPowerUser`.
```json
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Principal": { "Federated": "arn:aws:iam::<ACCOUNT_ID>:oidc-provider/token.actions.githubusercontent.com" },
    "Action": "sts:AssumeRoleWithWebIdentity",
    "Condition": {
      "StringEquals": { "token.actions.githubusercontent.com:aud": "sts.amazonaws.com" },
      "StringLike":   { "token.actions.githubusercontent.com:sub": "repo:<GITHUB_USER>/<REPO_NAME>:ref:refs/heads/main" }
    }
  }]
}
```

## Pipeline (`.github/workflows/devsecops.yml`)
1. **Build & Test** – `mvn verify` (JUnit 5 + JaCoCo)
2. **SAST** – SonarCloud, `sonar.qualitygate.wait=true` → pipeline fails if the Quality Gate fails
3. **Package** – multi-stage Docker build, tag = Git commit SHA
4. **Scan** – Trivy, `severity: CRITICAL`, `exit-code: 1` → fails on fixable critical CVEs (action pinned by SHA)
5. **Publish** – authenticate to AWS (OIDC or keys) → push to Amazon ECR

## Deploy on EC2 (Amazon Linux 2023)
```bash
sudo dnf install -y docker && sudo systemctl enable --now docker && sudo usermod -aG docker ec2-user
# log out / in, then:
cp app.env.example ~/app.env && nano ~/app.env && chmod 600 ~/app.env
./scripts/deploy-ec2.sh <commit-sha-from-pipeline>
```
EC2 needs ECR pull permission: attach an IAM role with `AmazonEC2ContainerRegistryReadOnly` (or run `aws configure` if roles are not allowed).

## FinOps clean-up
```bash
./scripts/teardown.sh      # deletes EC2 → RDS → groups → ECR → SGs → subnets → RTs → IGW → VPC, then verifies
```

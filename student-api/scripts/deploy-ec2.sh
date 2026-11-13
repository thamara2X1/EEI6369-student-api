#!/usr/bin/env bash
# Run ON the EC2 instance:  ./deploy-ec2.sh <git-commit-sha>
# Pulls the image the pipeline pushed to ECR and (re)starts the container.
set -euo pipefail

IMAGE_TAG="${1:?Usage: ./deploy-ec2.sh <image tag = git commit SHA>}"
AWS_REGION="${AWS_REGION:-ap-southeast-2}"
ECR_REPOSITORY="${ECR_REPOSITORY:-eei6369-student-api}"
ENV_FILE="${ENV_FILE:-$HOME/app.env}"

[[ -f "$ENV_FILE" ]] || { echo "Missing $ENV_FILE (copy app.env.example and fill it)"; exit 1; }

ACCOUNT_ID="$(aws sts get-caller-identity --query Account --output text)"
REGISTRY="${ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"
IMAGE="${REGISTRY}/${ECR_REPOSITORY}:${IMAGE_TAG}"

aws ecr get-login-password --region "$AWS_REGION" \
  | docker login --username AWS --password-stdin "$REGISTRY"

docker pull "$IMAGE"
docker rm -f student-api 2>/dev/null || true

docker run -d --name student-api \
  --restart unless-stopped \
  -p 8080:8080 \
  --env-file "$ENV_FILE" \
  --read-only --tmpfs /tmp \
  --security-opt no-new-privileges \
  "$IMAGE"

echo "Started $IMAGE - waiting for health..."
for _ in $(seq 1 30); do
  if curl -fsS http://localhost:8080/actuator/health; then echo; exit 0; fi
  sleep 3
done
echo "App did not become healthy - check: docker logs student-api"; exit 1

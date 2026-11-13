#!/usr/bin/env bash
# FinOps clean-up: deletes every EEI6369 lab resource in dependency order.
# Run AFTER the viva from a machine with AWS CLI v2 configured (or AWS CloudShell).
#   ./teardown.sh            -> asks for confirmation
#   ./teardown.sh --yes      -> no prompt
set -uo pipefail

REGION="${AWS_REGION:-ap-southeast-2}"
VPC_NAME="${VPC_NAME:-eei6369-vpc}"
DB_ID="${DB_ID:-eei6369-postgres}"
DB_SUBNET_GROUP="${DB_SUBNET_GROUP:-eei6369-db-subnet-group}"
DB_PARAM_GROUP="${DB_PARAM_GROUP:-eei6369-pg16-ssl}"
ECR_REPOSITORY="${ECR_REPOSITORY:-eei6369-student-api}"

aws_() { aws --region "$REGION" "$@"; }
log()  { printf '\n==> %s\n' "$*"; }
retry() { # retry <attempts> <cmd...>  (dependent resources release slowly, e.g. RDS ENIs)
  local n=$1; shift
  for ((i = 1; i <= n; i++)); do "$@" && return 0; echo "   retry $i/$n in 15s..."; sleep 15; done
  echo "   FAILED: $*"; return 1
}

VPC_ID="$(aws_ ec2 describe-vpcs --filters "Name=tag:Name,Values=$VPC_NAME" --query 'Vpcs[0].VpcId' --output text)"
[[ "$VPC_ID" == "None" || -z "$VPC_ID" ]] && { echo "VPC '$VPC_NAME' not found in $REGION"; exit 1; }

echo "Region: $REGION | VPC: $VPC_NAME ($VPC_ID) | RDS: $DB_ID | ECR: $ECR_REPOSITORY"
if [[ "${1:-}" != "--yes" ]]; then
  read -r -p "This PERMANENTLY deletes the resources above. Type 'delete' to continue: " ans
  [[ "$ans" == "delete" ]] || { echo "Aborted."; exit 1; }
fi

log "1/9 Terminate EC2 instances in the VPC"
IDS="$(aws_ ec2 describe-instances --filters "Name=vpc-id,Values=$VPC_ID" \
  "Name=instance-state-name,Values=pending,running,stopping,stopped" \
  --query 'Reservations[].Instances[].InstanceId' --output text)"
if [[ -n "$IDS" ]]; then
  aws_ ec2 terminate-instances --instance-ids $IDS >/dev/null
  aws_ ec2 wait instance-terminated --instance-ids $IDS && echo "   terminated: $IDS"
else echo "   none"; fi

log "2/9 Delete RDS instance (no final snapshot)"
if aws_ rds describe-db-instances --db-instance-identifier "$DB_ID" >/dev/null 2>&1; then
  aws_ rds delete-db-instance --db-instance-identifier "$DB_ID" \
    --skip-final-snapshot --delete-automated-backups >/dev/null
  echo "   waiting (5-10 min)..."
  aws_ rds wait db-instance-deleted --db-instance-identifier "$DB_ID" && echo "   deleted"
else echo "   none"; fi

log "3/9 Delete DB subnet group + parameter group"
aws_ rds delete-db-subnet-group --db-subnet-group-name "$DB_SUBNET_GROUP" 2>/dev/null && echo "   subnet group deleted"
aws_ rds delete-db-parameter-group --db-parameter-group-name "$DB_PARAM_GROUP" 2>/dev/null && echo "   parameter group deleted"

log "4/9 Delete ECR repository (and all images)"
aws_ ecr delete-repository --repository-name "$ECR_REPOSITORY" --force >/dev/null 2>&1 && echo "   deleted" || echo "   none"

log "5/9 Delete security groups (rules first, because DB-SG references App-SG)"
SGS="$(aws_ ec2 describe-security-groups --filters "Name=vpc-id,Values=$VPC_ID" \
  --query "SecurityGroups[?GroupName!='default'].GroupId" --output text)"
for sg in $SGS; do
  rules="$(aws_ ec2 describe-security-groups --group-ids "$sg" --query 'SecurityGroups[0].IpPermissions' --output json)"
  [[ "$rules" != "[]" ]] && aws_ ec2 revoke-security-group-ingress --group-id "$sg" --ip-permissions "$rules" >/dev/null
done
for sg in $SGS; do retry 8 aws_ ec2 delete-security-group --group-id "$sg" && echo "   deleted $sg"; done

log "6/9 Delete subnets"
for sn in $(aws_ ec2 describe-subnets --filters "Name=vpc-id,Values=$VPC_ID" --query 'Subnets[].SubnetId' --output text); do
  retry 8 aws_ ec2 delete-subnet --subnet-id "$sn" && echo "   deleted $sn"
done

log "7/9 Delete custom route tables"
for rt in $(aws_ ec2 describe-route-tables --filters "Name=vpc-id,Values=$VPC_ID" \
    --query 'RouteTables[?!(Associations[?Main])].RouteTableId' --output text); do
  for assoc in $(aws_ ec2 describe-route-tables --route-table-ids "$rt" \
      --query 'RouteTables[0].Associations[].RouteTableAssociationId' --output text); do
    aws_ ec2 disassociate-route-table --association-id "$assoc" 2>/dev/null
  done
  aws_ ec2 delete-route-table --route-table-id "$rt" && echo "   deleted $rt"
done

log "8/9 Detach + delete Internet Gateway"
for igw in $(aws_ ec2 describe-internet-gateways --filters "Name=attachment.vpc-id,Values=$VPC_ID" \
    --query 'InternetGateways[].InternetGatewayId' --output text); do
  aws_ ec2 detach-internet-gateway --internet-gateway-id "$igw" --vpc-id "$VPC_ID"
  aws_ ec2 delete-internet-gateway --internet-gateway-id "$igw" && echo "   deleted $igw"
done

log "9/9 Delete VPC"
retry 5 aws_ ec2 delete-vpc --vpc-id "$VPC_ID" && echo "   deleted $VPC_ID"

log "Verification (all should be empty)"
echo "VPC:  $(aws_ ec2 describe-vpcs --filters "Name=tag:Name,Values=$VPC_NAME" --query 'Vpcs[].VpcId' --output text)"
echo "EC2:  $(aws_ ec2 describe-instances --filters "Name=instance-state-name,Values=running,stopped" --query 'Reservations[].Instances[].InstanceId' --output text)"
echo "RDS:  $(aws_ rds describe-db-instances --query 'DBInstances[].DBInstanceIdentifier' --output text)"
echo "ECR:  $(aws_ ecr describe-repositories --query 'repositories[].repositoryName' --output text 2>/dev/null)"
echo "EIPs: $(aws_ ec2 describe-addresses --query 'Addresses[].PublicIp' --output text)"
echo "Done - screenshot this output for the FinOps section of the report."

#!/usr/bin/env bash
# One-time AWS setup for SiteSpend. Run in AWS CloudShell (eu-central-1) as the temporary setup user.
# Usage: bash infra/bootstrap.sh you@example.com
set -euo pipefail

EMAIL="${1:?Pass the email address for budget alerts}"
REGION=eu-central-1

if aws iam list-open-id-connect-providers --query 'OpenIDConnectProviderList[].Arn' --output text \
    | grep -q 'token.actions.githubusercontent.com'; then
  CREATE_OIDC=false
else
  CREATE_OIDC=true
fi
echo "Create GitHub OIDC provider: $CREATE_OIDC"

aws cloudformation deploy \
  --region "$REGION" \
  --stack-name sitespend-bootstrap \
  --template-file infra/bootstrap.yml \
  --capabilities CAPABILITY_NAMED_IAM \
  --no-fail-on-empty-changeset \
  --parameter-overrides "BudgetEmail=$EMAIL" "CreateOidcProvider=$CREATE_OIDC"

echo
echo "Set these as GitHub repository variables (Settings > Secrets and variables > Actions > Variables):"
aws cloudformation describe-stacks --region "$REGION" --stack-name sitespend-bootstrap \
  --query 'Stacks[0].Outputs[].[OutputKey,OutputValue]' --output text \
  | sed -e 's/^DeployRoleArn/AWS_DEPLOY_ROLE_ARN/' -e 's/^CfnExecutionRoleArn/AWS_CFN_EXEC_ROLE_ARN/'

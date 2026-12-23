#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/site"
vercel_cmd(){ npx --yes vercel@latest "$@"; }
vercel_cmd whoami || vercel_cmd login
echo 'Link a new Vercel project here. Select Other and keep the current directory.'
vercel_cmd link
read -rp 'Upstash Redis REST URL (https://...upstash.io): ' url
read -rsp 'Upstash Redis REST token: ' token
echo
[[ "$url" =~ ^https://[a-zA-Z0-9.-]+\.upstash\.io$ && -n "$token" ]] || { echo 'Invalid Upstash configuration'; exit 1; }
pin=$(node -e 'console.log(require("crypto").randomInt(1000000000,10000000000))')
secret=$(node -e 'console.log(require("crypto").randomBytes(24).toString("hex"))')
printf 'Save these in your password manager now.\nViewer PIN   %s\nCamera secret   %s\n' "$pin" "$secret"
read -rp 'Press Enter after saving both values. '
for k in VIEW_PIN CAMERA_SECRET UPSTASH_REDIS_REST_URL UPSTASH_REDIS_REST_TOKEN; do
 case "$k" in
 VIEW_PIN) val=$pin ;;
 CAMERA_SECRET) val=$secret ;;
 UPSTASH_REDIS_REST_URL) val=$url ;;
 UPSTASH_REDIS_REST_TOKEN) val=$token ;;
 esac
 printf '%s' "$val" | vercel_cmd env add "$k" production --sensitive
done
vercel_cmd deploy --prod --yes

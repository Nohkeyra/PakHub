#!/usr/bin/env bash
# Runs OrderFlowTest: the app's own code against a copy of the Pu server on the Firebase emulators,
# with a mail catcher in place of SMTP. Nothing here can reach live data.
#
#   tools/order_flow.sh <Pu checkout, after `npm ci && npm run build:server`>
#
# Needs Node 22, Java 21 and the Android SDK. CI runs it as the "order-flow" job.
set -euo pipefail

app="$(cd "$(dirname "$0")/.." && pwd)"

if [ "${1:-}" = "--inside" ]; then
  # Started by the emulators, with the Pu checkout as the current folder.
  node server-dist/server.cjs > "$app/build/order-flow-server.log" 2>&1 &
  server=$!
  trap 'kill "$server" 2>/dev/null || true' EXIT
  for _ in $(seq 60); do
    curl -fs http://127.0.0.1:3100/healthz > /dev/null && break
    sleep 1
  done
  curl -fs http://127.0.0.1:3100/healthz > /dev/null || { cat "$app/build/order-flow-server.log"; exit 1; }
  cd "$app"
  ORDER_FLOW_SERVER=http://127.0.0.1:3100 ./gradlew :app:testDebugUnitTest --tests com.example.orderflow.OrderFlowTest --no-daemon
  # A skipped test must not pass for a tested order.
  report=app/build/test-results/testDebugUnitTest/TEST-com.example.orderflow.OrderFlowTest.xml
  grep -q 'tests="1" skipped="0" failures="0" errors="0"' "$report" || { echo "The order test did not run."; exit 1; }
  exit 0
fi

pu="$(cd "${1:?Give the Pu checkout}" && pwd)"
mkdir -p "$app/build"

# The app does not compile without a Firebase config. Where there is none, as in CI, this one names
# the emulator project, so the test holds no key of the live one. It is removed afterwards.
config="$app/app/google-services.json"
made_config=""
if [ ! -f "$config" ]; then
  made_config=1
  cat > "$config" <<'JSON'
{
  "project_info": { "project_number": "100000000000", "project_id": "demo-wawasan" },
  "client": [{
    "client_info": {
      "mobilesdk_app_id": "1:100000000000:android:0000000000000000000000",
      "android_client_info": { "package_name": "com.wawasan.hub" }
    },
    "oauth_client": [{ "client_id": "100000000000-emulator.apps.googleusercontent.com", "client_type": 3 }],
    "api_key": [{ "current_key": "AIzaEmulatorOnlyNotARealKey000000000000" }]
  }],
  "configuration_version": "1"
}
JSON
fi

cd "$pu"
node e2e-real/support/mailSink.mjs 3125 3126 &
sink=$!
trap 'kill "$sink" 2>/dev/null || true; if [ -n "$made_config" ]; then rm -f "$config"; fi' EXIT

# The values of Pu's e2e-real/support/stackEnv.ts: throwaways for the emulators only. CI is cleared,
# because with it the server swaps in an in-memory database in place of the emulator.
env CI= NODE_ENV=production VITE_FIREBASE_PREVIEW=true PORT=3100 \
  ADMIN_EMAILS=admin@wawasan-e2e.test \
  JWT_SECRET=e2e-only-admin-jwt-secret-0123456789abcdef0123456789 \
  ADMIN_JWT_SECRET=e2e-only-code-hash-secret-0123456789abcdef0123456789 \
  SMTP_HOST=127.0.0.1 SMTP_PORT=3125 SMTP_USER=app@wawasan-e2e.test SMTP_PASS=e2e-only-smtp \
  PAYMENT_WEBHOOK_SECRET=e2e-only-payment-webhook-secret-0123456789 \
  PAYMENT_ADVICE_ALLOWED_DOMAINS=bank-e2e.test \
  npx -y firebase-tools@15.38.1 emulators:exec --only firestore,auth --project demo-wawasan "bash '$app/tools/order_flow.sh' --inside"

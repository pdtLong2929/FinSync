#!/bin/bash
set -eu
export SERVER_PORT="${PORT:-10000}"
env -i PATH="$PATH" AI_SERVICE_TOKEN="${AI_SERVICE_TOKEN:?}" GEMINI_API_KEY="${GEMINI_API_KEY:-}" GEMINI_MODEL="${GEMINI_MODEL:-gemini-2.5-flash}" /venv/bin/uvicorn app.main:app --host 127.0.0.1 --port 8001 &
ai=$!
unset GEMINI_API_KEY
java -Xmx192m -Xss512k -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:ReservedCodeCacheSize=48m -jar api.jar &
api=$!
trap 'kill "$ai" "$api" 2>/dev/null || true' EXIT
trap 'exit 0' TERM INT
wait -n
exit 1

#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../src/mobile"
host=${1:?Pass the API hostname without https:// or a path}
[[ "$host" =~ ^([a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}$ ]] || exit 2
url="https://$host"
curl -fsS --max-time 150 "$url/actuator/health" | python3 -c '
import sys,json
if json.load(sys.stdin).get("status") != "UP": sys.exit("Backend unavailable")
'
sdk=${ANDROID_HOME:?Set ANDROID_HOME}
tools="$sdk/build-tools/37.0.0"
key=${FINSYNC_KEYSTORE:?Set FINSYNC_KEYSTORE to an absolute path outside Git}
[[ -f "$key" && "$key" == /* ]]
./gradlew :app:assembleRelease "-Pfinsync.releaseAuthBaseUrl=$url" -Pfinsync.releaseQa=false
dir=app/build/outputs/apk/release
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$tools/zipalign" -f -P 16 4 "$dir/app-release-unsigned.apk" "$tmp/aligned.apk"
"$tools/apksigner" sign --ks "$key" --out "$tmp/FinSync.apk" "$tmp/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs "$tmp/FinSync.apk"
cp "$tmp/FinSync.apk" "$dir/FinSync.apk"
echo "$PWD/$dir/FinSync.apk"

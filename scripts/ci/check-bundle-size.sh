#!/usr/bin/env bash
# Fails if the web app has become too large to download. The budget is in app/web/bundle-budget.json.
set -euo pipefail
cd "$(dirname "$0")/../.."

budget=$(jq -er .maxWasmBytes app/web/bundle-budget.json)
distribution=app/web/build/dist/wasmJs/productionExecutable
[ -d "$distribution" ] || { echo "Run ./gradlew :app:web:wasmJsBrowserDistribution first." >&2; exit 1; }
size=$(find "$distribution" -name '*.wasm' -printf '%s\n' | awk '{ total += $1 } END { print total + 0 }')
echo "WebAssembly: $size bytes, budget: $budget bytes"
[ "$size" -gt 0 ] || { echo "The distribution has no WebAssembly." >&2; exit 1; }
[ "$size" -le "$budget" ] || { echo "The web app is over its budget." >&2; exit 1; }

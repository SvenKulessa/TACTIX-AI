#!/usr/bin/env bash
# Isolated non-uploading research pilot. Not E10 G03, not provider evidence.
set -euo pipefail
umask 077
: "${RUNNER_TEMP:?}" "${GITHUB_WORKSPACE:?}" "${CODEQL_BIN:?}" "${EXPECTED_HEAD:?}"
test "$(git rev-parse HEAD)" = "$EXPECTED_HEAD"
test -x "$CODEQL_BIN"
test -x "$RUNNER_TEMP/gradle-9.3.1/bin/gradle"
# CodeQL CLI tokenizes --command itself; its runner path must not contain spaces.
case "$RUNNER_TEMP" in *[[:space:]]*) exit 2 ;; esac
test ! -e debug.keystore && test ! -L debug.keystore
test ! -e my-upload-key.jks && test ! -L my-upload-key.jks
test ! -e .env && test ! -L .env
unset KEYSTORE_PATH STORE_PASSWORD KEY_PASSWORD FIREBASE_APPCHECK_DEBUG_TOKEN
tmp="$(mktemp -d "$RUNNER_TEMP/tactix-codeql.XXXXXX")"
cleanup() { rm -f -- debug.keystore; rm -rf -- "$tmp"; }
trap cleanup EXIT
keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 30 -dname "CN=CI Debug" >/dev/null 2>&1
"$CODEQL_BIN" version
python3 - <<'PY'
import subprocess
paths = subprocess.check_output(['git', 'ls-files', '-z']).decode().split('\0')
for kind in ('.kt', '.java'):
    files = [p for p in paths if p.endswith(kind)]
    print(f'TRACKED_SOURCE_FILES {kind}={len(files)}')
assert any(p.endswith('.kt') for p in paths), 'No Kotlin source found'
PY
# Capture both production and test compilation; no device/emulator needed.
"$CODEQL_BIN" database create "$tmp/database" --language=java-kotlin \
  --source-root="$GITHUB_WORKSPACE" --sublanguage-file-coverage --threads=2 \
  --command="$RUNNER_TEMP/gradle-9.3.1/bin/gradle --no-daemon --no-build-cache --rerun-tasks -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest"
test -f "$tmp/database/codeql-database.yml"
"$CODEQL_BIN" database analyze "$tmp/database" codeql/java-queries \
  --threads=2 --format=sarifv2.1.0 --sarif-add-baseline-file-info \
  --sublanguage-file-coverage --output="$tmp/local.sarif"
# Local aggregate evidence only; never upload or print alert bodies or source.
python3 - "$tmp/local.sarif" <<'PY'
import json, sys
from pathlib import Path
data = json.loads(Path(sys.argv[1]).read_text())
runs = data.get('runs', [])
assert runs, 'No analysis run produced'
print('LOCAL_SARIF_RUNS', len(runs))
for run in runs:
    print('LOCAL_QUERY_RESULTS', len(run.get('results', [])))
    props = run.get('properties', {})
    for key in ('baselineFileInfo','metricResults','fileCoverage'):
        if key in props:
            print('COVERAGE_FIELD_PRESENT', key)
    for invoke in run.get('invocations', []):
        assert invoke.get('executionSuccessful') is not False, 'Analysis unsuccessful'
        for notice in invoke.get('toolExecutionNotifications', []):
            print('EXTRACTION_DIAGNOSTIC', notice.get('level','unknown'), notice.get('descriptor',{}).get('id','unknown'))
print('PROVIDER_UPLOAD=NOT_RUN')
print('E10_G03=NOT_ADMITTED')
PY
# Reconcile tracked Kotlin against CodeQL diagnostic locations before claiming coverage.
python3 tools/codeql-kotlin-coverage.py "$tmp/local.sarif"

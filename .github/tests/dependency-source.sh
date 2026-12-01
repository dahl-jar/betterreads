#!/usr/bin/env bash
set -euo pipefail

readonly SCRIPT="dependency-source.sh"
readonly JENKINS_FLAG="--jenkins"
readonly SETTINGS="settings.gradle.kts"
readonly CODEARTIFACT_URL_LINE='s|^val codeartifactUrl = "https://\([^/"]*\)/.*|\1|p'
readonly MAVEN_CENTRAL_HOST="repo.maven.apache.org"
readonly PLUGIN_PORTAL_HOST="plugins.gradle.org"
readonly MAVEN_CENTRAL_NAME="MavenRepo"
readonly PLUGIN_PORTAL_NAME="Gradle Central Plugin Repository"
readonly MAVEN_CENTRAL_URL="https://${MAVEN_CENTRAL_HOST}/maven2"
readonly PLUGIN_PORTAL_URL="https://${PLUGIN_PORTAL_HOST}/m2"
readonly METADATA="gradle/verification-metadata.xml"
readonly DRY_RUN_METADATA="gradle/verification-metadata.dryrun.xml"
readonly LOCKFILE="gradle.lockfile"
readonly BUILDSCRIPT_LOCKFILE="buildscript-gradle.lockfile"
readonly COMPONENTS_RANGE="/<components>/,/<\\/components>/"
readonly WRAPPER_PROPERTIES="gradle/wrapper/gradle-wrapper.properties"
readonly WRAPPER_DIST_LINE='s|^distributionUrl=.*/\(gradle-[0-9][^/]*\)\.zip$|\1|p'
readonly WEBSEARCH_NPMRC="docker/websearch/.npmrc"
readonly WEBSEARCH_PACKAGE="docker/websearch/package.json"
readonly PACKAGE_MANAGER_LINE='s/^ *"packageManager": *"\([^"]*\)".*/\1/p'
readonly NPM_PACKAGE="is-number@7.0.0"
readonly NPM_PACKAGE_DIR="is-number"
readonly FETCH_401="ERR_PNPM_FETCH_401"
readonly JENKINS_SUMMARY="the websearch registry file pins CodeArtifact, the mirror is the only source, a mirror with the public source, an unknown source and a relative mirror fail, the default source is CodeArtifact, an empty token is named, a refused token stops the build, and a network error or an offline build names no refused token"
readonly MAC_SUMMARY="the wrapper pin equals the published checksum, a websearch install without a token fails at CodeArtifact, an unlocked version, plugin or configuration and a changed checksum fail, bootJar and pmdMain each pass on their own through CodeArtifact, the metadata holds every entry the public source writes, the pins hold, an offline build from the mirror passes, the lock update stops without a token, a failed Gradle call restores the dependency files, a closed output pipe restores them too, and a held lock stops the lock update"
readonly TOOL_PINS_SCRIPT=".github/tests/tool_pins.py"
readonly MIRROR_SCRIPT=".github/tests/mirror.py"
readonly UPDATE_SCRIPT="script/update-dependency-locks.sh"
readonly STUB_GRADLE_STATUS=3
readonly STUB_TOKEN="stub-token"
readonly STUB_TWO_LINES="echo one; echo two"
readonly LOCK_DIR=".gradle/update-dependency-locks.lock"
readonly LOCK_MARKER="gradle-was-called"
readonly JSOUP="org.jsoup:jsoup:1.23.2"
readonly LOCKED_JSOUP="implementation(\"${JSOUP}\")"
readonly UNLOCKED_JSOUP='implementation("org.jsoup:jsoup:1.24.1")'
readonly JSOUP_JAR="jsoup-1.23.2.jar"
readonly LOCKED_PLUGIN='id("net.ltgt.errorprone") version "5.1.0"'
readonly UNLOCKED_PLUGIN='id("net.ltgt.errorprone") version "5.1.1"'
readonly UNLOCKED_PLUGIN_MODULE="net.ltgt.errorprone.gradle.plugin:5.1.1"
readonly LOCK_REFUSAL="Dependency version enforced by Dependency Locking"
readonly LOCKED_VERSION_REFUSAL="Did not resolve '${JSOUP}' which has been forced / substituted to a different version: '1.24.1'"
readonly MISSING_LOCK_STATE="is locked but does not have lock state"
readonly VERIFICATION_FAILURE="Dependency verification failed"
readonly UNKNOWN_SOURCE="pubilc"
readonly RELATIVE_MIRROR="mirror"
readonly EMPTY_MIRROR="empty-mirror"
readonly MIRROR_WITH_PUBLIC_SOURCE="dependencySource 'public' and dependencyMirrorDir are both set, set only one"
readonly RELATIVE_MIRROR_REFUSAL="dependencyMirrorDir must be an absolute path, got '${RELATIVE_MIRROR}'"
readonly EMPTY_TOKEN_WARNING="CODEARTIFACT_AUTH_TOKEN is empty: set it to a CodeArtifact authorization token"
readonly REFUSED_TOKEN="not-a-token"
readonly PLUGIN_NOT_FOUND="was not found in any of the following sources"
readonly REFUSED_TOKEN_MESSAGE="CodeArtifact refused CODEARTIFACT_AUTH_TOKEN (HTTP 401): set it to a new CodeArtifact authorization token"
readonly UNREACHABLE_CODEARTIFACT_URL="https://codeartifact.invalid/maven/maven/"
readonly UNREACHABLE_URL_LINE="s|^val codeartifactUrl = .*|val codeartifactUrl = \"${UNREACHABLE_CODEARTIFACT_URL}\"|"
readonly ZERO_CHECKSUM="0000000000000000000000000000000000000000000000000000000000000000"
readonly PROBE_CONFIGURATION="lockProbe"
readonly GUAVA="com.google.guava:guava:33.7.2-jre"
readonly HTTP_CLIENT_PINS="org.apache.httpcomponents.client5:httpclient5:5.6.3 org.apache.httpcomponents.core5:httpcore5:5.4.3 org.apache.httpcomponents.core5:httpcore5-h2:5.4.3"
readonly PINS=(
  "cpd ${GUAVA} org.jline:jline:3.25.0 org.jsoup:jsoup:1.23.2 org.mozilla:rhino:1.7.15.1 ${HTTP_CLIENT_PINS}"
  "pmd ${HTTP_CLIENT_PINS}"
  "checkstyle ${GUAVA} org.codehaus.plexus:plexus-utils:3.6.1"
  "annotationProcessor ${GUAVA}"
  "testAnnotationProcessor ${GUAVA}"
  "liveTestAnnotationProcessor ${GUAVA}"
  "localDbVerificationAnnotationProcessor ${GUAVA}"
  "runtimeClasspath org.json:json:20260719"
)
readonly CASES=(
  check_websearch_npmrc_pins_codeartifact
  check_unknown_source_is_refused
  check_mirror_is_the_only_source
  check_mirror_with_public_source_is_refused
  check_relative_mirror_is_refused
  check_default_source_is_codeartifact
  check_empty_token_is_named
  should_name_a_refused_token
  should_not_name_the_token_on_a_network_error
  should_not_call_codeartifact_offline
)
readonly MAC_CASES=(
  check_wrapper_pins_the_distribution_checksum
  check_websearch_install_without_token_fails
  check_unlocked_version_is_refused
  check_unlocked_plugin_is_refused
  check_unlocked_configuration_is_refused
  check_changed_checksum_is_refused
  check_bootjar_passes_through_codeartifact
  check_pmd_passes_through_codeartifact
  check_public_source_matches_the_metadata
  check_pins_clear_the_advisories
  check_offline_build_from_mirror_passes
  should_stop_the_lock_update_without_a_token
  should_restore_the_dependency_files_when_gradle_fails
  should_restore_the_dependency_files_when_the_output_pipe_closes
  should_stop_the_lock_update_when_another_run_has_the_lock
)

root="$(cd "$(dirname "$0")/../.." && pwd)"
scratch="$(mktemp -d)"
wrapper_dists="${GRADLE_USER_HOME:-${HOME}/.gradle}/wrapper/dists"
codeartifact_host="$(sed -n "${CODEARTIFACT_URL_LINE}" "${root}/${SETTINGS}")"
readonly root scratch wrapper_dists codeartifact_host
trap 'rm -rf "${scratch}"' EXIT

fail() {
  printf '%s: %s\n' "${SCRIPT}" "$1" >&2
  exit 1
}

[[ -n "${codeartifact_host}" ]] || fail "${SETTINGS} has no codeartifactUrl line"

WRAPPER_DIST="$(sed -n "${WRAPPER_DIST_LINE}" "${root}/${WRAPPER_PROPERTIES}")"
readonly WRAPPER_DIST
[[ -n "${WRAPPER_DIST}" ]] || fail "${WRAPPER_PROPERTIES} has no distributionUrl with a gradle-<version> zip"

seed_wrapper() {
  local home="$1"
  mkdir -p "${home}/wrapper/dists"
  if [[ -d "${wrapper_dists}/${WRAPPER_DIST}" ]]; then
    cp -R "${wrapper_dists}/${WRAPPER_DIST}" "${home}/wrapper/dists/"
  fi
}

gradle_with_token_in() {
  local home="$1"
  shift
  (cd "${scratch}/repo" && env -u ORG_GRADLE_PROJECT_dependencyMirrorDir -u ORG_GRADLE_PROJECT_dependencySource \
    GRADLE_USER_HOME="${home}" ./gradlew --no-daemon --console=plain "$@" 2>&1)
}

gradle_in() {
  (unset CODEARTIFACT_AUTH_TOKEN && gradle_with_token_in "$@")
}

restore() {
  cp "${root}/$1" "${scratch}/repo/$1"
}

expect_failure() {
  local name="$1"
  local home="$2"
  shift 2
  if output="$(gradle_in "${home}" "$@")"; then
    fail "${name}: gradle $* passed, expected a failure"
  fi
}

expect_failure_with_refused_token() {
  local name="$1"
  local home="$2"
  shift 2
  if output="$(CODEARTIFACT_AUTH_TOKEN="${REFUSED_TOKEN}" gradle_with_token_in "${home}" "$@")"; then
    fail "${name}: gradle $* with a refused token passed, expected a failure"
  fi
}

expect_text() {
  local name="$1"
  local text="$2"
  if [[ "${output}" != *"${text}"* ]]; then
    printf '%s\n' "${output}" >&2
    fail "${name}: output does not contain '${text}'"
  fi
}

expect_no_text() {
  local name="$1"
  local text="$2"
  if [[ "${output}" == *"${text}"* ]]; then
    printf '%s\n' "${output}" >&2
    fail "${name}: output contains '${text}'"
  fi
}

expect_only_mirror() {
  local name="$1"
  expect_text "${name}" "dependencyMirror(file:"
  expect_text "${name}" "${EMPTY_MIRROR}"
  expect_no_text "${name}" "codeartifact"
  expect_no_public_source "${name}"
}

expect_no_public_source() {
  local name="$1"
  local text
  for text in "${MAVEN_CENTRAL_HOST}" "${PLUGIN_PORTAL_HOST}" "${MAVEN_CENTRAL_NAME}" "${PLUGIN_PORTAL_NAME}"; do
    expect_no_text "${name}" "${text}"
  done
}

set_up() {
  mkdir -p "${scratch}/repo" "${scratch}/${EMPTY_MIRROR}"
  (cd "${root}" && tar --exclude=./build --exclude=./.gradle --exclude=./.git --exclude=./.local \
    --exclude=./docker/websearch/node_modules -cf - .) | tar -xf - -C "${scratch}/repo"
  rm -f "${scratch}/repo/${DRY_RUN_METADATA}"
  local home
  for home in gradle-home public-home mirror-home default-home offline-home refused-token-home unreachable-home offline-token-home; do
    seed_wrapper "${scratch}/${home}"
  done
}

check_wrapper_pins_the_distribution_checksum() {
  local url pinned published
  url="$(sed -n 's/^distributionUrl=//p' "${root}/${WRAPPER_PROPERTIES}" | sed 's/\\:/:/g')"
  pinned="$(sed -n 's/^distributionSha256Sum=//p' "${root}/${WRAPPER_PROPERTIES}")"
  published="$(curl -fsSL "${url}.sha256")"
  if [[ "${pinned}" != "${published}" ]]; then
    fail "${WRAPPER_PROPERTIES} pins '${pinned}', ${url} publishes '${published}'"
  fi
}

check_websearch_npmrc_pins_codeartifact() {
  local expected actual
  expected="$(printf '%s\n' "registry=https://${codeartifact_host}/npm/npm/" "minimum-release-age=4320")"
  actual="$(cat "${root}/${WEBSEARCH_NPMRC}")"
  if [[ "${actual}" != "${expected}" ]]; then
    fail "${WEBSEARCH_NPMRC} is '${actual}', expected '${expected}'"
  fi
}

check_websearch_install_without_token_fails() {
  local manager dir="${scratch}/websearch" user="${scratch}/user.npmrc"
  manager="$(sed -n "${PACKAGE_MANAGER_LINE}" "${root}/${WEBSEARCH_PACKAGE}")"
  [[ -n "${manager}" ]] || fail "${WEBSEARCH_PACKAGE} has no packageManager line"
  mkdir -p "${dir}"
  cp "${root}/${WEBSEARCH_NPMRC}" "${dir}/.npmrc"
  printf '{"name": "websearch-check", "private": true, "packageManager": "%s"}\n' "${manager}" >"${dir}/package.json"
  printf "//%s/npm/npm/:_authToken=\${CODEARTIFACT_AUTH_TOKEN}\n" "${codeartifact_host}" >"${user}"
  if output="$(cd "${dir}" && env -u CODEARTIFACT_AUTH_TOKEN NPM_CONFIG_USERCONFIG="${user}" \
    pnpm add --save-exact "${NPM_PACKAGE}" --store-dir "${dir}/store" 2>&1)"; then
    fail "websearch-install: pnpm add with CODEARTIFACT_AUTH_TOKEN unset passed, expected ${FETCH_401}"
  fi
  expect_text websearch-install "${FETCH_401}"
  expect_text websearch-install "${codeartifact_host}"
  if [[ -e "${dir}/node_modules/${NPM_PACKAGE_DIR}" ]]; then
    fail "websearch-install: pnpm add with CODEARTIFACT_AUTH_TOKEN unset left node_modules/${NPM_PACKAGE_DIR}"
  fi
}

check_unknown_source_is_refused() {
  expect_failure unknown-source "${scratch}/gradle-home" "-PdependencySource=${UNKNOWN_SOURCE}" help
  expect_text unknown-source "dependencySource must be 'public' or unset, got '${UNKNOWN_SOURCE}'"
}

check_mirror_is_the_only_source() {
  expect_failure mirror-only "${scratch}/mirror-home" --offline "-PdependencyMirrorDir=${scratch}/${EMPTY_MIRROR}" help
  expect_only_mirror mirror-only
}

check_mirror_with_public_source_is_refused() {
  expect_failure mirror-with-public "${scratch}/mirror-home" "-PdependencyMirrorDir=${scratch}/${EMPTY_MIRROR}" \
    -PdependencySource=public help
  expect_text mirror-with-public "${MIRROR_WITH_PUBLIC_SOURCE}"
}

check_relative_mirror_is_refused() {
  expect_failure relative-mirror "${scratch}/mirror-home" --offline "-PdependencyMirrorDir=${RELATIVE_MIRROR}" help
  expect_text relative-mirror "${RELATIVE_MIRROR_REFUSAL}"
}

check_default_source_is_codeartifact() {
  expect_failure default-source "${scratch}/default-home" --info help
  expect_text default-source "HTTP 401: https://${codeartifact_host}/maven/maven/"
  expect_no_public_source default-source
}

check_empty_token_is_named() {
  expect_failure empty-token "${scratch}/default-home" help
  expect_text empty-token "${EMPTY_TOKEN_WARNING}"
}

should_name_a_refused_token() {
  expect_failure_with_refused_token refused-token "${scratch}/refused-token-home" help
  expect_text refused-token "${REFUSED_TOKEN_MESSAGE}"
  expect_no_text refused-token "${REFUSED_TOKEN}"
  expect_no_text refused-token "${PLUGIN_NOT_FOUND}"
}

should_not_name_the_token_on_a_network_error() {
  sed -i.bak "${UNREACHABLE_URL_LINE}" "${scratch}/repo/${SETTINGS}"
  expect_failure_with_refused_token unreachable "${scratch}/unreachable-home" help
  restore "${SETTINGS}"
  expect_text unreachable "${PLUGIN_NOT_FOUND}"
  expect_no_text unreachable "CodeArtifact refused"
}

should_not_call_codeartifact_offline() {
  expect_failure_with_refused_token offline-token "${scratch}/offline-token-home" --offline help
  expect_no_text offline-token "CodeArtifact refused"
}

check_unlocked_version_is_refused() {
  sed -i.bak "s|${LOCKED_JSOUP}|${UNLOCKED_JSOUP}|" "${scratch}/repo/build.gradle.kts"
  expect_failure unlocked-version "${scratch}/gradle-home" -PdependencySource=public \
    --dependency-verification lenient compileJava
  restore build.gradle.kts
  expect_text unlocked-version "${LOCKED_VERSION_REFUSAL}"
}

check_unlocked_plugin_is_refused() {
  sed -i.bak "s|${LOCKED_PLUGIN}|${UNLOCKED_PLUGIN}|" "${scratch}/repo/build.gradle.kts"
  expect_failure unlocked-plugin "${scratch}/gradle-home" -PdependencySource=public \
    --dependency-verification lenient help
  restore build.gradle.kts
  expect_text unlocked-plugin "${UNLOCKED_PLUGIN_MODULE}"
  expect_text unlocked-plugin "${LOCK_REFUSAL}"
}

check_unlocked_configuration_is_refused() {
  printf '\nval %s by configurations.creating\ndependencies { %s("%s") }\n' \
    "${PROBE_CONFIGURATION}" "${PROBE_CONFIGURATION}" "${JSOUP}" >>"${scratch}/repo/build.gradle.kts"
  expect_failure unlocked-configuration "${scratch}/gradle-home" -PdependencySource=public \
    dependencies --configuration "${PROBE_CONFIGURATION}"
  restore build.gradle.kts
  expect_text unlocked-configuration "${PROBE_CONFIGURATION}"
  expect_text unlocked-configuration "${MISSING_LOCK_STATE}"
}

check_changed_checksum_is_refused() {
  python3 -I - "${scratch}/repo/${METADATA}" "${JSOUP_JAR}" "${ZERO_CHECKSUM}" <<'PY'
import re
import sys

path, artifact, checksum = sys.argv[1:]
text = open(path).read()
pattern = re.compile(r'(<artifact name="' + re.escape(artifact) + r'">\s*<sha256 value=")[0-9a-f]{64}')
changed, count = pattern.subn(lambda match: match.group(1) + checksum, text)
if count != 1:
    sys.exit(f"{path} has {count} sha256 entries for {artifact}, expected 1")
open(path, "w").write(changed)
PY
  expect_failure changed-checksum "${scratch}/gradle-home" -PdependencySource=public compileJava
  restore "${METADATA}"
  expect_text changed-checksum "${VERIFICATION_FAILURE}"
  expect_text changed-checksum "${JSOUP_JAR}"
}

expect_codeartifact_pass() {
  local task="$1" home="${scratch}/$1-home"
  seed_wrapper "${home}"
  if ! output="$(gradle_with_token_in "${home}" "${task}")"; then
    printf '%s\n' "${output}" >&2
    fail "${task}: gradle ${task} through CodeArtifact failed"
  fi
}

check_bootjar_passes_through_codeartifact() {
  expect_codeartifact_pass bootJar
}

check_pmd_passes_through_codeartifact() {
  expect_codeartifact_pass pmdMain
}

metadata_covers() {
  python3 -I - "$1" "$2" <<'PY'
import sys
from xml.etree import ElementTree

NAMESPACE = {"m": "https://schema.gradle.org/dependency-verification"}


def entries(path):
    return {
        (component.get("group"), component.get("name"), component.get("version"), artifact.get("name")): {
            checksum.get("value") for checksum in artifact.iterfind("m:sha256", NAMESPACE)
        }
        for component in ElementTree.parse(path).getroot().iterfind("m:components/m:component", NAMESPACE)
        for artifact in component.iterfind("m:artifact", NAMESPACE)
    }


generated, committed = (entries(path) for path in sys.argv[1:])
if not generated:
    sys.exit(f"{sys.argv[1]} has no entries")
missing = sorted(":".join(key) for key, sums in generated.items() if key not in committed or not sums <= committed[key])
if missing:
    sys.exit(f"{sys.argv[2]} lacks the checksums of " + ", ".join(missing))
PY
}

check_public_source_matches_the_metadata() {
  sed -i.bak "${COMPONENTS_RANGE}d" "${scratch}/repo/${METADATA}"
  if ! output="$(gradle_in "${scratch}/public-home" -PdependencySource=public \
    --write-verification-metadata sha256 --dry-run dependencies check bootJar)"; then
    printf '%s\n' "${output}" >&2
    fail "public-source: the dry run failed"
  fi
  metadata_covers "${scratch}/repo/${DRY_RUN_METADATA}" "${root}/${METADATA}" ||
    fail "public-source: ${METADATA} lacks an entry or checksum that ${DRY_RUN_METADATA} has"
  rm "${scratch}/repo/${DRY_RUN_METADATA}"
  restore "${METADATA}"
}

check_pins_clear_the_advisories() {
  if ! output="$(gradle_in "${scratch}/gradle-home" -PdependencySource=public \
    --dependency-verification lenient --write-locks dependencies)"; then
    printf '%s\n' "${output}" >&2
    fail "pins: gradle --write-locks dependencies failed"
  fi
  printf '%s\n' "${output}" > "${scratch}/dependencies.txt"
  local status=0
  python3 -I "${root}/${TOOL_PINS_SCRIPT}" "${scratch}/dependencies.txt" "${root}/${LOCKFILE}" \
    "${scratch}/repo/${LOCKFILE}" "${PINS[@]}" || status=$?
  restore "${LOCKFILE}"
  restore "${BUILDSCRIPT_LOCKFILE}"
  [[ "${status}" -eq 0 ]] || fail "pins: a pinned version does not hold"
}

check_offline_build_from_mirror_passes() {
  python3 -I "${root}/${MIRROR_SCRIPT}" "${root}/${METADATA}" "${scratch}/mirror" "${MAVEN_CENTRAL_URL}" \
    "${PLUGIN_PORTAL_URL}" || fail "offline-build: the mirror is incomplete"
  if ! output="$(gradle_in "${scratch}/offline-home" --offline "-PdependencyMirrorDir=${scratch}/mirror" \
    check bootJar)"; then
    printf '%s\n' "${output}" >&2
    fail "offline-build: the offline build from the mirror failed"
  fi
}

should_stop_the_lock_update_without_a_token() {
  if output="$(env -u CODEARTIFACT_AUTH_TOKEN bash "${scratch}/repo/${UPDATE_SCRIPT}" 2>&1)"; then
    fail "lock-update: ${UPDATE_SCRIPT} with CODEARTIFACT_AUTH_TOKEN unset passed, expected a failure"
  fi
  expect_text lock-update "update-dependency-locks.sh: ${EMPTY_TOKEN_WARNING}"
  expect_dependency_files_unchanged lock-update
}

expect_dependency_files_unchanged() {
  local name="$1" file
  for file in "${LOCKFILE}" "${BUILDSCRIPT_LOCKFILE}" "${METADATA}"; do
    cmp -s "${root}/${file}" "${scratch}/repo/${file}" || fail "${name}: ${UPDATE_SCRIPT} changed ${file}"
  done
}

write_stub_gradle() {
  printf "#!/usr/bin/env bash\nfor file in %s %s %s; do\n  echo changed >> \"\${file}\"\ndone\n%s\nexit %s\n" \
    "${LOCKFILE}" "${BUILDSCRIPT_LOCKFILE}" "${METADATA}" "$2" "$1" > "${scratch}/repo/gradlew"
}

should_restore_the_dependency_files_when_gradle_fails() {
  local script_tmp="${scratch}/script-tmp"
  mkdir -p "${script_tmp}"
  write_stub_gradle "${STUB_GRADLE_STATUS}" ""
  local status=0
  output="$(TMPDIR="${script_tmp}" CODEARTIFACT_AUTH_TOKEN="${STUB_TOKEN}" bash "${scratch}/repo/${UPDATE_SCRIPT}" 2>&1)" ||
    status=$?
  restore gradlew
  [[ "${status}" -eq "${STUB_GRADLE_STATUS}" ]] ||
    fail "lock-update-restore: exit status ${status}, expected ${STUB_GRADLE_STATUS}"
  expect_dependency_files_unchanged lock-update-restore
  [[ -z "$(ls -A "${script_tmp}")" ]] ||
    fail "lock-update-restore: ${UPDATE_SCRIPT} left a scratch folder in ${script_tmp}"
  [[ ! -e "${scratch}/repo/${LOCK_DIR}" ]] ||
    fail "lock-update-restore: ${UPDATE_SCRIPT} left ${LOCK_DIR}"
}

should_restore_the_dependency_files_when_the_output_pipe_closes() {
  local script_tmp="${scratch}/script-tmp-pipe"
  mkdir -p "${script_tmp}"
  write_stub_gradle 0 "${STUB_TWO_LINES}"
  TMPDIR="${script_tmp}" CODEARTIFACT_AUTH_TOKEN="${STUB_TOKEN}" bash "${scratch}/repo/${UPDATE_SCRIPT}" 2>&1 |
    head -1 > /dev/null || true
  restore gradlew
  expect_dependency_files_unchanged lock-update-pipe
  [[ -z "$(ls -A "${script_tmp}")" ]] ||
    fail "lock-update-pipe: ${UPDATE_SCRIPT} left a scratch folder in ${script_tmp}"
}

should_stop_the_lock_update_when_another_run_has_the_lock() {
  local script_tmp="${scratch}/script-tmp-lock"
  mkdir -p "${script_tmp}" "${scratch}/repo/${LOCK_DIR}"
  write_stub_gradle 0 "touch \"${scratch}/${LOCK_MARKER}\""
  local status=0
  output="$(TMPDIR="${script_tmp}" CODEARTIFACT_AUTH_TOKEN="${STUB_TOKEN}" bash "${scratch}/repo/${UPDATE_SCRIPT}" 2>&1)" ||
    status=$?
  restore gradlew
  [[ "${status}" -ne 0 ]] || fail "lock-update-lock: ${UPDATE_SCRIPT} with ${LOCK_DIR} present passed, expected a failure"
  expect_text lock-update-lock "${LOCK_DIR}"
  expect_dependency_files_unchanged lock-update-lock
  [[ ! -e "${scratch}/${LOCK_MARKER}" ]] || fail "lock-update-lock: ${UPDATE_SCRIPT} called gradlew with the lock present"
  [[ -d "${scratch}/repo/${LOCK_DIR}" ]] || fail "lock-update-lock: ${UPDATE_SCRIPT} removed ${LOCK_DIR} it did not take"
  [[ -z "$(ls -A "${script_tmp}")" ]] ||
    fail "lock-update-lock: ${UPDATE_SCRIPT} left a scratch folder in ${script_tmp}"
}

main() {
  local jenkins=false
  case "${1-}" in
    "") ;;
    "${JENKINS_FLAG}") jenkins=true ;;
    *) fail "unknown argument $1, expected ${JENKINS_FLAG} or nothing" ;;
  esac
  [[ $# -le 1 ]] || fail "unknown argument $2, expected ${JENKINS_FLAG} or nothing"
  set_up
  local check ran=0 summary="${JENKINS_SUMMARY}"
  local cases=("${CASES[@]}")
  if [[ "${jenkins}" == false ]]; then
    cases+=("${MAC_CASES[@]}")
    summary="${JENKINS_SUMMARY}, ${MAC_SUMMARY}"
  fi
  for check in "${cases[@]}"; do
    "${check}"
    ran=$((ran + 1))
  done
  if [[ "${jenkins}" == true ]]; then
    printf '%s: Jenkins mode, %d cases\n' "${SCRIPT}" "${ran}"
  fi
  printf '%s\n' "${SCRIPT}: ${summary}"
}

main "$@"

#!/usr/bin/env bash
set -euo pipefail

readonly SCRIPT="update-dependency-locks.sh"
readonly EMPTY_TOKEN_MESSAGE="CODEARTIFACT_AUTH_TOKEN is empty: set it to a CodeArtifact authorization token"
readonly METADATA="gradle/verification-metadata.xml"
readonly DEPENDENCY_FILES=("gradle.lockfile" "buildscript-gradle.lockfile" "${METADATA}")
readonly COMPONENTS_RANGE="/<components>/,/<\\/components>/"
readonly WRAPPER_PROPERTIES="gradle/wrapper/gradle-wrapper.properties"
readonly WRAPPER_DIST_LINE='s|^distributionUrl=.*/\(gradle-[0-9][^/]*\)\.zip$|\1|p'
readonly WRITE_METADATA=(--write-verification-metadata sha256 --rerun-tasks)
readonly CALL_COUNT=3
readonly INTERRUPT_STATUS=130
readonly HANGUP_STATUS=129
readonly TERMINATE_STATUS=143
readonly SCRATCH_TEMPLATE="update-dependency-locks.XXXXXX"
readonly LOCK_DIR=".gradle/update-dependency-locks.lock"
readonly LOCK_PARENT=".gradle"
readonly LOCK_HELD_MESSAGE="${LOCK_DIR} exists: another run has it, or a dead run left it, remove the folder if no run is active"

backup_complete=false
lock_taken=false

fail() {
  printf '%s: %s\n' "${SCRIPT}" "$1" >&2
  exit 1
}

say() {
  printf '%s: %s\n' "${SCRIPT}" "$1" >&2
}

gradle_in_fresh_home() {
  local home
  home="$(mktemp -d "${scratch}/home.XXXXXX")"
  mkdir -p "${home}/wrapper/dists"
  local dists="${GRADLE_USER_HOME:-${HOME}/.gradle}/wrapper/dists/${wrapper_dist}"
  if [[ -d "${dists}" ]]; then
    cp -R "${dists}" "${home}/wrapper/dists/"
  fi
  (cd "${root}" && env -u ORG_GRADLE_PROJECT_dependencyMirrorDir -u ORG_GRADLE_PROJECT_dependencySource \
    GRADLE_USER_HOME="${home}" ./gradlew --no-daemon --console=plain "$@")
}

remove_lock() {
  if [[ "${lock_taken}" == true ]]; then
    rmdir "${root}/${LOCK_DIR}"
  fi
}

clean_up() {
  local status=$?
  set +e
  trap '' INT TERM HUP
  local restore_failed=false
  if [[ "${status}" -ne 0 && "${backup_complete}" == true ]]; then
    local file
    for file in "${DEPENDENCY_FILES[@]}"; do
      cp "${scratch}/backup/${file}" "${root}/${file}" || restore_failed=true
    done
    if [[ "${restore_failed}" == true ]]; then
      say "restore failed, backups are in ${scratch}/backup"
      remove_lock
      exit "${status}"
    fi
    say "restored ${DEPENDENCY_FILES[*]}"
  fi
  remove_lock
  rm -rf "${scratch}"
  exit "${status}"
}

main() {
  [[ -n "${CODEARTIFACT_AUTH_TOKEN:+set}" ]] || fail "${EMPTY_TOKEN_MESSAGE}"
  root="$(cd "$(dirname "$0")/.." && pwd)"
  scratch="$(mktemp -d "${TMPDIR:-/tmp}/${SCRATCH_TEMPLATE}")"
  trap clean_up EXIT
  trap 'exit "${INTERRUPT_STATUS}"' INT
  trap 'exit "${HANGUP_STATUS}"' HUP
  trap 'exit "${TERMINATE_STATUS}"' TERM
  trap '' PIPE
  mkdir -p "${root}/${LOCK_PARENT}"
  mkdir "${root}/${LOCK_DIR}" 2>/dev/null || fail "${LOCK_HELD_MESSAGE}"
  lock_taken=true
  wrapper_dist="$(sed -n "${WRAPPER_DIST_LINE}" "${root}/${WRAPPER_PROPERTIES}")"
  [[ -n "${wrapper_dist}" ]] || fail "${WRAPPER_PROPERTIES} has no distributionUrl with a gradle-<version> zip"
  mkdir -p "${scratch}/backup/gradle"
  local file
  for file in "${DEPENDENCY_FILES[@]}"; do
    cp "${root}/${file}" "${scratch}/backup/${file}"
  done
  backup_complete=true
  sed "${COMPONENTS_RANGE}d" "${root}/${METADATA}" > "${scratch}/cleared-metadata.xml"
  cp "${scratch}/cleared-metadata.xml" "${root}/${METADATA}"
  say "call 1 of ${CALL_COUNT}"
  gradle_in_fresh_home --write-locks "${WRITE_METADATA[@]}" dependencies check bootJar
  say "call 2 of ${CALL_COUNT}"
  gradle_in_fresh_home "${WRITE_METADATA[@]}" bootJar
  say "call 3 of ${CALL_COUNT}"
  gradle_in_fresh_home "${WRITE_METADATA[@]}" pmdMain cpdCheck
}

main "$@"

#!/usr/bin/env bash
# Runs ./gradlew with the given arguments. If the run failed because a library or plugin could not be
# downloaded, it waits and runs once more. A run that failed for any other reason, such as a failing
# test, is not repeated. What it does and when it gives up:
# https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#download-retry
set -uo pipefail

# Maven Central answers "Too Many Requests" when GitHub's shared machines download too much at once.
# A minute's pause is usually enough for it to answer again.
readonly RETRY_DELAY_SECONDS=60

# The messages with which Gradle reports a failed download.
readonly DOWNLOAD_FAILURE="Could not GET|Could not HEAD|Could not download|Too Many Requests|could not resolve plugin artifact|Read timed out|Connection reset"

log=$(mktemp)
./gradlew "$@" 2>&1 | tee "$log"
status=${PIPESTATUS[0]}

if [[ $status -ne 0 ]] && grep -Eq "$DOWNLOAD_FAILURE" "$log"; then
  echo "::warning::A download failed. Running Gradle once more in $RETRY_DELAY_SECONDS seconds."
  sleep "$RETRY_DELAY_SECONDS"
  ./gradlew "$@"
  status=$?
fi

exit "$status"

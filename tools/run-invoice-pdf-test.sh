#!/usr/bin/env bash
# Runs the invoice PDF test on the connected phone or emulator and copies the PDFs it wrote, one per
# invented gig, into app/build/outputs/invoice-pdf/. What it checks and what to do when it fails:
# https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#invoice-pdf
set -euo pipefail

readonly APP_ID="io.github.thomaswening.abendkasse.debug"
readonly TEST_RUNNER="$APP_ID.test/androidx.test.runner.AndroidJUnitRunner"
readonly FOLDER_ON_DEVICE="/sdcard/Android/data/$APP_ID/files"
# The PDFs InvoicePdfWriterTest writes, one per invented gig and one for a profile with only the required details.
readonly PDF_NAMES=(evening-gig.pdf past-midnight-gig.pdf hourly-gig.pdf clocks-forward-gig.pdf required-details-only.pdf corrected-gig.pdf)
readonly OUTPUT_FOLDER="app/build/outputs/invoice-pdf"

./tools/gradle-with-retry.sh installDebug installDebugAndroidTest --console=plain

# User 0 is the phone's main user. Without it, a phone with a second profile (a work profile, Samsung's
# Secure Folder) refuses to run the tests.
report=$(adb shell am instrument -w --user 0 "$TEST_RUNNER")
echo "$report"

# am instrument exits with 0 even when a test fails, so its report decides.
if ! grep -q "^OK (" <<<"$report"; then
  echo "The invoice PDF test failed. Its report is above." >&2
  exit 1
fi

mkdir -p "$OUTPUT_FOLDER"
for pdf_name in "${PDF_NAMES[@]}"; do
  adb pull "$FOLDER_ON_DEVICE/$pdf_name" "$OUTPUT_FOLDER/"
done

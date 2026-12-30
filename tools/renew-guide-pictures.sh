#!/usr/bin/env bash
# Copies the pictures of the user documentation from a CI build into docs/user/images/. When to run it, what
# it needs and what to do when it fails:
# https://github.com/thomaswening/abendkasse/blob/main/docs/development.md#guide-pictures
#
#   ./tools/renew-guide-pictures.sh            the newest green build of the current branch
#   ./tools/renew-guide-pictures.sh <run-id>   that build
set -euo pipefail

readonly PICTURES="docs/user/images"
readonly INVOICE_PICTURE="evening-gig.png"

# The ID of the newest green build of the branch $1, or nothing.
newest_green_build() {
  gh run list --workflow build.yml --branch "$1" --status success --limit 1 --json databaseId --jq '.[].databaseId'
}

run_id="${1:-$(newest_green_build "$(git branch --show-current)")}"
if [[ -z "$run_id" ]]; then
  echo "This branch has no green build yet. Push it, wait for CI and run this script again." >&2
  exit 1
fi

download=$(mktemp -d)
trap 'rm -rf "$download"' EXIT

gh run download "$run_id" --name screenshots --dir "$download/screens"
# A pull request that cannot change the PDF skips the PDF test. Then the invoice comes from main.
if ! gh run download "$run_id" --name invoice-pdf --dir "$download/pdf" 2>/dev/null; then
  gh run download "$(newest_green_build main)" --name invoice-pdf --dir "$download/pdf"
fi

mkdir -p "$PICTURES"
cp "$download"/screens/guide/*.png "$PICTURES/"
cp "$download/pdf/$INVOICE_PICTURE" "$PICTURES/invoice.png"
echo "Renewed from build $run_id. Changed pictures:"
git status --short "$PICTURES"

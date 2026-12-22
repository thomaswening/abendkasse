"""Says whether a pull request can change the invoice PDF, so that its slow emulator test is needed.

The build workflow calls it on the merge commit GitHub makes for a pull request, whose first parent is
the base branch. It prints `needed=true` or `needed=false` for the workflow, and the reason to the log.
When to add a path and what to do when it fails: docs/development.md#when-the-invoice-pdf-test-runs.
"""

import subprocess
import sys

APP_PACKAGE = "java/io/github/thomaswening/abendkasse"

# A path that ends in a slash is a folder and stands for everything in it.
PATHS_THE_PDF_DEPENDS_ON = (
    f"app/src/main/{APP_PACKAGE}/invoice/",
    f"app/src/main/{APP_PACKAGE}/profile/",
    "app/src/main/assets/fonts/",
    f"app/src/sharedTest/{APP_PACKAGE}/invoice/",
    "app/src/androidTest/",
    "app/build.gradle.kts",
    "build.gradle.kts",
    "settings.gradle.kts",
    "gradle.properties",
    "gradle/",
    "gradlew",
    "tools/gradle-with-retry.sh",
    "tools/run-invoice-pdf-test.sh",
    "tools/invoice_pdf_affected.py",
    ".github/workflows/build.yml",
)


def affects_pdf(changed_file: str) -> bool:
    """Whether the file is one of the paths the PDF depends on, or lies in one of its folders."""
    return any(
        changed_file.startswith(path) if path.endswith("/") else changed_file == path
        for path in PATHS_THE_PDF_DEPENDS_ON
    )


def files_changed_since_base() -> list[str]:
    """The files that differ between the base branch and the merge commit that is checked out."""
    completed = subprocess.run(
        # Without --no-renames, a file moved out of a listed folder would show only its new path.
        ["git", "diff", "--name-only", "--no-renames", "HEAD^1", "HEAD"],
        capture_output=True,
        text=True,
        check=True,
    )
    return completed.stdout.splitlines()


def main() -> int:
    affecting_files = [file for file in files_changed_since_base() if affects_pdf(file)]
    if affecting_files:
        print("The invoice PDF depends on:", *affecting_files, sep="\n  ", file=sys.stderr)
    else:
        print("No changed file can affect the invoice PDF.", file=sys.stderr)
    print(f"needed={'true' if affecting_files else 'false'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())

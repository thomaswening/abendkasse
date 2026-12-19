"""Tests of pr_build_status.py. Run with: python -m unittest discover -s tools -p "test_*.py" """

import datetime
import unittest

from pr_build_status import BUILDING, FAILED, READY, SECTION_END, SECTION_START, status_text, with_status

COMMIT = "0123456789abcdef"
RUN_URL = "https://github.com/owner/repo/actions/runs/1"
APK_URL = "https://github.com/owner/repo/actions/runs/1/artifacts/2"
NOW = datetime.datetime(2026, 12, 19, 10, 42, tzinfo=datetime.timezone.utc)


class StatusTextTest(unittest.TestCase):
    def test_building_names_the_short_commit_and_the_run(self):
        text = status_text(BUILDING, COMMIT, RUN_URL, "", NOW)

        self.assertIn("Building `0123456`", text)
        self.assertIn(RUN_URL, text)

    def test_ready_links_the_apk_and_says_when_it_was_built(self):
        text = status_text(READY, COMMIT, RUN_URL, APK_URL, NOW)

        self.assertIn(f"[**abendkasse-debug.apk**]({APK_URL})", text)
        self.assertIn("built 19 December 2026, 10:42 UTC", text)

    def test_failed_links_the_run(self):
        text = status_text(FAILED, COMMIT, RUN_URL, "", NOW)

        self.assertIn("failed", text)
        self.assertIn(RUN_URL, text)

    def test_an_unknown_state_is_refused(self):
        with self.assertRaises(ValueError):
            status_text("finished", COMMIT, RUN_URL, "", NOW)


class WithStatusTest(unittest.TestCase):
    def test_a_description_without_a_section_gets_one_at_the_top(self):
        body = with_status("The pull request's own text.", "new status")

        self.assertEqual(body, f"{SECTION_START}\nnew status\n{SECTION_END}\n\nThe pull request's own text.")

    def test_an_existing_section_is_replaced_and_the_rest_is_kept(self):
        old_body = f"Intro.\n{SECTION_START}\nold status\n{SECTION_END}\nRest."

        body = with_status(old_body, "new status")

        self.assertEqual(body, f"Intro.\n{SECTION_START}\nnew status\n{SECTION_END}\nRest.")

    def test_an_empty_description_gets_only_the_section(self):
        body = with_status("", "new status")

        self.assertEqual(body, f"{SECTION_START}\nnew status\n{SECTION_END}\n\n")


if __name__ == "__main__":
    unittest.main()

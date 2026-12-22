"""Tests of invoice_pdf_affected.py. Run with: python -m unittest discover -s tools -p "test_*.py" """

import pathlib
import unittest

from invoice_pdf_affected import APP_PACKAGE, PATHS_THE_PDF_DEPENDS_ON, affects_pdf

REPOSITORY = pathlib.Path(__file__).resolve().parent.parent


class AffectsPdfTest(unittest.TestCase):
    def test_the_code_that_draws_the_invoice_affects_it(self):
        self.assertTrue(affects_pdf(f"app/src/main/{APP_PACKAGE}/invoice/InvoicePdfWriter.kt"))

    def test_a_shipped_font_affects_it(self):
        self.assertTrue(affects_pdf("app/src/main/assets/fonts/NotoSans-Bold.ttf"))

    def test_the_library_versions_affect_it(self):
        self.assertTrue(affects_pdf("gradle/libs.versions.toml"))

    def test_the_form_does_not_affect_it(self):
        self.assertFalse(affects_pdf(f"app/src/main/{APP_PACKAGE}/form/InvoiceFormScreen.kt"))

    def test_a_document_does_not_affect_it(self):
        self.assertFalse(affects_pdf("docs/roadmap.md"))

    def test_a_file_whose_name_only_starts_like_a_listed_file_does_not_affect_it(self):
        self.assertFalse(affects_pdf("gradlew.bat"))


class ListedPathsTest(unittest.TestCase):
    def test_every_listed_path_exists_so_that_a_rename_is_noticed(self):
        missing_paths = [path for path in PATHS_THE_PDF_DEPENDS_ON if not (REPOSITORY / path).exists()]

        self.assertEqual([], missing_paths)


if __name__ == "__main__":
    unittest.main()

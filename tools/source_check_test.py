"""The cheap gate must catch normal, diff3 and custom-width conflicts."""
import unittest
from source_check import marker_lines


class SourceCheckTest(unittest.TestCase):
    def test_conflict_markers(self):
        text = "\n".join(["code", "<" * 7 + " HEAD", "left", "=" * 7,
                          "right", ">" * 7 + " branch"])
        self.assertEqual([2, 4, 6], marker_lines(text))

    def test_diff3_and_custom_width(self):
        self.assertEqual([1, 2], marker_lines("|" * 7 + " base\n" + "<" * 9 + " HEAD"))

    def test_crlf_and_trailing_space(self):
        self.assertEqual([2], marker_lines("code\r\n" + "=" * 7 + "  \r\n"))

    def test_normal_kotlin_and_documentation(self):
        self.assertEqual([], marker_lines('if (a >= b) {}\n// ------\nval x = "' + '<' * 7 + ' HEAD"'))


if __name__ == "__main__":
    unittest.main()

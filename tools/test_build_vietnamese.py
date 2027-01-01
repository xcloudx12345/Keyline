"""Data pipeline invariants, independent of network and Android."""
import unittest
from build_vietnamese import build, segments, nfc


class VietnameseDataTest(unittest.TestCase):
    def test_nfc_and_d_stroke(self):
        self.assertEqual([["tôi", "đang", "học"]], list(segments("to\u0302i đang học")))

    def test_punctuation_numbers_and_foreign_script_break_context(self):
        self.assertEqual([["xin"], ["chào"], ["bạn"], ["nhé"]],
                         list(segments("xin, chào 123 bạn 中文 nhé")))

    def test_train_text_is_syllabic_and_deterministic(self):
        frequency = "tôi 100\nđi 50\năn 40\ncơm 30\ninvalid- 100\n"
        train = "# text = Tôi đi ăn cơm.\n# text = Tôi đi ăn cơm.\n"
        a, sentences = build(frequency, train, "Tôi đi ăn cơm.\n")
        b, _ = build(frequency, train, "Tôi đi ăn cơm.\n")
        self.assertEqual(a, b)
        self.assertEqual(1, len(sentences))
        self.assertIn("tôi\t33\tđi\t33\n", a["bigrams.txt"])
        self.assertIn("tôi\tđi\t33\tăn\t33\n", a["trigrams.txt"])
        self.assertNotIn("invalid-", a["words.txt"])
        self.assertEqual(nfc(a["words.txt"]), a["words.txt"])

    def test_no_pairs_cross_sentence_or_punctuation(self):
        generated, _ = build("xin 100\nchào 100\n", "# text = xin. chào\n", "")
        self.assertEqual("", generated["bigrams.txt"])


if __name__ == "__main__":
    unittest.main()

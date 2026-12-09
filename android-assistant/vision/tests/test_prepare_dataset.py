import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from prepare_dataset import labels_from_verified_fen, visual_cell_for_square


START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"


class PrepareDatasetTests(unittest.TestCase):
    def test_verified_fen_labels_all_64_squares(self):
        labels = labels_from_verified_fen(START_FEN)
        self.assertEqual(len(labels), 64)
        self.assertEqual(labels["a8"]["label"], "BLACK_ROOK")
        self.assertEqual(labels["e8"]["label"], "BLACK_KING")
        self.assertEqual(labels["e1"]["label"], "WHITE_KING")
        self.assertEqual(labels["h1"]["label"], "WHITE_ROOK")
        self.assertEqual(labels["e4"]["label"], "EMPTY")

    def test_rejects_incomplete_or_invalid_fen(self):
        with self.assertRaises(ValueError):
            labels_from_verified_fen("8/8/8/8/8/8/8/8")

    def test_white_at_bottom_orientation(self):
        self.assertEqual(visual_cell_for_square("a8", True), (0, 0))
        self.assertEqual(visual_cell_for_square("h1", True), (7, 7))

    def test_black_at_bottom_rotates_canonical_square_mapping(self):
        self.assertEqual(visual_cell_for_square("a8", False), (7, 7))
        self.assertEqual(visual_cell_for_square("h1", False), (0, 0))

    def test_rejects_invalid_square_name(self):
        with self.assertRaises(ValueError):
            visual_cell_for_square("i4", True)


if __name__ == "__main__":
    unittest.main()

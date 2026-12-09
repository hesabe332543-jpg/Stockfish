import unittest

from prepare_dataset import visual_cell_for_square


class BoardOrientationTests(unittest.TestCase):
    def test_white_at_bottom_uses_a8_as_visual_top_left(self):
        self.assertEqual((0, 0), visual_cell_for_square("a8", True))
        self.assertEqual((7, 0), visual_cell_for_square("h8", True))
        self.assertEqual((0, 7), visual_cell_for_square("a1", True))
        self.assertEqual((7, 7), visual_cell_for_square("h1", True))

    def test_black_at_bottom_rotates_canonical_coordinates(self):
        self.assertEqual((7, 7), visual_cell_for_square("a8", False))
        self.assertEqual((0, 7), visual_cell_for_square("h8", False))
        self.assertEqual((7, 0), visual_cell_for_square("a1", False))
        self.assertEqual((0, 0), visual_cell_for_square("h1", False))

    def test_rejects_missing_or_invalid_orientation(self):
        with self.assertRaises(ValueError):
            visual_cell_for_square("i4", True)
        with self.assertRaises(ValueError):
            visual_cell_for_square("a4", "true")


if __name__ == "__main__":
    unittest.main()

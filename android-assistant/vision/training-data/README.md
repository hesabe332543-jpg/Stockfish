# Chess piece vision training data

This directory is intentionally empty until enough genuine labeled game screenshots are available.

## Required files

- `annotations.json`: an object with an `images` array.
- The referenced screenshot files, stored beside the annotations file or in subfolders.

Each image annotation must contain:

- `image_id`: a unique image identifier.
- `group_id`: a game/session identifier. Images from the same game must share this value so they cannot leak across training and test splits.
- `image`: relative path to the screenshot.
- `board_type`: exactly `standard_8x8`.
- `frame_state`: `stable`; transitions or frames with hands over pieces must not be used as stable board samples.
- `board_corners`: four image pixel coordinates in TL, TR, BR, BL order.
- `squares`: exactly 64 records, one for each coordinate a8 through h1, with `label` and `confidence`.

Allowed trainable labels are `EMPTY` and the twelve `WHITE_*` / `BLACK_*` chess piece classes. `UNKNOWN`, `OCCLUDED`, and `TRANSITION` are rejected rather than used as piece classes.

## Prepare and train

The preparation script warps each board to a top-down square, crops each cell with a small inner margin, and splits by `group_id` into train, validation, and test folders. It skips uncertain labels.

The training script requires a minimum number of examples for every class in all three splits. It will refuse to export a model unless its held-out test accuracy meets the threshold. The Android app expects a 96×96 RGB float32 model with thirteen softmax outputs in the exact order declared in `train_classifier.py`.

The pictures previously supplied in chat are visual references, not pixel-annotated screenshot training data. They are not silently treated as a complete training dataset.

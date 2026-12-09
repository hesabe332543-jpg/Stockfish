# Chess square classifier model card

## Intended task

Classify one rectified square from a standard 8×8 chess board into one of 13 labels: EMPTY plus six white and six black chess piece types.

## Input and output contract

- Input: one RGB square image, 96×96 pixels.
- Android input tensor: float32, channel order RGB, values normalized to 0..1.
- Output: 13 float32 softmax probabilities.
- Class order is fixed in `train_classifier.py` and `TFLitePieceClassifier.java`.
- Training and Android code must keep those lists identical.

## Safety policy

- The model does not decide whose turn it is.
- The model does not produce full FEN metadata (castling, en-passant, move counters).
- All 64 square predictions must exceed both the confidence and top-two margin thresholds before a board placement is accepted.
- The placement must pass the standard-chess structural checks in `BoardPlacementEncoder` and `FenParser`.
- When an accessibility-derived FEN exists, its board placement must match the latest visual recognition before automatic screen input is allowed.
- Any uncertain square, mismatch, occlusion, transition frame, missing king, impossible pawn placement, or stale prediction rejects the board.

## Current model status

No trained `piece-classifier.tflite` file is included yet. The manually labeled image references in this repository are not a pixel-crop training dataset and do not establish classifier accuracy. The app therefore reports that the model is not installed and continues to rely on the game's accessibility-provided FEN.

## Training acceptance

The manual GitHub Actions workflow requires a minimum number of images per class in train, validation, and held-out test splits. It exports a model only if held-out test accuracy reaches at least 90% and recall for every class reaches at least 75%, then verifies the input/output tensor contract. This threshold is a release gate, not a guarantee that every game theme or 3D camera view is supported.

## Known scope limits

- First target: standard 2D chess boards with 8×8 square cells.
- Perspective correction uses user-calibrated board corners; automatic board detection is not implemented.
- 3D boards and custom visual themes need representative labeled screenshots.
- Hexagonal boards and games with custom movement rules are outside this standard-chess classifier.

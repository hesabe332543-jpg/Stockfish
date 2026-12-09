# Chess piece vision training data

This directory stays empty until genuine, stable screenshots from target games are available. Reference photos are not substituted for a dataset.

## Required common fields for every image

- image_id: a unique screenshot identifier.
- group_id: a game/session identifier. All frames from one game must share it.
- image: relative path to the screenshot.
- board_type: exactly standard_8x8.
- frame_state: stable. Transitional frames and hands covering pieces are not stable samples.
- white_at_bottom: an explicit true/false value describing which side is at the bottom of the visible board.
- board_corners: four image pixel coordinates in clockwise TL, TR, BR, BL order.

## Two ways to provide square labels

### 1. Exact FEN from the same frame (preferred)

When the game exposes a complete FEN in its accessibility text, the 64 labels can be generated automatically. Supply:
- fen_source: exactly accessibility_verified
- fen: the complete six-field FEN copied from the exact same game frame as the screenshot

The preparation script expands the FEN placement into the 64 square labels. Never estimate or invent a FEN by looking at the picture. See annotations-from-fen.example.json.

### 2. Manual labels

When the game does not expose a FEN, add squares with exactly 64 records, one for each coordinate a8 through h1, each containing label and confidence.

Allowed trainable labels are EMPTY and the twelve WHITE_* / BLACK_* chess piece classes. UNKNOWN, OCCLUDED, and TRANSITION are rejected, not treated as trainable piece classes.

## Preparing and training

The preparation script perspective-warps the board, maps canonical chess squares to the correct visible cells for either board orientation, crops each square to 96×96 RGB, and splits by group_id into train, validation, and test folders.

The training workflow requires, for every class:
- at least 40 training crops
- at least 8 validation crops
- at least 8 held-out test crops

It refuses model export unless held-out overall test accuracy is at least 90% and every class has at least 75% recall. These are minimum acceptance gates, not a promise of perfect recognition across every game art style.

Start with ordinary 2D chess. Add varied 3D screenshots only after the basic model performs well, then measure them separately. Non-square boards or custom pieces/rules require another adapter and are not covered by this 13-class model.

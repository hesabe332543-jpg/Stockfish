# Chess piece vision training data

This directory is intentionally empty until genuine, stable screenshots from target chess games are added.

## Two supported annotation methods

### 1. Exact game FEN (preferred when the game exposes it)

Each image record may contain:
- fen_source: exactly accessibility_verified
- fen: the complete six-field FEN copied from the same game frame as the screenshot
- white_at_bottom: true or false, matching the actual board orientation
- board_corners: image pixel coordinates in clockwise TL, TR, BR, BL order

The preparation script converts the FEN placement into the 64 piece labels automatically. Do not guess or type a FEN from the appearance of the screenshot. The FEN must belong to that exact frame.

See annotations-from-fen.example.json.

### 2. Manual square labels

Alternatively, use annotations.example.json and label all 64 squares from a8 through h1. Use only the 13 trainable classes: EMPTY plus the twelve white/black chess piece classes. UNKNOWN, OCCLUDED, and TRANSITION are rejected rather than used as trainable classes.

## Required image metadata

Each screenshot record needs:
- a unique image_id
- a group_id shared by screenshots from the same game/session
- the relative screenshot path
- board_type: standard_8x8
- frame_state: stable
- board corners in clockwise top-left, top-right, bottom-right, bottom-left order
- the correct white_at_bottom orientation

Screenshots from the same game session are kept in one data split to reduce train/test leakage. Use many distinct sessions and varied positions.

## Prepare and train

The preparation script rectifies the board, maps FEN squares to the correct visible cells for either orientation, crops each square to 96×96 RGB, and creates train/validation/test folders.

The training script requires, for every class, at least 40 training crops, 8 validation crops, and 8 held-out test crops. It refuses to export unless held-out test accuracy reaches at least 90%. These are minimum release gates, not a guarantee that every game theme will work.

#!/usr/bin/env python3
"""Prepare rectified 96x96 square images from stable, verified chess screenshots."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from collections import Counter
from pathlib import Path
from typing import Any

import cv2
import numpy as np

CLASS_NAMES = [
    "EMPTY",
    "WHITE_KING", "WHITE_QUEEN", "WHITE_ROOK",
    "WHITE_BISHOP", "WHITE_KNIGHT", "WHITE_PAWN",
    "BLACK_KING", "BLACK_QUEEN", "BLACK_ROOK",
    "BLACK_BISHOP", "BLACK_KNIGHT", "BLACK_PAWN",
]
REJECT_LABELS = {"UNKNOWN", "OCCLUDED", "TRANSITION"}
FILES = "abcdefgh"
SQUARE_ORDER = [f"{file_name}{rank}" for rank in range(8, 0, -1) for file_name in FILES]
OUTPUT_SIZE = 96
WARP_SIZE = 768
SQUARE_MARGIN = 0.06
FEN_TO_LABEL = {
    "K": "WHITE_KING", "Q": "WHITE_QUEEN", "R": "WHITE_ROOK",
    "B": "WHITE_BISHOP", "N": "WHITE_KNIGHT", "P": "WHITE_PAWN",
    "k": "BLACK_KING", "q": "BLACK_QUEEN", "r": "BLACK_ROOK",
    "b": "BLACK_BISHOP", "n": "BLACK_KNIGHT", "p": "BLACK_PAWN",
}


def safe_name(value: str) -> str:
    cleaned = re.sub(r"[^A-Za-z0-9_.-]+", "_", value).strip("._")
    return cleaned[:80] or "image"


def split_for_group(group_id: str) -> str:
    digest = hashlib.sha256(group_id.encode("utf-8")).hexdigest()
    bucket = int(digest[:8], 16) % 100
    if bucket < 80:
        return "train"
    if bucket < 90:
        return "validation"
    return "test"


def visual_cell_for_square(square: str, white_at_bottom: bool) -> tuple[int, int]:
    """Return (visual_column, visual_row) for canonical square a8..h1."""
    if square not in SQUARE_ORDER:
        raise ValueError(f"Invalid chess square: {square!r}")
    canonical_row = 8 - int(square[1])
    canonical_column = ord(square[0]) - ord("a")
    if white_at_bottom:
        return canonical_column, canonical_row
    return 7 - canonical_column, 7 - canonical_row


def load_root(path: Path) -> list[dict[str, Any]]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if isinstance(data, list):
        images = data
    elif isinstance(data, dict):
        images = data.get("images")
        if images is None and "image" in data:
            images = [data]
    else:
        raise ValueError("Annotation JSON must be an object with 'images' or a list.")
    if not isinstance(images, list):
        raise ValueError("The 'images' field must be a list.")
    return images


def labels_from_verified_fen(fen: str) -> dict[str, dict[str, Any]]:
    """Use an exact six-field FEN copied from the same game frame as ground truth."""
    fields = fen.strip().split()
    if len(fields) != 6 or fields[1] not in {"w", "b"}:
        raise ValueError("The supplied FEN must contain all six standard fields.")
    if fields[2] != "-" and (
        not fields[2] or any(ch not in "KQkq" for ch in fields[2])
        or len(set(fields[2])) != len(fields[2])
    ):
        raise ValueError("The FEN castling-rights field is invalid.")
    if fields[3] != "-" and not re.fullmatch(r"[a-h][36]", fields[3]):
        raise ValueError("The FEN en-passant field is invalid.")
    try:
        if int(fields[4]) < 0 or int(fields[5]) < 1:
            raise ValueError("The FEN move counters are invalid.")
    except ValueError as error:
        raise ValueError("The FEN move counters are invalid.") from error

    ranks = fields[0].split("/")
    if len(ranks) != 8:
        raise ValueError("The FEN board placement must contain eight ranks.")

    result: dict[str, dict[str, Any]] = {}
    counts = Counter()
    for row, rank_text in enumerate(ranks):
        file_index = 0
        for token in rank_text:
            if token in "12345678":
                file_index += int(token)
            elif token in FEN_TO_LABEL:
                if file_index >= 8:
                    raise ValueError(f"FEN rank {8 - row} contains too many squares.")
                label = FEN_TO_LABEL[token]
                square = f"{FILES[file_index]}{8 - row}"
                result[square] = {"label": label, "confidence": 1.0}
                counts[label] += 1
                file_index += 1
            else:
                raise ValueError(f"Unsupported FEN board symbol: {token!r}")
            if file_index > 8:
                raise ValueError(f"FEN rank {8 - row} contains more than eight squares.")

        if file_index != 8:
            raise ValueError(f"FEN rank {8 - row} does not describe eight squares.")
        for file_index in range(8):
            square = f"{FILES[file_index]}{8 - row}"
            result.setdefault(square, {"label": "EMPTY", "confidence": 1.0})

    if counts["WHITE_KING"] != 1 or counts["BLACK_KING"] != 1:
        raise ValueError("FEN must contain exactly one king of each color.")
    for color in ("WHITE", "BLACK"):
        total = sum(counts[f"{color}_{piece}"] for piece in
                    ("KING", "QUEEN", "ROOK", "BISHOP", "KNIGHT", "PAWN"))
        if total > 16 or counts[f"{color}_PAWN"] > 8:
            raise ValueError(f"FEN contains too much {color.lower()} material.")
    for square, record in result.items():
        if record["label"] in {"WHITE_PAWN", "BLACK_PAWN"} and square[1] in {"1", "8"}:
            raise ValueError(f"FEN places a pawn on a promotion rank: {square}")
    return result


def visual_cell_for_square(square: str, white_at_bottom: bool) -> tuple[int, int]:
    """Return (column,row) from the visible top-left for canonical chess coordinates."""
    if not isinstance(square, str) or not re.fullmatch(r"[a-h][1-8]", square):
        raise ValueError(f"Invalid chess square: {square!r}")
    if not isinstance(white_at_bottom, bool):
        raise ValueError("white_at_bottom must be an explicit boolean.")
    file_index = ord(square[0]) - ord("a")
    rank = int(square[1])
    if white_at_bottom:
        return file_index, 8 - rank
    return 7 - file_index, rank - 1


def read_squares(annotation: dict[str, Any]) -> dict[str, dict[str, Any]]:
    entries = annotation.get("squares")
    if entries is None:
        if annotation.get("fen_source") != "accessibility_verified":
            raise ValueError(
                "Without 64 manual square labels, provide a complete FEN with "
                "fen_source='accessibility_verified'."
            )
        fen = annotation.get("fen")
        if not isinstance(fen, str) or not fen.strip():
            raise ValueError("A non-empty verified FEN is required.")
        return labels_from_verified_fen(fen)

    if not isinstance(entries, list) or len(entries) != 64:
        raise ValueError("Each board annotation must contain exactly 64 square records.")

    result: dict[str, dict[str, Any]] = {}
    for entry in entries:
        if not isinstance(entry, dict):
            raise ValueError("Square record must be a JSON object.")
        square = entry.get("square")
        label = entry.get("label")
        if square not in SQUARE_ORDER:
            raise ValueError(f"Invalid square coordinate: {square!r}")
        if square in result:
            raise ValueError(f"Duplicate square label: {square}")
        if label not in CLASS_NAMES and label not in REJECT_LABELS:
            raise ValueError(f"Unsupported square class {label!r} at {square}")
        confidence = float(entry.get("confidence", 0.0))
        if not np.isfinite(confidence) or confidence < 0.0 or confidence > 1.0:
            raise ValueError(f"Confidence must be from 0 to 1 at {square}")
        result[square] = {"label": label, "confidence": confidence}

    if set(result) != set(SQUARE_ORDER):
        raise ValueError("The annotation must label every square from a8 through h1.")
    return result


def validate_corners(annotation: dict[str, Any], image_width: int, image_height: int) -> np.ndarray:
    value = annotation.get("board_corners")
    if isinstance(value, dict):
        points = value.get("points")
    else:
        points = value
    corners = np.asarray(points, dtype=np.float32)
    if corners.shape != (4, 2) or not np.isfinite(corners).all():
        raise ValueError("board_corners must contain four finite [x,y] points.")
    if np.any(corners[:, 0] < 0) or np.any(corners[:, 0] >= image_width):
        raise ValueError("A board corner is outside the image width.")
    if np.any(corners[:, 1] < 0) or np.any(corners[:, 1] >= image_height):
        raise ValueError("A board corner is outside the image height.")

    contour = corners.reshape((-1, 1, 2))
    signed_area = float(cv2.contourArea(contour, oriented=True))
    if signed_area < 160.0 * 160.0 * 0.5:
        raise ValueError(
            "Board corners must be entered clockwise in image coordinates: "
            "top-left, top-right, bottom-right, bottom-left."
        )
    if not cv2.isContourConvex(contour):
        raise ValueError("Board corners must form a convex quadrilateral.")
    return corners


def prepare_one(
    annotation: dict[str, Any],
    annotation_dir: Path,
    output_dir: Path,
    minimum_label_confidence: float,
    counts: dict[str, Counter],
) -> int:
    image_id = str(annotation.get("image_id", "")).strip()
    image_rel = annotation.get("image")
    if not image_id or not isinstance(image_rel, str) or not image_rel.strip():
        raise ValueError("Each record needs a unique image_id and relative image path.")

    if annotation.get("board_type") != "standard_8x8":
        raise ValueError(f"{image_id}: only verified standard_8x8 boards can enter this classifier.")
    if annotation.get("frame_state", "stable") != "stable":
        raise ValueError(f"{image_id}: transitional frames cannot be training board samples.")
    white_at_bottom = annotation.get("white_at_bottom")
    if not isinstance(white_at_bottom, bool):
        raise ValueError(f"{image_id}: white_at_bottom must be explicitly true or false.")

    image_path = (annotation_dir / image_rel).resolve()
    if not image_path.is_file():
        raise FileNotFoundError(f"{image_id}: image file does not exist: {image_path}")

    image = cv2.imread(str(image_path), cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError(f"{image_id}: OpenCV could not decode the image.")
    image_height, image_width = image.shape[:2]
    corners = validate_corners(annotation, image_width, image_height)
    squares = read_squares(annotation)
    if "white_at_bottom" not in annotation or not isinstance(annotation["white_at_bottom"], bool):
        raise ValueError(f"{image_id}: white_at_bottom must be explicitly true or false.")
    white_at_bottom = annotation["white_at_bottom"]

    destination = np.asarray(
        [
            [0, 0],
            [WARP_SIZE - 1, 0],
            [WARP_SIZE - 1, WARP_SIZE - 1],
            [0, WARP_SIZE - 1],
        ],
        dtype=np.float32,
    )
    homography = cv2.getPerspectiveTransform(corners, destination)
    warped = cv2.warpPerspective(
        image, homography, (WARP_SIZE, WARP_SIZE),
        flags=cv2.INTER_CUBIC, borderMode=cv2.BORDER_REPLICATE
    )

    group_value = annotation.get("group_id")
    if not isinstance(group_value, str) or not group_value.strip():
        raise ValueError(f"{image_id}: group_id is required so frames from one game stay in one data split.")
    group_id = group_value.strip()
    split = split_for_group(group_id)
    image_key = safe_name(image_id)
    saved = 0
    square_size = WARP_SIZE // 8
    margin = int(round(square_size * SQUARE_MARGIN))

    for square in SQUARE_ORDER:
        record = squares[square]
        label = record["label"]
        confidence = record["confidence"]
        if label in REJECT_LABELS or confidence < minimum_label_confidence:
            counts[split]["rejected_uncertain"] += 1
            continue

        visual_column, visual_row = visual_cell_for_square(square, white_at_bottom)

        x0 = visual_column * square_size + margin
        y0 = visual_row * square_size + margin
        x1 = (visual_column + 1) * square_size - margin
        y1 = (visual_row + 1) * square_size - margin
        crop = warped[y0:y1, x0:x1]
        if crop.size == 0:
            raise ValueError(f"{image_id}/{square}: crop unexpectedly empty.")

        crop = cv2.cvtColor(crop, cv2.COLOR_BGR2RGB)
        crop = cv2.resize(crop, (OUTPUT_SIZE, OUTPUT_SIZE), interpolation=cv2.INTER_AREA)
        class_dir = output_dir / split / label
        class_dir.mkdir(parents=True, exist_ok=True)
        target = class_dir / f"{image_key}_{square}.png"
        if not cv2.imwrite(str(target), cv2.cvtColor(crop, cv2.COLOR_RGB2BGR)):
            raise OSError(f"Failed to write crop: {target}")
        counts[split][label] += 1
        saved += 1

    counts[split]["images"] += 1
    return saved


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--annotations", type=Path, required=True,
                        help="JSON file containing an 'images' array.")
    parser.add_argument("--output", type=Path, required=True,
                        help="Output directory for train/validation/test image folders.")
    parser.add_argument("--minimum-label-confidence", type=float, default=0.90)
    parser.add_argument("--clean", action="store_true",
                        help="Remove existing train/validation/test folders before preparation.")
    args = parser.parse_args()

    if not 0.0 <= args.minimum_label_confidence <= 1.0:
        parser.error("--minimum-label-confidence must be between 0 and 1.")
    if not args.annotations.is_file():
        parser.error(f"Annotation file not found: {args.annotations}")

    output_dir = args.output.resolve()
    if args.clean:
        import shutil
        for split in ("train", "validation", "test"):
            target = output_dir / split
            if target.exists():
                shutil.rmtree(target)
    output_dir.mkdir(parents=True, exist_ok=True)

    counts = {name: Counter() for name in ("train", "validation", "test")}
    annotations = load_root(args.annotations)
    total_saved = 0
    failures: list[str] = []
    seen_image_ids: set[str] = set()

    for index, annotation in enumerate(annotations):
        image_id = str(annotation.get("image_id", f"record_{index}")).strip()
        if image_id in seen_image_ids:
            failures.append(f"{image_id}: duplicate image_id in annotations file.")
            continue
        seen_image_ids.add(image_id)
        try:
            total_saved += prepare_one(
                annotation, args.annotations.parent, output_dir,
                args.minimum_label_confidence, counts
            )
        except Exception as error:
            image_id = annotation.get("image_id", f"record_{index}")
            failures.append(f"{image_id}: {error}")

    summary = {
        "schema_version": 1,
        "classes": CLASS_NAMES,
        "output_size": OUTPUT_SIZE,
        "total_crops_saved": total_saved,
        "splits": {
            split: {
                "images": counts[split]["images"],
                "rejected_uncertain": counts[split]["rejected_uncertain"],
                "class_counts": {name: counts[split][name] for name in CLASS_NAMES},
            }
            for split in counts
        },
        "failures": failures,
    }
    (output_dir / "dataset-summary.json").write_text(
        json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    print(json.dumps(summary, ensure_ascii=False, indent=2))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())

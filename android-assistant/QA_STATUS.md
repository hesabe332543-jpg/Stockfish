# Nibras Chess Assistant — QA status

Updated during development on branch `android-floating-chess-assistant`.

## Build policy

- APK build is intentionally deferred at the user's request.
- No Android build or Android unit-test workflow was started in this work.
- No APK is claimed as available, compiled, installed, or tested.

## Source-level work completed

- Confirmed the app module is Java and sets Android 9 / API 28 as its minimum SDK.
- Reviewed the manifest, accessibility service, floating overlay, screen-capture service, board calibration, perspective mapping, FEN parser, Stockfish UCI wrapper, classifier adapter, and vision training scripts.
- Added explicit labels for the twelve standard chess piece/color combinations plus EMPTY, UNKNOWN, OCCLUDED, and TRANSITION.
- Added board-placement encoding, strict structural FEN checks, and a UCI move guard before screen input.
- Added four-corner perspective calibration and one shared canonical-square mapping for both white-at-bottom and black-at-bottom orientations; reversed corner order is rejected so a mirrored board cannot silently corrupt labels.
- Added a fail-closed FEN assembler that requires explicit side-to-move, castling, en-passant, and move-counter metadata instead of inventing them from a still image. It is a helper for future game-specific adapters and is not yet the source of live board state.
- Added a screenshot patch extractor and an optional LiteRT classifier contract for 13 classes, 96×96 RGB float32 input, and 13 float32 probabilities.
- Added a fail-closed recognition path: all 64 labels must be known; per-square confidence must be at least 0.88; top-class margin must be at least 0.12; the shared recognition gate checks board placement and material/king/pawn constraints.
- When a classifier is installed, a fresh visual board must agree with the latest accessibility-derived FEN before automatic input can proceed. Visual results are invalidated when the FEN changes.
- Visual confirmation uses the frame-capture timestamp, not merely classifier completion time. A frame captured before the latest FEN change is discarded even when its classification finishes afterward.
- Before screen input, the automatic player computes the expected result of Stockfish's move with `FenMoveApplier`; after the game reports a changed FEN, it verifies board placement, side to move, and castling rights against that expected result. Any mismatch stops further play. The comparison deliberately tolerates different en-passant/counter reporting by some game interfaces.
- Added JUnit source tests for FEN parsing, board placement, perspective/orientation mapping, move safety, and recognition confidence.
- Added dataset preparation, model training/evaluation with overall accuracy and per-class recall gates, a manual training workflow, and a model contract document.
- The training workflow runs orientation tests and only exports when test accuracy is at least 90% and recall for each of the 13 classes is at least 75%.

## What is not complete

- No `piece-classifier.tflite` file has been trained or added to app assets.
- The Android classifier adapter is optional and reports that the model is not installed until a valid model asset exists.
- The first classifier target is standard square-grid chess. Custom candy/fantasy units require game-specific mapping and data; hexagonal boards or non-standard rules require a separate rules engine.
- Automatic board detection is not implemented; the board corners are still manually calibrated.
- A perspective warp is not enough to guarantee reliable piece shapes in steep 3D views. Those views need real game screenshots and separate evaluation.
- Until a trained visual classifier is supplied, gameplay position input still depends on a complete, fresh FEN exposed by the game's Accessibility tree.
- Android runtime behavior, real game compatibility, coordinate accuracy, Stockfish execution, inference speed, and memory use have not been tested on the target Android 9 phone.

## Static checks versus executable checks

- Some files were inspected and checked for obvious source-structure consistency.
- These checks are not a Java compilation and do not prove Android API compatibility.
- JUnit tests, including normal moves, castling, en-passant, promotion, and expected-position comparison, have been added but have not been executed.
- Training scripts and the model workflow have not been run.
- No new GitHub Actions build run has been triggered.

## Historical CI information

An earlier Actions run failed at Java compilation because `ScreenCaptureService` was missing from that older commit. The service file is present in the current development branch, and the Android build workflow is manual-only. This does not prove that the current branch compiles successfully.

## Current release gate

Do not generate or distribute an APK until:
1. Source review is completed and any obvious defects are corrected.
2. Java unit tests pass.
3. The engine and matching NNUE assets are built and verified for supported ARM ABIs.
4. The Android APK compiles and its engine assets are confirmed.
5. The app is installed and exercised on Android 9 with memory, CPU, capture, permissions, and battery behavior checked.
6. A trained vision model is independently reviewed and passes a held-out test set before being added.
7. Vision is tested on supported real games, including occlusion and perspective cases, with uncertain detections rejected.
8. Touch coordinates, promotion/undo/side-to-move behavior, and post-move confirmation are verified in supported games.

## UI and architecture update — 10 December 2026

- Reworked the Arabic home screen into a permission/status dashboard and separated launching the floating assistant from requesting screen capture.
- Reorganized the floating panel into scrollable sections for analysis, playing settings, vision, and controls; this is intended to fit smaller screens better.
- Added a new vector launcher icon, an adaptive icon for Android 8+, and a legacy mipmap icon resource.
- Updated the app name, accessibility-service label, and Arabic in-app description.
- Added honest home-screen indicators for whether Stockfish/NNUE assets and the optional vision model are actually packaged; an absent vision model is shown as a planned optional feature, not a failure.
- Kept piece recognition as an optional future module. The app's FEN-based path remains separate and does not require a trained image model.
- No APK build or Android tests were run. The source changes still require compilation and device testing.

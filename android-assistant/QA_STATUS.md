# ChessMind Assistant — QA status

Updated on branch android-floating-chess-assistant.

## Build and training policy

- APK build remains deferred at the user's request.
- No Android build workflow, APK assembly, or model-training workflow has been run in this development step.
- No APK, trained model, or successful device test is being claimed.

## Integration traced in source

1. ScreenCaptureService obtains frames only after Android screen-capture consent and sends them to BoardVision on its worker thread.
2. BoardVision runs BoardFrameAnalyzer for visual sampling. When a model asset exists, it also extracts 64 perspective-correct square patches and passes them to the optional PieceClassifier.
3. TFLitePieceClassifier expects the 96x96 RGB float32 model contract and 13 output classes. The required asset is app/src/main/assets/vision/piece-classifier.tflite.
4. RecognizedBoard now sends all 64 predictions through BoardRecognitionGate. That gate calls BoardPlacementEncoder and requires confidence >= 0.90, explicit labels, and structurally plausible material. The placement is checked with FenParser.
5. ChessAccessibilityService reads the active window text. BoardVision accepts only a fresh complete six-field FEN found there; it clears the cached position when that FEN is absent or stale.
6. When a classifier is installed, BoardVision requires the recognized visual placement to match the latest accessibility FEN before analysis or automatic input proceeds.
7. FloatingAssistantService sends the verified FEN to Stockfish, checks the returned UCI move with UciMoveGuard, maps its squares through BoardGeometry, then dispatches tap/drag gestures through ChessAccessibilityService.
8. After a gesture, the current code waits for the game's FEN to change. It does not yet calculate and compare the exact expected post-move FEN.

## Integration and training improvements in this revision

- Connected RecognizedBoard to the shared BoardRecognitionGate instead of directly calling BoardPlacementEncoder along a separate path.
- Corrected screenshot patch extraction so canonical FEN squares are sampled from the correct visual cells when black is at the bottom.
- Added a FEN-assisted training annotation mode. When a screenshot is paired with the exact six-field FEN exposed by that same game frame, the data-preparation script can derive the 64 piece labels automatically.
- Added explicit orientation handling to dataset crops and tests for FEN labels and both board orientations.
- Added an Arabic guide at vision/TRAINING_AR.md and an example at vision/training-data/annotations-from-fen.example.json.

## Remaining blockers and limits

- No trained piece-classifier model is present in the Android assets. The optional classifier therefore cannot yet classify the user's actual game frames.
- The training-data folder contains templates/documentation, not a sufficiently varied real-game screenshot dataset and annotations.json.
- The supplied reference photos are not, by themselves, square-by-square labeled screenshot data. Some are isolated pieces or transitional/occluded views.
- The current screenshot vision model recognizes only standard 8x8 square chess piece classes. Different 3D art styles need real examples in the dataset; hexagonal/custom-rule games need a different board/rules adapter.
- A screenshot-derived placement alone does not provide side-to-move, castling rights, en-passant target, or move counters. Until the game exposes complete FEN or the app has a reliable move-history source, the full Stockfish/automatic-play path remains dependent on accessibility FEN.
- Android compilation, JUnit execution, model training, Stockfish binary/NNUE packaging, Android 9 runtime behavior, memory use, and real touch coordinates have not been verified on the target phone.

## Historical CI note

An earlier Actions run failed at Java compilation because ScreenCaptureService was missing from that older commit. The file is present in the current branch. Since no new Android build has been triggered, this historical issue is not yet proven resolved.

## Release gate

Before any APK is produced:
1. Run the vision data-preparation tests and Android unit tests.
2. Train on real, varied, correctly labeled game screenshots and inspect held-out per-class metrics.
3. Integrate the accepted model asset and verify its tensor contract on Android.
4. Verify Stockfish and the matching NNUE asset for the supported ARM ABIs.
5. Build the APK only after the user authorizes the final build.
6. Install on Android 9 and test supported games, both board orientations, perspective, move execution, and exact post-move confirmation.

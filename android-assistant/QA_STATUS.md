# ChessMind Assistant — QA status

Updated during development on branch `android-floating-chess-assistant`.

## Build policy

- APK build intentionally deferred at the user's request.
- No new GitHub Actions run was triggered during this work.
- No APK is being claimed as available or tested.

## Static review completed

- Confirmed the Android module uses Java and has a minimum SDK of 28 (Android 9).
- Reviewed the manifest, accessibility service, floating overlay, screen-capture service, board calibration, perspective mapping, FEN parser, and Stockfish UCI wrapper.
- Added explicit piece-label mapping and board-placement encoding.
- Added a fail-closed recognition gate requiring all 64 squares and confidence >= 0.90.
- Added checks against unknown/occluded squares, missing/duplicate kings, excessive material, pawns on first/eighth rank, and adjacent kings.
- Changed accessibility handling so missing/unreadable/non-FEN window data clears the cached board position instead of retaining a potentially stale position.
- Added JUnit tests for the recognition gate and invalid board layouts.

## Important limitations

- The supplied photographs are reference examples, not a labeled screenshot dataset.
- No image classifier has been trained or included.
- Screenshot sampling currently extracts simple appearance features only.
- The vision output is not connected to Stockfish or automatic touch execution.
- Automatic play currently depends on a complete, fresh FEN exposed by the game's accessibility tree.
- Android runtime behavior, real game compatibility, screen-coordinate accuracy, Stockfish execution, and memory use have not been tested on a physical Android 9 phone.

## Historical CI information

An earlier Actions run failed at Java compilation because `ScreenCaptureService` was missing from that older commit. The service file is present in the current development branch, and the workflow was subsequently changed to a manual trigger. This does not prove that the current branch builds successfully; a new build and test run is still required later, when the user authorizes it.

## Release gate

Do not generate or distribute an APK until:
1. The Java unit tests pass.
2. The engine and NNUE assets are generated and verified for supported ARM ABIs.
3. The APK compiles and contains both the engine binary and matching NNUE file.
4. The app is installed and exercised on Android 9.
5. Vision is validated on actual screenshots, with false detections and occlusion cases rejected.
6. Touch coordinates and move confirmation are verified in supported games.

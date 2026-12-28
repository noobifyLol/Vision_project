# Vision Project

Vision Project is a webcam tool that watches where a student points and helps with what they are pointing at. The goal is a reading and vocabulary helper: point at a word on a printed page, and the app reads it, explains it, and saves it to a personal word list.

**Status:** early prototype. Real-time hand detection and pointing recognition work today. Reading the word, explaining it and the word list are planned and not built yet.

![Two hands tracked in the Java window](docs/images/before-lag.jpg)

*From our screen recording, before the lag fix (6 FPS).*

## Features

Working now:

- Detects hands in a live webcam feed
- Finds 21 keypoints on each hand
- Recognizes three hand signs: Open, Close and Pointer
- Tracks fingertip movement as Stop, Clockwise, Counter Clockwise or Move
- Shows the results and an FPS counter on the video
- Streams the video and fingertip position live to a Java window
- Lets you record new training data and retrain both classifiers

Planned:

- Crop the area just above the pointing fingertip
- Read the word there with OCR
- Show a short, student-friendly definition and read the word aloud
- Use AI to pitch the explanation to the reader's level
- Save each word to a vocabulary notebook for review

## How it works

The pipeline lives in `vision_tracker/` and runs every frame:

1. OpenCV captures a frame from the webcam.
2. A palm detection ONNX model finds hands.
3. A hand landmark ONNX model finds 21 keypoints per hand.
4. A small classifier labels the hand sign (Open, Close or Pointer).
5. A second classifier reads the recent fingertip path as a gesture.
6. The frame is drawn with boxes, labels and the FPS.
7. The frame, a clean copy of it and the fingertip position are sent to the Java app over a local socket (port 5005).
8. Java shows the frame and draws a red dot on the fingertip.

## Tech stack

- Python 3, OpenCV (`opencv-contrib-python`) and ONNX Runtime for the vision pipeline
- Pretrained ONNX models, plus training notebooks and CSV training data
- Java 21 and Gradle in `app/` (Swing window that shows the live tracking)
- Tess4J for reading text from the picture (added, not used yet)

## Project structure

```
Vision_project/
├── app/                     Java window that shows the live tracking
├── docs/                    Write-ups and pictures
├── gradle/, gradlew         Gradle wrapper
└── vision_tracker/
    ├── app.py               Live demo and training data logger
    ├── model/
    │   ├── palm_detection/          Hand detection model
    │   ├── hand_landmark/           21 point hand landmark model
    │   ├── keypoint_classifier/     Hand sign model, data and labels
    │   └── point_history_classifier/  Finger gesture model, data and labels
    ├── utils/               FPS counter, image helpers and the Java stream
    ├── keypoint_classification.ipynb       Retrain hand signs
    └── point_history_classification.ipynb  Retrain finger gestures
```

## Setup and run

### Vision tracker (needs a webcam)

```bash
cd vision_tracker
pip install -r requirements.txt
python app.py
```

Run it from inside `vision_tracker/`, because the model paths are relative. Only `onnxruntime` and `opencv-contrib-python` are needed to run the demo. The other packages in `requirements.txt` are for retraining.

Options:

| Option | Default | What it does |
|---|---|---|
| `--device` | 0 | Camera number |
| `--width` | 640 | Capture width |
| `--height` | 480 | Capture height |
| `--image` | none | Run on a still image instead of the camera |
| `--min_detection_confidence` | 0.6 | How sure the hand detector must be |
| `--disable_image_flip` | off | Turn off the mirror view |
| `--port` | 5005 | Local port the Java app connects to (must match `PORT` in `App.java`) |
| `--record` | off | Save the annotated video to `output.mp4` (slower) |

Keys while it runs:

| Key | Action |
|---|---|
| Esc | Quit |
| n | Normal mode |
| k | Record hand sign keypoints |
| h | Record fingertip history |
| 0 to 9 | Class number to save while recording |
| a | Keep saving the last class number automatically |

### Java app

```bash
./gradlew run
```

Needs Java 21. Run `python app.py` in another terminal. You can start them in either order, because Java keeps trying until Python is ready.

## Retraining the models

1. Press `k` (hand signs) or `h` (finger gestures) and hold up the gesture.
2. Press a number key to save samples under that class.
3. Open `keypoint_classification.ipynb` or `point_history_classification.ipynb` and run it to train and export a new model.
4. Update the matching `_label.csv` file if you added a class.

## Changes from the original code

The original pipeline crashed on current NumPy because some model outputs came back as arrays where single numbers were expected. These were fixed on Dec 10, 2026:

- `utils/utils.py`: the rotation angle is converted to a plain number before `cv2.getRotationMatrix2D`
- `model/hand_landmark/hand_landmark.py`: keypoint coordinates and the left or right hand value are converted to plain numbers

### Final project files (December 2026)

The Java app now has a file for each remaining step: `TextReader`, `WordExplainer`, `VocabularyNotebook` and `Speaker`. They are connected to the app, but their logic is still TODO, and so is `SelectionController`.

![The finished layout, shown with temporary test code](docs/images/final-app-layout.jpg)

*Layout test with a sample photo and temporary test code.*

What each file does and what changed: [docs/final-project-files.md](docs/final-project-files.md).

### Lag fix (December 2026)

The Java window was slow and glitchy. With both apps running on battery, it went from about 5 to about 10 FPS, and the picture went from about 265 ms old to about 122 ms old. These were tests with a sample photo, not a live webcam.

- Python and Java now talk over a local socket instead of `frame.jpg` and `point.json`
- The AI models no longer waste CPU while idle
- Only the newest webcam frame is used
- The red dot stays on one hand when two are visible
- `output.mp4` is only saved with `--record`

| Before (dot jumps between hands) | After (dot stays on one hand, test photo) |
|---|---|
| ![Before](docs/images/before-dot-jumps.jpg) | ![After](docs/images/after-two-hands.jpg) |

Details, before/after code and notes on reaching 30 FPS are in [docs/lag-fix.md](docs/lag-fix.md).

## Roadmap

- [ ] Fingertip crop and OCR
- [ ] Definitions and read aloud
- [ ] AI explanations by reading level
- [ ] Vocabulary notebook
- [ ] Testing with real readers

## Team

- Prince ([@noobifyLol](https://github.com/noobifyLol))
- _Add teammates here_

## Credits and license

The hand tracking pipeline in `vision_tracker/`, including its models, training data and notebooks, comes from [hand-gesture-recognition-using-onnx](https://github.com/PINTO0309/hand-gesture-recognition-using-onnx) by PINTO0309 (Katsuya Hyodo). That project is based on [hand-gesture-recognition-using-mediapipe](https://github.com/Kazuhito00/hand-gesture-recognition-using-mediapipe) by Kazuhito00. It is licensed under Apache 2.0, and its license is kept in `vision_tracker/LICENSE`.

The rest of this repository is under the MIT License (see `LICENSE`).

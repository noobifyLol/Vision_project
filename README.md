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
- Lets you draw a box around something with your finger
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
| `--min_detection_confidence` | 0.15 | How sure the hand detector must be. Low is fine, because hands are checked again later |
| `--disable_image_flip` | off | Turn off the mirror view |
| `--min_hand_size` | 165 | Ignore hands smaller than this many pixels, such as faces in the background |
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

Needs Java 21. Run `python app.py` in a second terminal, and keep both open. You can start them in either order, because Java keeps trying until Python is ready.

## Retraining the models

1. Press `k` (hand signs) or `h` (finger gestures) and hold up the gesture.
2. Press a number key to save samples under that class.
3. Open `keypoint_classification.ipynb` or `point_history_classification.ipynb` and run it to train and export a new model.
4. Update the matching `_label.csv` file if you added a class.

## Changes from the original code

The original pipeline crashed on current NumPy because some model outputs came back as arrays where single numbers were expected. These were fixed on Dec 10, 2026:

- `utils/utils.py`: the rotation angle is converted to a plain number before `cv2.getRotationMatrix2D`
- `model/hand_landmark/hand_landmark.py`: keypoint coordinates and the left or right hand value are converted to plain numbers

### Draw a box with your finger (December 2026)

1. Pick how many seconds you want: 3, 5, 10, 15 or 30.
2. Press **Space** (or click **Start**).
3. Wait for 3, 2, 1.
4. Draw around something with your finger. A green line follows it.
5. Press **Space** again to finish early, or wait for the time to run out. A box appears around your drawing, and the part inside it is shown on the right.

Use your **index finger**. Other fingers do not draw. If the window says "Can't see your index finger!", move your hand slowly or turn it a little.

![Drawing on the left, the finished box on the right](docs/images/draw-a-box.jpg)

*Test picture with a sample hand photo.*

- `FingerDrawing.java` remembers where the fingertip went
- `BoundingBox.java` finds the left, right, top and bottom edges of the drawing
- `SelectionController.java` runs the countdown and the drawing timer
- `App.java` shows the clean picture without hand lines, cuts out the box and flips it so text is not backwards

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

## Problems we ran into

| Problem | Why it happened | What fixed it |
|---|---|---|
| The Java window was slow (about 5 FPS) | Python saved every frame to a file, and idle AI threads used up the CPU | Send frames over a socket, and let idle threads sleep (about 10 FPS on battery) |
| Still not 30 FPS | The AI runs on the CPU only, and the laptop slows down on battery | Not solved yet. Plugging in should help |
| The drawn line glided and made random straight lines | The AI only checked the finger 3 to 6 times a second, and Java joined those few points with straight lines | Follow the finger in the frames the AI skipped (see below) |
| A line shot across the screen after the hand was lost | The new point was joined to the old one | Join them only if the finger can be followed between them |
| The line was broken into pieces | The AI missed the hand for a moment, and we started a new line every time | Wait up to 0.7 seconds and fill in the gap |
| Dots and scribbles in random places | The AI briefly mistook other things for a hand | Only use a hand with a straight index finger, seen 3 times in a row |
| The line was shaky | The AI's fingertip position moves a little each time | Smooth out small shakes |
| The line stopped while the hand was still there | The hand detector is bad at hands that point sideways, and gave them a low score | `hand_area.py` remembers where the hand was and looks there again. The detector also accepts lower scores now |
| The timer got stuck at "0s left" | Java only checked the time when it got a finger position | Check the time for every picture |
| A second box appeared on the same hand and pulled the hand lines away | Our own fix for lost hands did not check the size, so its box could shrink and sit on top of the real one | Skip hands that are too small or suddenly shrink, and keep only the bigger of two boxes on the same hand |
| Nothing was drawn while a finger was up | It was the pinky, and only the index finger draws | The window now says to use the index finger |
| Java only said "Waiting for Python..." | Java and Python were started one after the other in the same terminal, so they never ran together | Use two terminals. The window now says so |
| Python looked frozen when it started, and Ctrl+C showed a long error | It printed nothing while the camera opened, so it was stopped too early | It now prints each step, says "Ready!", and stops cleanly |
| The red dot jumped between two hands | The code used whichever hand came last | Keep following the same hand until it is gone |
| Text looks backwards | The webcam video is mirrored | `cutOut` in `App.java` flips the selected area back |
| Hand lines cover the text | Python draws them on the picture | Python also sends a clean picture |
| A dictionary website refused Java (we tried word lookup) | It blocks programs that look like bots | Another site worked, but word lookup is on hold for now |
| A face was detected as a hand (picture below) | The AI sometimes mistakes other things for a hand | Skip small hands (the face was 108 pixels wide, real hands were about 185 or more) and hands that are not pointing. Not checked much on real faces yet |

![A face detected as a hand, with the face blurred](docs/images/face-seen-as-hand.jpg)

### How we fixed the jumping line

It looked like auto-correct, but it was missing points. The webcam takes about 30 pictures a second, and the AI was only fast enough to look at 3 to 6 of them.

1. `stream.py` now keeps the pictures the AI skipped.
2. `finger_path.py` follows the fingertip through those pictures, forwards and backwards (this is called optical flow). It is much faster than running the AI on every picture.
3. Python sends all of those points to Java, not just one.
4. If the two directions do not agree and the finger moved far, the way is not known. The line gets a gap instead of a made-up straight line.

Our first version still drew broken lines and scribbles:

![Broken lines and scribbles, faces blurred](docs/images/broken-line.jpg)

So we added `FingerTracker` in the same file:

- **Short gaps are filled.** If the hand is gone for less than 0.7 seconds, the line continues when it comes back.
- **False hands are ignored.** A new line only starts after a pointing finger is seen 3 times in a row.
- **Shaking is smoothed.** Small shakes are smoothed a lot, and fast moves only a little, so the line keeps up.

![The same hand movement before and after](docs/images/line-before-after.jpg)

*Computer test: a hand photo moving in a circle, with missed hands, false hands and shaking added on purpose.*

| AI looks at every picture | First version | Now |
|---|---|---|
| Pieces in the drawing | 48 | 1 |
| Farthest point from the real path | 267 pixels | 11 pixels |

### How we stopped losing the hand

In our next recording the line still stopped halfway. We tested the part of the video where the hand moved but no line was drawn:

| 76 pictures from our recording | Before | Now |
|---|---|---|
| Finger found | 0 | 40 |

It is not perfect. The hand is still missed when it moves fast and looks blurry.

### How we improved performance

- Send pictures over a socket instead of saving files
- Let idle AI threads sleep, so they do not use up the CPU
- Always use the newest webcam picture
- Only save `output.mp4` when asked

What slows it down: running on battery and recording the screen. The numbers are in [docs/lag-fix.md](docs/lag-fix.md).

## Next steps

1. **Try it with the webcam.** Does the box land where you drew? Nothing to edit.
2. **Check faces.** Can a face still be picked up as a hand? If yes, use a bigger number for `--min_hand_size`.
3. **Read and explain the word.** This is the teammate part below.

Do one step, run the app, and commit before you start the next one.

## Teammate part

The camera, the finger drawing, the box and cutting out the picture already work. Your part is what happens after the box: **picture -> word -> meaning**. Please make two new files in `app/src/main/java/vision_project/`.

**1. `TextReader.java`**
- Goes in: a picture of a word (`BufferedImage`)
- Comes out: the word (`String`), or `""` if there is no word
- Method: `public String read(BufferedImage picture)`
- Tool to use: Tess4J (add it to `app/build.gradle`)

**2. `WordExplainer.java`**
- Goes in: a word (`String`)
- Comes out: a short meaning (`String`), or `""` if it is not found
- Method: `public String explain(String word)`
- Tool to use: freedictionaryapi.com (free, no key)

**3. Connect it**
- In `App.java`, find `wordSelected`. It gets the picture inside the box, already the right way around.
- Call your two classes there, in a new thread so the window does not freeze.
- The finger can cover part of the word, so draw around it and not over it.

**Rules**
- You do not need the camera. Test with a clear photo of one big word first.
- In `App.java`, only change `wordSelected`. Please do not edit `SelectionController.java`, `BoundingBox.java`, `FingerDrawing.java` or the Python files.
- Work on your own branch and open a pull request.

**It is done when** a photo of the word "science" gives back "science" and its meaning.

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

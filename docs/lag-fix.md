# Fixing the lag between Python and Java

December 2026. Python still does all the AI work and Java still shows the result. What changed is how they talk to each other and how the AI models use the CPU.

## Results

Old Python + old Java against new Python + new Java, taking turns, three 7-second runs each:

| | Before | After |
|---|---|---|
| Frames per second | 4.9 to 5.4 | 9.4 to 10.0 |
| Age of the picture when Python shows it | 260 to 278 ms | 118 to 128 ms |
| Python CPU time per run | 37 to 39 s | 14 to 15 s |
| Dot jumps between two hands (separate 4-second test) | 11 in 36 frames | 0 in 71 frames |

How this was measured: an Intel i7-1195G7 laptop **on battery**, with a simulated 30 FPS webcam showing a moving sample photo (`vision_tracker/hand.png`). It has not been measured with a real webcam yet. With the computer less busy and Java closed, the same test went from about 17 to about 23 FPS.

**Before** (from the screen recording, 6 FPS):

![Before: the Java window at 6 FPS](images/before-lag.jpg)

**After** (the new Java window, test photo):

![After: the new Java window](images/after-one-hand.jpg)

## Fix 1: send frames over a socket instead of files

Python used to save `frame.jpg` and `point.json` for every frame, and Java checked the disk every 50 ms. Java could read a half-written file, or match a point with the wrong picture. Now each picture and its data travel together in one message over a local connection (`127.0.0.1`, port 5005).

```java
// before
JsonObject data = JsonParser.parseReader(
    new FileReader(jsonFile)
).getAsJsonObject();
BufferedImage image = ImageIO.read(imageFile);
Thread.sleep(50);

// after
try (Socket socket = new Socket(HOST, PORT);
     DataInputStream in = new DataInputStream(
         new BufferedInputStream(socket.getInputStream()))) {
    while (true) {
        // the data and the picture are read together with readPart(in)
        ...
    }
}
```

The old `FileReader` was also never closed. The `try (...)` form closes the connection automatically, even after an error.

One message looks like this:

| Part | Size |
|---|---|
| JSON length | 4 bytes (`readInt()`) |
| JSON text, such as `{"hand": true, "x": 247, "y": 313}` | that many bytes |
| JPEG length | 4 bytes (`readInt()`) |
| JPEG picture | that many bytes |

A clean picture was added to the message later. It has no hand lines on it and will be used to read the text inside the box.

The Python side is `JavaStreamer` in `vision_tracker/utils/stream.py`. The Java side is `readPart` in `App.java`.

## Fix 2: stop the AI models fighting over the CPU

Each of the four ONNX models has its own group of threads. By default, idle threads keep spinning (busy-waiting), which takes CPU away from the other models and from Java. Now they sleep. This is in all four model files:

```python
# after
session_option.add_session_config_entry("session.intra_op.allow_spinning", "0")
```

## Fix 3: always use the newest webcam frame

The webcam queues frames while the AI is busy, so the app kept working on old ones. `LatestFrameCamera` in `stream.py` reads the webcam in the background and keeps only the newest frame.

## Fix 4: stop the red dot jumping between hands

With two hands up, the dot went to whichever hand was handled last. These two frames from the recording are 2 seconds apart:

![Before: the dot is on one hand, then on the other](images/before-dot-jumps.jpg)

```python
# before
tip = landmark[8]

# after
tips[trackid] = landmark[8]
...
if tip_trackid not in tips:            # only switch when that hand is gone
    tip_trackid = min(tips) if tips else None
tip = tips.get(tip_trackid)
```

![After: the dot stays on one hand](images/after-two-hands.jpg)

## Fix 5: only record video when asked

Every frame was also being written to `output.mp4`. Now that only happens with `python app.py --record`.

## Why does another ONNX Runtime program reach 30 FPS?

What we know:

- **Power matters most here.** During testing the laptop was on battery and Windows ran the CPU at about 40 to 55% of its normal speed. The same code ranged from about 9 to 25 FPS depending on power and other programs.
- **This app runs only on the CPU.** The code asks for an NVIDIA graphics card (CUDA) first, but this laptop has Intel Iris Xe graphics, so ONNX Runtime uses the CPU.
- **This app does more per frame.** It runs up to four models: palm detection, hand landmarks, hand sign and finger gesture. A program with one small model has much less to do.
- **Spinning threads cost speed.** See Fix 2. The [ONNX Runtime threading guide](https://onnxruntime.ai/docs/performance/tune-performance/threading.html) says spinning is on by default and uses more CPU.

Not known yet: which hardware and models the 30 FPS program used. To compare fairly, run both on the same laptop, plugged in, with other programs closed.

Ideas to try next:

1. Plug in the laptop and close heavy programs.
2. Run palm detection only when no hand is being tracked. It is one of the most expensive steps.
3. Try ONNX Runtime with DirectML or OpenVINO, which can use Intel graphics.

package vision_project;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

// runs the timing: countdown, then drawing, then the box
public class SelectionController {

    public enum State { IDLE, COUNTDOWN, DRAWING, DONE }

    private static final long COUNTDOWN_MS = 3000; // 3, 2, 1

    private long drawMs = 5000; // how long the user has to draw
    private boolean endEarly;   // true when the user wants to stop drawing now

    private State state = State.IDLE;
    private long stateStart; // when the current mode started
    private final FingerDrawing drawing = new FingerDrawing();
    private Rectangle box;
    private boolean justFinished;

    // called when the user picks a time in the window
    public void setDrawSeconds(int seconds) {
        drawMs = seconds * 1000L;
    }

    // called for the button and the space bar: starts a drawing, or ends it early
    public void press() {
        if (state == State.IDLE || state == State.DONE) {
            start();
        } else if (state == State.DRAWING) {
            endEarly = true;
        }
    }

    public void start() {
        drawing.clear();
        box = null;
        justFinished = false;
        endEarly = false;
        changeState(State.COUNTDOWN);
    }

    // called once per camera frame with the newest fingertip position
    public void update(boolean hand, int x, int y, int frameWidth, int frameHeight) {
        if (state == State.DRAWING) {
            drawing.addPoint(hand, x, y);
        }
        checkTime(frameWidth, frameHeight);
    }

    // called for every frame, also when there is no hand, so the time never gets stuck
    public void checkTime(int frameWidth, int frameHeight) {
        if (state == State.COUNTDOWN && elapsed() >= COUNTDOWN_MS) {
            changeState(State.DRAWING);
        } else if (state == State.DRAWING && (endEarly || elapsed() >= drawMs)) {
            box = BoundingBox.around(drawing.getPoints(), frameWidth, frameHeight);
            justFinished = true;
            changeState(State.DONE);
        }
    }

    // true once after a drawing is finished, then false until the next one
    public boolean consumeJustFinished() {
        boolean result = justFinished;
        justFinished = false;
        return result;
    }

    // the big 3, 2, 1 on the camera
    public int secondsLeft() {
        return Math.max(1, toSeconds(COUNTDOWN_MS - elapsed()));
    }

    // shown in the status text while drawing
    public int drawSecondsLeft() {
        return Math.max(0, toSeconds(drawMs - elapsed()));
    }

    public State getState() { return state; }
    public List<Point> getPoints() { return drawing.getPoints(); }
    public boolean startsNewLine(int index) { return drawing.startsNewLine(index); }
    public Rectangle getBox() { return box; }

    // switches mode and restarts the stopwatch
    private void changeState(State newState) {
        state = newState;
        stateStart = System.currentTimeMillis();
    }

    // milliseconds since the current mode started
    private long elapsed() {
        return System.currentTimeMillis() - stateStart;
    }

    // rounds up, so 2.1 seconds shows as 3
    private static int toSeconds(long milliseconds) {
        return (int) Math.ceil(milliseconds / 1000.0);
    }
}

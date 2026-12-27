package vision_project;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Lets the user draw a box with their fingertip.
 * Select -> 3, 2, 1 countdown -> 3 seconds of drawing -> box from the min and max x and y.
 */
public class SelectionController {

    public enum State { IDLE, COUNTDOWN, DRAWING, DONE }

    private static final long COUNTDOWN_MS = 3000; // 3, 2, 1
    private static final long DRAW_MS = 3000;      // how long the user has to draw
    private static final int PADDING = 10;         // extra space around the drawing
    private static final int MIN_SIZE = 20;        // smaller boxes are treated as mistakes

    private State state = State.IDLE;
    private long stateStart;
    private final List<Point> points = new ArrayList<>();
    private Rectangle box;
    private boolean justFinished;

    /**
     * Called when the Select button is pressed.
     * TODO: switch to COUNTDOWN, remember the start time (System.currentTimeMillis()),
     *       clear the old points, set box to null and justFinished to false.
     */
    public void start() {
        // TODO
    }

    /**
     * Called once per camera frame with the newest fingertip position.
     * hand = false or x/y = -1 means no hand in this frame.
     * TODO:
     *  - COUNTDOWN: when COUNTDOWN_MS has passed, switch to DRAWING and restart the timer.
     *  - DRAWING: if there is a hand, add new Point(x, y) to points.
     *             When DRAW_MS has passed: box = makeBox(frameWidth, frameHeight),
     *             switch to DONE and set justFinished = true.
     *  - IDLE / DONE: do nothing.
     */
    public void update(boolean hand, int x, int y, int frameWidth, int frameHeight) {
        // TODO
    }

    /**
     * Builds the box around the drawing.
     * TODO: return null if there are fewer than 2 points.
     *       Find the min and max x and y of all points.
     *       Subtract PADDING from the mins and add it to the maxes,
     *       then keep everything inside 0..frameWidth-1 and 0..frameHeight-1.
     *       Return null if the width or height is smaller than MIN_SIZE.
     *       Otherwise return new Rectangle(minX, minY, width, height).
     */
    private Rectangle makeBox(int frameWidth, int frameHeight) {
        // TODO
        return null;
    }

    /**
     * App.java calls this every frame to know when to show the cropped preview.
     * TODO: return justFinished, then set it back to false (so it is true only once).
     */
    public boolean consumeJustFinished() {
        // TODO
        return false;
    }

    /**
     * Shown as the big 3, 2, 1 on the camera.
     * TODO: time left in the countdown = COUNTDOWN_MS minus the time since stateStart.
     *       Convert to whole seconds rounded up (Math.ceil), never below 1.
     */
    public int secondsLeft() {
        // TODO
        return 3;
    }

    /**
     * Shown in the status text while drawing ("2s left").
     * TODO: same as secondsLeft() but with DRAW_MS, never below 0.
     */
    public int drawSecondsLeft() {
        // TODO
        return 0;
    }

    public State getState() { return state; }
    public List<Point> getPoints() { return points; }
    public Rectangle getBox() { return box; }
}

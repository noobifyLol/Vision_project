package vision_project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

/** Checks the finger drawing, the box and the timing. */
@TestMethodOrder(MethodOrderer.DisplayName.class)
class DrawingTest {

    private static final List<Point> DOTS =
        List.of(new Point(150, 120), new Point(100, 80), new Point(200, 50));

    @Test @DisplayName("addPoint")
    void addPoint() {
        FingerDrawing drawing = new FingerDrawing();
        drawing.addPoint(true, 5, 7);
        drawing.addPoint(false, -1, -1);
        assertEquals(List.of(new Point(5, 7)), drawing.getPoints(),
            "one point with a hand and one without should save only the first");
    }

    @Test @DisplayName("a lost hand starts a new line")
    void lostHand() {
        FingerDrawing drawing = new FingerDrawing();
        drawing.addPoint(true, 1, 1);
        drawing.addPoint(true, 2, 2);
        drawing.addPoint(false, -1, -1);
        drawing.addPoint(true, 300, 300);
        drawing.addPoint(true, 301, 301);
        assertFalse(drawing.startsNewLine(1), "still the same line");
        assertTrue(drawing.startsNewLine(2), "the hand came back somewhere else");
        assertFalse(drawing.startsNewLine(3), "the new line continues");
    }

    @Test @DisplayName("clear")
    void clear() {
        FingerDrawing drawing = new FingerDrawing();
        drawing.getPoints().add(new Point(1, 1));
        drawing.clear();
        assertTrue(drawing.getPoints().isEmpty(), "the list should be empty after clear()");
    }

    @Test @DisplayName("findLeft")
    void left() {
        assertEquals(100, BoundingBox.findLeft(DOTS), "smallest x");
    }

    @Test @DisplayName("findRight")
    void right() {
        assertEquals(200, BoundingBox.findRight(DOTS), "biggest x");
    }

    @Test @DisplayName("findTop")
    void top() {
        assertEquals(50, BoundingBox.findTop(DOTS), "smallest y");
    }

    @Test @DisplayName("findBottom")
    void bottom() {
        assertEquals(120, BoundingBox.findBottom(DOTS), "biggest y");
    }

    @Test @DisplayName("around")
    void around() {
        assertEquals(new Rectangle(90, 40, 120, 90), BoundingBox.around(DOTS, 640, 480),
            "box with 10 pixels of padding");
        assertNull(BoundingBox.around(List.of(new Point(50, 50)), 640, 480),
            "one point is not a drawing");
        assertNull(BoundingBox.around(List.of(new Point(50, 2), new Point(100, 3)), 640, 10),
            "a box that is too small should be null");

        Rectangle edge = BoundingBox.around(
            List.of(new Point(2, 3), new Point(638, 478)), 640, 480);
        assertNotNull(edge, "a drawing near the edge should still get a box");
        assertTrue(new Rectangle(0, 0, 640, 480).contains(edge),
            "the box must stay inside the picture");
    }

    @Test @DisplayName("start")
    void start() {
        SelectionController selection = new SelectionController();
        selection.getPoints().add(new Point(1, 1));
        selection.start();
        assertEquals(SelectionController.State.COUNTDOWN, selection.getState(), "the first mode");
        assertTrue(selection.getPoints().isEmpty(), "the old drawing should be gone");
        assertNull(selection.getBox(), "there is no box yet");
    }

    @Test @DisplayName("secondsLeft")
    void secondsLeft() throws InterruptedException {
        SelectionController selection = new SelectionController();
        selection.start();
        assertEquals(3, selection.secondsLeft(), "right after start");
        Thread.sleep(1200);
        assertEquals(2, selection.secondsLeft(), "1.2 seconds after start");
    }

    @Test @DisplayName("the drawing ends even when no hand is found")
    void noHand() throws InterruptedException {
        SelectionController selection = new SelectionController();
        selection.press();
        Thread.sleep(3100);
        selection.checkTime(640, 480);
        assertEquals(SelectionController.State.DRAWING, selection.getState(), "countdown is over");
        selection.press();
        selection.checkTime(640, 480);
        assertEquals(SelectionController.State.DONE, selection.getState(), "space still works");
        assertNull(selection.getBox(), "nothing was drawn");
    }

    @Test @DisplayName("cutOut")
    void cutOut() {
        BufferedImage image = new BufferedImage(100, 50, BufferedImage.TYPE_INT_RGB);
        image.setRGB(10, 5, 0xFF0000); // top left corner of the box
        Rectangle box = new Rectangle(10, 5, 30, 20);
        BufferedImage same = App.cutOut(image, box, false);
        BufferedImage flipped = App.cutOut(image, box, true);
        assertEquals(30, same.getWidth(), "width of the box");
        assertEquals(20, same.getHeight(), "height of the box");
        assertEquals(0xFFFF0000, same.getRGB(0, 0), "not flipped");
        assertEquals(0xFFFF0000, flipped.getRGB(29, 0), "flipped");
    }

    @Test @DisplayName("space ends the drawing early")
    void endEarly() throws InterruptedException {
        SelectionController selection = new SelectionController();
        selection.setDrawSeconds(30);
        selection.press();
        selection.press(); // does nothing during the countdown
        Thread.sleep(3100);
        selection.update(true, 100, 100, 640, 480);
        assertEquals(30, selection.drawSecondsLeft(), "the chosen time");
        selection.update(true, 100, 100, 640, 480);
        selection.press();
        selection.update(true, 200, 200, 640, 480);
        assertEquals(SelectionController.State.DONE, selection.getState(), "ended early");
        assertEquals(new Rectangle(90, 90, 120, 120), selection.getBox(), "the finished box");
        selection.press();
        assertEquals(SelectionController.State.COUNTDOWN, selection.getState(), "starts again");
    }

    @Test @DisplayName("update and consumeJustFinished")
    void wholeDrawing() throws InterruptedException {
        SelectionController selection = new SelectionController();
        selection.setDrawSeconds(3);
        selection.start();
        selection.update(true, 300, 300, 640, 480);
        assertEquals(SelectionController.State.COUNTDOWN, selection.getState(),
            "still counting down");
        Thread.sleep(3100);
        selection.update(true, 100, 100, 640, 480);
        assertEquals(SelectionController.State.DRAWING, selection.getState(),
            "drawing starts after 3 seconds");
        assertTrue(selection.drawSecondsLeft() >= 2, "the stopwatch should start again");
        selection.update(true, 100, 100, 640, 480);
        selection.update(true, 200, 200, 640, 480);
        assertFalse(selection.consumeJustFinished(), "not finished yet");
        Thread.sleep(3100);
        selection.update(true, 200, 200, 640, 480);
        assertEquals(SelectionController.State.DONE, selection.getState(),
            "done after 3 more seconds");
        assertEquals(new Rectangle(90, 90, 120, 120), selection.getBox(), "the finished box");
        assertTrue(selection.consumeJustFinished(), "true the first time");
        assertFalse(selection.consumeJustFinished(), "false the second time");
    }
}

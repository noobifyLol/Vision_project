package vision_project;

import java.awt.Point;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// remembers every place the fingertip went. App.java joins the points into the green line
public class FingerDrawing {

    private final List<Point> points = new ArrayList<>();
    private final Set<Integer> lineStarts = new HashSet<>(); // where a new line begins
    private boolean handLost;

    // adds one point. If the hand was lost, the next point starts a new line
    public void addPoint(boolean hand, int x, int y) {
        if (!hand) {
            handLost = true;
        } else {
            if (handLost) {
                lineStarts.add(points.size());
                handLost = false;
            }
            points.add(new Point(x, y));
        }
    }

    // removes the old drawing so a new one can start
    public void clear() {
        points.clear();
        lineStarts.clear();
        handLost = false;
    }

    // true when this point should not be joined to the one before it
    public boolean startsNewLine(int index) {
        return lineStarts.contains(index);
    }

    public List<Point> getPoints() {
        return points;
    }
}

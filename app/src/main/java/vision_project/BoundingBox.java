package vision_project;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

// finds the smallest box that fits around the whole drawing
public class BoundingBox {

    private static final int PADDING = 10;  // extra space around the drawing
    private static final int MIN_SIZE = 20; // smaller boxes are treated as mistakes

    static int findLeft(List<Point> points) {
        int left = points.get(0).x; // best so far
        for (Point point : points) {
            left = Math.min(left, point.x);
        }
        return left;
    }

    static int findRight(List<Point> points) {
        int right = points.get(0).x;
        for (Point point : points) {
            right = Math.max(right, point.x);
        }
        return right;
    }

    // the top edge is the smallest y, because y gets bigger going down the screen
    static int findTop(List<Point> points) {
        int top = points.get(0).y;
        for (Point point : points) {
            top = Math.min(top, point.y);
        }
        return top;
    }

    static int findBottom(List<Point> points) {
        int bottom = points.get(0).y;
        for (Point point : points) {
            bottom = Math.max(bottom, point.y);
        }
        return bottom;
    }

    // returns the box, or null if the drawing is too small to use
    public static Rectangle around(List<Point> points, int frameWidth, int frameHeight) {
        if (points.size() < 2) {
            return null;
        }

        // Add the padding, but stay inside the picture.
        int left = Math.max(0, findLeft(points) - PADDING);
        int top = Math.max(0, findTop(points) - PADDING);
        int right = Math.min(frameWidth - 1, findRight(points) + PADDING);
        int bottom = Math.min(frameHeight - 1, findBottom(points) + PADDING);

        int width = right - left;
        int height = bottom - top;
        if (width < MIN_SIZE || height < MIN_SIZE) {
            return null;
        }
        return new Rectangle(left, top, width, height);
    }
}

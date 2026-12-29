
package vision_project;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class App {

    private static final int PORT = 5005; // same port as app.py
    private static final String WAITING = "Waiting for Python. Run app.py in a second terminal";

    public String getGreeting() {
        return "Hello World!";
    }
    public static void main(String[] args) throws InterruptedException {
        JFrame window = new JFrame("Hand Tracking");
        JLabel display = new JLabel("", JLabel.CENTER);

        SelectionController selection = new SelectionController();
        Font font = new Font("SansSerif", Font.BOLD, 20);

        // tells the user what to do
        JLabel help = new JLabel(WAITING, JLabel.CENTER);
        help.setFont(font);
        help.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton selectButton = new JButton("Start (Space)");
        selectButton.setFont(font);
        selectButton.addActionListener(e -> selection.press());

        // lets the user pick how long they can draw
        JComboBox<Integer> timePicker = new JComboBox<>(new Integer[] {3, 5, 10, 15, 30});
        timePicker.setFont(font);
        timePicker.setSelectedItem(5);
        timePicker.addActionListener(e ->
            selection.setDrawSeconds((Integer) timePicker.getSelectedItem()));

        JLabel timeLabel = new JLabel("   Seconds to draw:");
        timeLabel.setFont(font);

        JPanel controls = new JPanel();
        controls.add(selectButton);
        controls.add(timeLabel);
        controls.add(timePicker);

        // the space bar does the same thing as the button
        boolean[] spaceDown = {false}; // so holding space only counts once
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getKeyCode() != KeyEvent.VK_SPACE) {
                return false;
            }
            if (e.getID() == KeyEvent.KEY_PRESSED && !spaceDown[0]) {
                selection.press();
            }
            spaceDown[0] = e.getID() == KeyEvent.KEY_PRESSED;
            return true; // stops space from also clicking the button
        });

        window.add(help, BorderLayout.NORTH);
        window.add(display);
        // shows the part of the picture inside the box
        JLabel preview = new JLabel("", JLabel.CENTER);
        preview.setPreferredSize(new Dimension(240, 0)); // keeps the camera from moving
        preview.setFont(font);
        preview.setHorizontalTextPosition(JLabel.CENTER);
        preview.setVerticalTextPosition(JLabel.TOP);
        window.add(preview, BorderLayout.EAST);
        window.add(controls, BorderLayout.SOUTH);
        window.setSize(960, 680);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setVisible(true);

        boolean toldUser = false; // so the message is only printed once
        while (true) {
            try (Socket socket = new Socket("127.0.0.1", PORT);
                 DataInputStream in = new DataInputStream(
                     new BufferedInputStream(socket.getInputStream()))) {

                toldUser = false;
                while (true) {
                    JsonObject data = JsonParser.parseString(
                        new String(readPart(in), StandardCharsets.UTF_8)
                    ).getAsJsonObject();
                    readPart(in); // picture with hand lines, only for testing
                    BufferedImage image = ImageIO.read(new ByteArrayInputStream(readPart(in)));

                    boolean hand = data.get("hand").getAsBoolean();
                    int x = data.get("x").getAsInt();
                    int y = data.get("y").getAsInt();

                    // the button and the drawing have to run on the same thread
                    SwingUtilities.invokeLater(() -> {
                        // no hand, or it jumped: do not join the next point to the old line
                        if (data.get("jump").getAsBoolean()) {
                            selection.update(false, -1, -1, image.getWidth(), image.getHeight());
                        }
                        // every place the finger went since the last picture
                        for (JsonElement p : data.getAsJsonArray("path")) {
                            selection.update(true, p.getAsJsonArray().get(0).getAsInt(),
                                             p.getAsJsonArray().get(1).getAsInt(),
                                             image.getWidth(), image.getHeight());
                        }

                        selection.checkTime(image.getWidth(), image.getHeight());

                        // cut out the box before anything is drawn on the picture
                        if (selection.consumeJustFinished() && selection.getBox() != null) {
                            BufferedImage word = cutOut(image, selection.getBox(),
                                                        data.get("mirrored").getAsBoolean());
                            preview.setText("Your selection:");
                            preview.setIcon(new ImageIcon(fit(word, 220, 400)));
                            wordSelected(word);
                        } else if (selection.getState() != SelectionController.State.DONE) {
                            preview.setText("");
                            preview.setIcon(null);
                        }

                        Graphics2D g = image.createGraphics();
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                           RenderingHints.VALUE_ANTIALIAS_ON);

                        if (hand) {
                            g.setColor(Color.RED);
                            g.fillOval(x - 8, y - 8, 16, 16);
                        }

                        drawSelection(g, selection);
                        g.dispose();

                        display.setIcon(new ImageIcon(image));
                        help.setText(helpText(selection, hand));
                        selectButton.setText(buttonText(selection));
                        timePicker.setEnabled(selection.getState() != SelectionController.State.DRAWING);
                        window.setTitle(
                            hand ? "Hand Tracking - X: " + x + " Y: " + y
                                 : "Hand Tracking - No Hand Detected"
                        );
                    });
                }

            } catch (IOException e) {
                if (!toldUser) {
                    System.out.println(WAITING);
                    SwingUtilities.invokeLater(() -> help.setText(WAITING));
                    toldUser = true;
                }
                Thread.sleep(1000);
            }
        }
    }

    // TEAMMATE: start here. word is the picture inside the box, the right way around.
    // Slow work, like reading the text, should run in its own thread.
    private static void wordSelected(BufferedImage word) {
        System.out.println("Selected " + word.getWidth() + " x " + word.getHeight());
    }

    // copies the part inside the box, and flips it so text is not backwards
    static BufferedImage cutOut(BufferedImage image, Rectangle box, boolean mirrored) {
        BufferedImage part = new BufferedImage(box.width, box.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = part.createGraphics();
        int left = mirrored ? box.x + box.width : box.x;
        int right = mirrored ? box.x : box.x + box.width;
        g.drawImage(image, 0, 0, box.width, box.height,
                    left, box.y, right, box.y + box.height, null);
        g.dispose();
        return part;
    }

    // makes the picture smaller when it does not fit in the window
    private static Image fit(BufferedImage image, int maxWidth, int maxHeight) {
        double scale = Math.min(1, Math.min((double) maxWidth / image.getWidth(),
                                            (double) maxHeight / image.getHeight()));
        return image.getScaledInstance(Math.max(1, (int) (image.getWidth() * scale)),
                                       Math.max(1, (int) (image.getHeight() * scale)),
                                       Image.SCALE_SMOOTH);
    }

    private static String helpText(SelectionController selection, boolean hand) {
        return switch (selection.getState()) {
            case IDLE -> "Press Space to start";
            case COUNTDOWN -> "Get ready! Point with your index finger";
            case DRAWING -> (hand ? "Draw now! " : "Can't see your index finger! ")
                + selection.drawSecondsLeft() + "s left. Press Space to finish";
            case DONE -> selection.getBox() == null
                ? "No box was drawn. Press Space to try again"
                : "Done! Press Space to draw again";
        };
    }

    private static String buttonText(SelectionController selection) {
        return switch (selection.getState()) {
            case IDLE, DONE -> "Start (Space)";
            case COUNTDOWN -> "Get ready...";
            case DRAWING -> "Finish (Space)";
        };
    }

    // every part from python starts with its length
    private static byte[] readPart(DataInputStream in) throws IOException {
        byte[] part = new byte[in.readInt()];
        in.readFully(part);
        return part;
    }

    // draws the countdown, the finger line or the finished box
    private static void drawSelection(Graphics2D g, SelectionController selection) {
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (selection.getState()) {
            case COUNTDOWN -> {
                g.setColor(Color.WHITE);
                g.setFont(new Font("SansSerif", Font.BOLD, 120));
                g.drawString("" + selection.secondsLeft(), 285, 280);
            }
            case DRAWING -> {
                g.setColor(Color.GREEN);
                List<Point> points = selection.getPoints();
                for (int i = 1; i < points.size(); i++) {
                    Point a = points.get(i - 1);
                    Point b = points.get(i);
                    if (!selection.startsNewLine(i)) {
                        g.drawLine(a.x, a.y, b.x, b.y);
                    }
                }
            }
            case DONE -> {
                Rectangle box = selection.getBox();
                if (box != null) {
                    g.setColor(Color.CYAN);
                    g.drawRect(box.x, box.y, box.width, box.height);
                }
            }
            default -> { }
        }
    }
}

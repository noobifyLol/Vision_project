package vision_project;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class App {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 5005; // must match --port in vision_tracker/app.py

    /** One picture and the tracking data that was measured on that same picture. */
    record HandFrame(BufferedImage image, JsonObject data) {}

    /** Draws the newest frame. Swing calls paintComponent after every repaint(). */
    static class VideoPanel extends JPanel {
        private HandFrame frame;
        private final SelectionController selection;

        VideoPanel(SelectionController selection) {
            this.selection = selection;
            setPreferredSize(new Dimension(640, 480));
        }

        BufferedImage currentImage() {
            return frame == null ? null : frame.image();
        }

        void showFrame(HandFrame newFrame) {
            frame = newFrame;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (frame == null) {
                g.drawString("Waiting for Python (run app.py in vision_tracker)...", 20, 30);
                return;
            }

            // The image is drawn at (0, 0) at full size, so Python's x and y work here unchanged.
            g.drawImage(frame.image(), 0, 0, null);

            JsonObject data = frame.data();
            if (data.get("hand").getAsBoolean()) {
                int x = data.get("x").getAsInt();
                int y = data.get("y").getAsInt();
                g.setColor(Color.RED);
                g.fillOval(x - 8, y - 8, 16, 16);
            }

            drawSelection((Graphics2D) g);
        }

        /** Countdown number, the finger trail while drawing, and the finished box. */
        private void drawSelection(Graphics2D g2) {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = frame.image().getWidth();
            int h = frame.image().getHeight();

            switch (selection.getState()) {
                case COUNTDOWN -> {
                    g2.setFont(new Font("SansSerif", Font.BOLD, 120));
                    String n = String.valueOf(selection.secondsLeft());
                    int textW = g2.getFontMetrics().stringWidth(n);
                    g2.setColor(new Color(0, 0, 0, 120));
                    g2.fillOval(w / 2 - 90, h / 2 - 130, 180, 180);
                    g2.setColor(Color.WHITE);
                    g2.drawString(n, w / 2 - textW / 2, h / 2);
                }
                case DRAWING -> {
                    g2.setColor(Color.GREEN);
                    g2.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    java.util.List<Point> pts = selection.getPoints();
                    for (int i = 1; i < pts.size(); i++) {
                        Point a = pts.get(i - 1);
                        Point b = pts.get(i);
                        g2.drawLine(a.x, a.y, b.x, b.y);
                    }
                }
                case DONE -> {
                    Rectangle box = selection.getBox();
                    if (box != null) {
                        g2.setColor(Color.CYAN);
                        g2.setStroke(new BasicStroke(3));
                        g2.drawRect(box.x, box.y, box.width, box.height);
                    }
                }
                default -> { }
            }
        }
    }

    public String getGreeting() {
        return "Hello World!";
    }

    /** Reads one message: JSON length, JSON bytes, JPEG length, JPEG bytes. */
    static HandFrame readFrame(DataInputStream in) throws IOException {
        byte[] json = new byte[in.readInt()];
        in.readFully(json);
        byte[] jpeg = new byte[in.readInt()];
        in.readFully(jpeg);

        JsonObject data = JsonParser.parseString(new String(json, StandardCharsets.UTF_8))
            .getAsJsonObject();
        return new HandFrame(ImageIO.read(new ByteArrayInputStream(jpeg)), data);
    }

    public static void main(String[] args) throws InterruptedException {
        ImageIO.setUseCache(false); // decode in memory instead of through temp files

        JFrame window = new JFrame("Hand Tracking");
        SelectionController selection = new SelectionController();
        VideoPanel panel = new VideoPanel(selection);

        // Sidebar: Select button, status, and a preview of the area inside the box
        JButton selectButton = new JButton("Select");
        JLabel status = new JLabel("Press Select, then draw around the text.");
        JLabel boxInfo = new JLabel(" ");
        JLabel preview = new JLabel();
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        sidebar.setPreferredSize(new Dimension(300, 480));
        sidebar.add(selectButton);
        sidebar.add(javax.swing.Box.createVerticalStrut(12));
        sidebar.add(status);
        sidebar.add(javax.swing.Box.createVerticalStrut(8));
        sidebar.add(boxInfo);
        sidebar.add(javax.swing.Box.createVerticalStrut(8));
        sidebar.add(new JLabel("Selected area:"));
        sidebar.add(preview);

        selectButton.addActionListener(e -> {
            selection.start();
            preview.setIcon(null);
            boxInfo.setText(" ");
        });

        SwingUtilities.invokeLater(() -> {
            window.setLayout(new BorderLayout());
            window.add(panel, BorderLayout.CENTER);
            window.add(sidebar, BorderLayout.EAST);
            window.pack();
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setVisible(true);
        });

        // This thread only waits for data. All drawing happens on Swing's own thread.
        while (true) {
            try (Socket socket = new Socket(HOST, PORT);
                 DataInputStream in = new DataInputStream(
                     new BufferedInputStream(socket.getInputStream()))) {
                while (true) {
                    HandFrame frame = readFrame(in);
                    SwingUtilities.invokeLater(() -> {
                        JsonObject data = frame.data();
                        selection.update(data.get("hand").getAsBoolean(),
                                         data.get("x").getAsInt(), data.get("y").getAsInt(),
                                         frame.image().getWidth(), frame.image().getHeight());
                        panel.showFrame(frame);
                        window.setTitle(titleFor(data));
                        status.setText(statusFor(selection));

                        if (selection.consumeJustFinished()) {
                            Rectangle box = selection.getBox();
                            if (box == null) {
                                boxInfo.setText("No box. Keep your hand in view and try again.");
                            } else {
                                boxInfo.setText("Box: x=" + box.x + " y=" + box.y
                                        + " w=" + box.width + " h=" + box.height);
                                // This crop is what Tess4J will read next.
                                BufferedImage crop = frame.image()
                                        .getSubimage(box.x, box.y, box.width, box.height);
                                preview.setIcon(new ImageIcon(crop));
                            }
                        }
                    });
                }
            } catch (IOException e) {
                System.out.println("Waiting for Python on port " + PORT + "...");
                Thread.sleep(1000);
            }
        }
    }

    private static String statusFor(SelectionController selection) {
        return switch (selection.getState()) {
            case IDLE -> "Press Select, then draw around the text.";
            case COUNTDOWN -> "Get ready... " + selection.secondsLeft();
            case DRAWING -> "Draw around the text! " + selection.drawSecondsLeft() + "s left";
            case DONE -> "Done. Press Select to draw again.";
        };
    }

    private static String titleFor(JsonObject data) {
        if (!data.get("hand").getAsBoolean()) {
            return "Hand Tracking - No Hand Detected";
        }
        return "Hand Tracking - X: " + data.get("x").getAsInt() + " Y: " + data.get("y").getAsInt();
    }
}

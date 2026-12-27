package vision_project;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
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

        VideoPanel() {
            setPreferredSize(new Dimension(640, 480));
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
        VideoPanel panel = new VideoPanel();
        SwingUtilities.invokeLater(() -> {
            window.add(panel);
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
                        panel.showFrame(frame);
                        window.setTitle(titleFor(frame.data()));
                    });
                }
            } catch (IOException e) {
                System.out.println("Waiting for Python on port " + PORT + "...");
                Thread.sleep(1000);
            }
        }
    }

    private static String titleFor(JsonObject data) {
        if (!data.get("hand").getAsBoolean()) {
            return "Hand Tracking - No Hand Detected";
        }
        return "Hand Tracking - X: " + data.get("x").getAsInt() + " Y: " + data.get("y").getAsInt();
    }
}

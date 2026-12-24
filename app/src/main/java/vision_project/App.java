
package vision_project;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileReader;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class App {

    private static final String TRACKER_PATH = "../vision_tracker/";
    public String getGreeting() {
        return "Hello World!";
    }
    public static void main(String[] args) {
        JFrame window = new JFrame("Hand Tracking");
        JLabel display = new JLabel();

        window.add(display);
        window.setSize(800, 600);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setVisible(true);

        while (true) {
            try {
                File jsonFile = new File(TRACKER_PATH + "point.json");
                File imageFile = new File(TRACKER_PATH + "frame.jpg");

                if (jsonFile.exists() && imageFile.exists()) {

                    JsonObject data = JsonParser.parseReader(
                        new FileReader(jsonFile)
                    ).getAsJsonObject();

                    boolean hand = data.get("hand").getAsBoolean();
                    int x = data.get("x").getAsInt();
                    int y = data.get("y").getAsInt();

                    BufferedImage image = ImageIO.read(imageFile);

                    if (image != null) {
                        Graphics2D g = image.createGraphics();

                        if (hand) {
                            g.setColor(Color.RED);
                            g.fillOval(x - 8, y - 8, 16, 16);
                        }

                        g.dispose();

                        display.setIcon(new ImageIcon(image));
                        window.setTitle(
                            hand ? "Hand Tracking - X: " + x + " Y: " + y
                                 : "Hand Tracking - No Hand Detected"
                        );
                    }
                }

                Thread.sleep(50);

            } catch (Exception e) {
                System.out.println("Waiting for Python files...");
            }
        }
    }
}

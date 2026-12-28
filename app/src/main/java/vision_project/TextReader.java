package vision_project;

import java.awt.image.BufferedImage;

/**
 * Step 3: turns the picture inside the box into text, using Tess4J (Tesseract OCR).
 * App.java calls read() in the background, so it is fine if it takes a second.
 */
public class TextReader {

    // TODO: make one Tesseract object here and reuse it (import net.sourceforge.tess4j.Tesseract).

    /**
     * Sets up Tesseract once, when the app starts.
     * TODO: tell Tesseract where its "tessdata" folder is, and that the language is "eng".
     *       Look up: LoadLibs.extractTessResources, setDatapath, setLanguage.
     */
    public TextReader() {
        // TODO
    }

    /**
     * Reads the text in the picture. The picture is clean and already un-mirrored.
     * TODO: 1. Make the picture bigger with enlarge(), because small text is hard to read.
     *       2. Ask Tesseract for the text (look up: doOCR).
     *       3. Clean up the text with cleanUp() and return it.
     * Return "" if nothing was found.
     */
    public String read(BufferedImage picture) throws Exception {
        // TODO
        return "";
    }

    /**
     * TODO: return a copy that is 2 or 3 times bigger.
     *       Look up: new BufferedImage, createGraphics, drawImage with a width and height,
     *       and RenderingHints.KEY_INTERPOLATION for a smoother result.
     */
    private BufferedImage enlarge(BufferedImage picture) {
        // TODO
        return picture;
    }

    /**
     * TODO: OCR text often has line breaks and extra symbols. Decide what to keep.
     *       Look up: String.replaceAll, String.strip.
     */
    private String cleanUp(String text) {
        // TODO
        return text;
    }
}

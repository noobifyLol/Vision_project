package vision_project;

/**
 * Step 5: reads text aloud with the voice built into Windows.
 * App.java calls speak() in the background, so it is fine to wait until the voice is done.
 */
public class Speaker {

    /**
     * TODO: 1. If the text is empty, do nothing.
     *       2. Start PowerShell with a fixed command that reads one line of input and speaks it
     *          (look up: ProcessBuilder, and "PowerShell System.Speech SpeechSynthesizer").
     *       3. Send the text through the program's input (look up: Process.getOutputStream).
     *       4. Wait for it to finish (look up: Process.waitFor).
     *
     * Do not glue the text into the PowerShell command itself. The text comes from a photo or
     * the internet, and PowerShell could run part of it as a command.
     */
    public void speak(String text) throws Exception {
        // TODO
    }
}

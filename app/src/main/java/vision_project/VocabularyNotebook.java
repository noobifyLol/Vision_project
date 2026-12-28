package vision_project;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Step 6: remembers the words the reader looked up, even after the app is closed.
 * The words are kept in a list and saved to a JSON file.
 */
public class VocabularyNotebook {

    /** One saved word. */
    public record Entry(String word, String meaning) {}

    private final Path file;
    private final List<Entry> entries = new ArrayList<>();

    public VocabularyNotebook(Path file) {
        this.file = file;
    }

    /**
     * Called once when the app starts.
     * TODO: if the file exists, read it and put its entries in the list.
     *       Look up: Files.exists, Files.readString, Gson.fromJson with Entry[].class, List.of.
     */
    public void load() throws Exception {
        // TODO
    }

    /**
     * Called after a word was explained.
     * TODO: skip the word if contains(word) is true. Otherwise add a new Entry and call save().
     */
    public void add(String word, String meaning) throws Exception {
        // TODO
    }

    /**
     * TODO: return true if the word is already saved. "Book" and "book" should count as the same.
     *       Look up: String.equalsIgnoreCase.
     */
    public boolean contains(String word) {
        // TODO
        return false;
    }

    /**
     * TODO: turn the list into JSON and write it to the file.
     *       Look up: Gson.toJson, Files.writeString.
     */
    private void save() throws Exception {
        // TODO
    }

    public List<Entry> getEntries() { return entries; }
}

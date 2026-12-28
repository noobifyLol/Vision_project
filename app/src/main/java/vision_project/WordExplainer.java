package vision_project;

/**
 * Step 4: finds a short, simple meaning for a word.
 * App.java calls explain() in the background, so it is fine to wait for the internet here.
 */
public class WordExplainer {

    // A free dictionary that needs no key. The word goes at the end of the address.
    private static final String DICTIONARY_URL = "https://freedictionaryapi.com/api/v1/entries/en/";

    /**
     * Returns the meaning of the word, or "" if it was not found.
     * TODO: 1. Build the address. Make the word safe for a URL (look up: URLEncoder.encode).
     *       2. Send the request (look up: HttpClient, HttpRequest, HttpResponse.BodyHandlers).
     *       3. If the status code is not 200, return "".
     *       4. Return findMeaning(body).
     * Later: swap this for an AI explanation at the reader's level.
     *        Never write an API key in the code. Read it with System.getenv.
     */
    public String explain(String word) throws Exception {
        // TODO
        return "";
    }

    /**
     * Picks the first definition out of the dictionary's JSON answer.
     * TODO: open DICTIONARY_URL + "book" in a browser first to see its shape:
     *       "entries" list -> "senses" list -> "definition".
     *       A list can be empty if the word is unknown, so check that first.
     *       Look up: JsonParser.parseString, getAsJsonObject, getAsJsonArray, isEmpty, getAsString.
     */
    private String findMeaning(String json) {
        // TODO
        return "";
    }
}

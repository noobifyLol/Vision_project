# Final project files

The app reads a word that you draw a box around, explains it, says it aloud and saves it.

![The finished layout](images/final-app-layout.jpg)

*Test picture: a sample hand photo with the word "science" added. The logic was filled in with temporary test code to check that all the parts connect. The files in this project still have TODOs.*

## How the parts connect

```
Python (app.py)              Java
webcam + AI  --socket-->  App
                           |-- SelectionController   box around the text
                           |-- TextReader            picture -> word
                           |-- WordExplainer         word -> meaning
                           |-- VocabularyNotebook    saves the word
                           '-- Speaker               says it aloud
```

`App.lookUp` calls them in that order in the background, so the video keeps moving.

## What is done and what is left

| File | Status |
|---|---|
| `App.java` | Done. Connects everything and shows the results |
| `app.py`, `utils/stream.py` | Done. Also send a clean picture without hand lines |
| `SelectionController.java` | TODO |
| `TextReader.java` | TODO |
| `WordExplainer.java` | TODO |
| `VocabularyNotebook.java` | TODO |
| `Speaker.java` | TODO |

The app already runs with unfinished files. It just shows a message such as "No text found".

## What changed to make this work

**The message from Python has a third part.** The picture shown on screen has hand lines on it, which would confuse text reading, so Python now also sends the plain picture:

| Part | Before | After |
|---|---|---|
| Data (JSON) | yes | yes, plus `"mirrored"` |
| Picture with hand lines | yes | yes |
| Clean picture | no | yes |

Python and Java must both be up to date, because an old version of one cannot talk to a new version of the other.

**The selected area is flipped back.** The video is mirrored, so text appears backwards. `cropForReading` in `App.java` cuts out the box and flips it.

**Tess4J was added** in `app/build.gradle`. It includes the English language data, so nothing else has to be installed.

**Saved words** go in `app/vocabulary.json`, which Git ignores.

## Good to know

- The dictionary is [freedictionaryapi.com](https://freedictionaryapi.com). It needs internet and no key. The first one we tried, dictionaryapi.dev, refused requests from Java.
- `Speaker` uses the Windows voice, so it only works on Windows.
- The webcam picture is 640x480. Start with large text, because small print may be too blurry to read.

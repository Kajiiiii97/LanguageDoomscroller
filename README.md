# LangScroll

A scroll feed of short reading passages for learning Japanese and German. Swipe up for the next
passage: the top half is the text, the bottom half is multiple-choice questions about it.

## Features

- **Japanese and German**, switch with the button in the top left.
- **Levels A1, A2, B1, B2, C1** (Japanese also shows the matching JLPT level, N5 to N1), or All.
- **Questions** one at a time with instant feedback, then your score. Retry any time.
- **Tap a sentence** to see its English (and the kana reading for Japanese), and bookmark it.
- **Translate button** shows the whole passage sentence by sentence with English underneath.
- Progress per level, unread passages come first. Works fully offline.

## Content

Passages live in `tools/passages_ja.py` and `tools/passages_de.py`. The first option of every
question is the correct one (the app shuffles them). After editing, run:

```
pip install -r tools/requirements.txt
python3 tools/build_passages.py
```

It checks every question has 4 distinct options and every Japanese sentence with kanji has a kana
reading, then writes `app/src/main/assets/passages/*.json`.

## Building

```
./gradlew assembleRelease
# -> app/build/outputs/apk/release/app-release.apk
```

## Download

Latest APK: https://github.com/Kajiiiii97/LanguageDoomscroller/raw/claude/determined-curie-j4je35/apk/LangScroll.apk

## Tapping words

Every word in a passage can be tapped to see its meaning (and its kana reading and dictionary form for Japanese).
`tools/words.py` splits the sentences into words: SudachiPy for Japanese, simplemma for German base forms.
The meanings live in `tools/glossary_ja.txt` and `tools/glossary_de.txt`. The build fails and lists any word that
has no meaning yet, so new passages need their new words added there.

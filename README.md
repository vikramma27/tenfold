<p align="center"><img src="site/icon.svg" width="120" alt=""></p>

# Tenfold

**Ten new words a day. Each one performs what it means.**

Tenfold is a free English–Tamil dictionary for Android that teaches at least ten new words every day. *Plummet* drops from the top of the screen. *Smoulder* glows and throws sparks. *Dwindle* gets thinner while you look at it. There are twenty-one such ways to move, each with its own light.

Its sign says what it does: an English letter steps into the light, and its shadow is the Tamil one.

[**Website**](https://vikramma27.github.io/tenfold/) · [**Download for Android 9 and newer**](https://github.com/vikramma27/tenfold/releases/latest/download/tenfold.apk) · [All versions](https://github.com/vikramma27/tenfold/releases)

<p align="center"><img src="site/assets/shot-lesson.webp" width="200" alt="lesson"> <img src="site/assets/shot-forge.webp" width="200" alt="forge"> <img src="site/assets/shot-not-yet.webp" width="200" alt="not yet"> <img src="site/assets/shot-ten-of-ten.webp" width="200" alt="ten of ten"></p>

## What it does

- **It teaches by itself.** Open the app and the lesson is running: the word moves, a voice says it, then its meaning, its Tamil, a sentence, and the next word. Nothing has to be pressed; a touch makes it wait.
- **Every word opens in the same order:** the word, how it is said (written out and spoken), its meaning in English, its meaning in Tamil, and sentences from real life.
- **It knows what you know.** Twelve words measure your level. Every word is then *new to you*, *half known* or *known*, and you can move any of them. The ten of the day come from just beyond what you know. One you knew already does not count; another takes its place.
- **Words stay.** After a few scenes each new word is asked again, in six different ways, and later it returns just before you would forget it (FSRS).
- **It comes to you.** New words, several in one message when the day is short, short questions you answer right in the message, and a look back in the evening. After the first ten it offers to put a word on your home screen, another one every two hours. It learns which hours suit you and grows quiet when you do not answer.
- **Listen and speak.** People's recordings for more than half of the words to learn, a voice for all the others; natural Indian English and Tamil voices, as optional downloads that run on the phone. Say a word, and a teacher answers: how it was, which syllable to work on, how it sounds, and once more.
- **In the wild.** Mark a word in any app to look it up, or share a text to Tenfold and pick the words worth learning from it.
- **Private.** No account, no advertising, no counting. It works without internet.

## Install

Download the file on your phone, open it, and allow your browser to install apps when Android asks. The app finds and installs its own new versions; every file is checked against its sum and its signing key first.

## How it is built

| Folder | What is in it |
|---|---|
| `app` | The Android app: Kotlin and Compose, without a ready-made design kit |
| `core` | What needs no phone: memory, level, choice of the ten, comparison of sounds, times of messages |
| `voice` | The voices (ONNX Runtime 1.28) |
| `ear` | The pronunciation check: a small Rust bridge to Telegram's TinyASR |
| `dictionary` | Builds the dictionary from Open English WordNet, Wiktionary, Tatoeba and Wikimedia Commons, with Tamil from the Tamil Wiktionary and AI4Bharat's IndicTrans2 |
| `site` | The website |

Everything is built on GitHub Actions:

- **Dictionary** gathers the words, translates them on sixteen machines and stores the result as a release named `words-…`. The file `dictionary/release.txt` says which one the app carries.
- **Check** runs the core tests and walks through the app on virtual phones with Android 10, 14 and 16, with large letters, and replaces the app by newer versions of itself while all that can go wrong goes wrong.
- **Release build** starts when *Check* is green and `app/build.gradle.kts` names a version that is not published yet. It signs, checks, walks through the finished app, and publishes.

To publish a version: raise `val version` in `app/build.gradle.kts`, write `releases/<version>/notes.md` and `news.json`, and push.

To build it yourself: `bash tools/words.sh`, build the ear with `cargo ndk -t arm64-v8a -P 28 -o ../app/src/main/jniLibs build --release` in `ear`, then `gradle :app:assembleDebug`.

## Licences

The dictionary data is under CC BY-SA 4.0. All works Tenfold stands on are named in [NOTICES.md](NOTICES.md).

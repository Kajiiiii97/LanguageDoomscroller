# LangScroll

A doomscroll feed for learning Japanese and German. The top half of the screen plays a short clip from a
real YouTube video; the bottom half shows the subtitles as a live transcript that follows along.

## Features

- **Japanese and German**, switch with the button in the top left.
- **Categories** per language (daily life, food, travel, easy/learner content, comedy, news, games, culture), plus a Mix.
- **Subtitle modes**: target language only, dual (target + English), tap to reveal English, English only.
  Cycle them with the subtitle button or pick one in settings.
- **Clips**: long videos are cut to a random 30 s / 1 min / 2 min clip that loops, or play the full video.
- Tap a line to jump to it, replay the current line, 0.75x slow mode, tap the video to pause.
- Hold a line (or use the bookmark button) to save it. Saved phrases are under the bookmarks icon.
- No account, no API key, no paywall.

## How it works

- Videos are found by searching YouTube in the target language using
  [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) (the library behind NewPipe).
- Only videos with subtitles in the target language are kept. If a video has auto-generated subtitles in another
  language, it is skipped, because that means the audio isn't in your target language.
- English lines come from YouTube's own subtitle translation of the same track, so the timing lines up.
- Playback uses Media3/ExoPlayer with DASH manifests built from YouTube's streams.

## Building

```
./gradlew assembleRelease
# -> app/build/outputs/apk/release/app-release.apk
```

Every push also builds the APK in GitHub Actions (download it from the run's artifacts).

The release build is signed with the debug key so it installs directly. Enable
"install unknown apps" for your browser or file manager on the phone.

## Notes

YouTube changes things often. If videos stop loading, bumping the `NewPipeExtractor` version in
`app/build.gradle.kts` usually fixes it. If the feed is empty, the message at the bottom of the
feed shows why candidates were skipped (no subs, subs blocked, etc).

## Download

Latest APK: https://github.com/Kajiiiii97/LanguageDoomscroller/raw/claude/determined-curie-j4je35/apk/LangScroll.apk

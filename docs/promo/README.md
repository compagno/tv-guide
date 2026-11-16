# Nudge promo video

`Nudge-promo.mp4` is the 57 second portrait promo (1080x1920, voice-over, music, captions).

## What is in here
- `shots/` - full-resolution screenshots of the app taken on an emulator (the video is animated from these).
- `source/` - everything that builds the video:
  - `vo.txt` + `tts.ps1` - the voice-over lines and the Windows text-to-speech script (makes `vo0.wav` ... `vo6.wav`).
  - `music.py` - synthesises the background music (no licensed music is used).
  - `logo.py` / `logo.png` - the round app logo cut from the launcher icon.
  - `render2.py` - draws every frame (phones, cursor, pop-out cards, transitions) with Pillow.
  - `run.py` - builds the voice-over track, then pipes the frames and the audio into ffmpeg.

## How to rebuild
Needs Python 3 with Pillow, ffmpeg on the PATH and Windows (the voice and fonts are Windows ones).
Work in one folder: put the files from `source/` there, set `P` (that folder) and `SH` (the screenshots folder) at the top of `render2.py`, run `tts.ps1`, then `python run.py`.
The output is `Nudge-promo-v3.mp4` (rename as you like).

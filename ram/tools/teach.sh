#!/bin/sh
# Teaches Ram the owner's voice from one recording, for a build meant for that one person.
# usage: tools/teach.sh <recording, any format> <dir with hi/ and voice/resnet34.onnx>
# The recording: "Hey Ram" or "Ram", eight times or more, with a second of silence between.
# Result: app/src/main/assets/owner/voice, which git ignores. Never publish that file or an APK built with it.
set -e
cd "$(dirname "$0")/.."
wav=$(mktemp --suffix=.wav)
trap 'rm -f "$wav"' EXIT
ffmpeg -v error -y -i "$1" -ac 1 -ar 16000 -c:a pcm_s16le "$wav"
said() { grep -ho 'TEACH[^<]*\|AssertionError: [^&]*' core/build/test-results/test/*ListeningCheck.xml | head -2; }
gradle -q -PcoreOnly :core:test --rerun --tests '*ListeningCheck.learnsFromOneRecording' \
    -Pram.teach="$wav" -Pram.models="$(realpath "$2")" -Pram.voice="$PWD/app/src/main/assets/owner/voice" >/dev/null 2>&1 || { said; exit 1; }
said

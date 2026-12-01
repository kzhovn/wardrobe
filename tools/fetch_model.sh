#!/bin/bash
# Fetches MediaPipe's interactive segmenter (background removal, Erase) into the app's assets; ~30 MB, so not in git.
set -euo pipefail
cd "$(dirname "$0")/.."
out=app/src/main/assets/interactive_segmentation.task
[ -f "$out" ] && exit 0
mkdir -p "$(dirname "$out")"
curl -sSfL -o "$out" https://storage.googleapis.com/mediapipe-models/interactive_segmenter_v2/magic_touch/int8/latest/interactive_segmentation.task

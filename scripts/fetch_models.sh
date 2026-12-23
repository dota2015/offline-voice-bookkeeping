#!/usr/bin/env bash
# Fetch the exact on-device weights that get packaged into the APK.
# Weights are intentionally gitignored; run this script (or the Gradle task
# fetchBundledModels) before assembleDebug / assembleRelease.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ASR_DIR="$ROOT/app/src/main/assets/models/asr"
LLM_DIR="$ROOT/app/src/main/assets/models/llm"
CACHE_DIR="${MODEL_CACHE_DIR:-$ROOT/.model-cache}"

SENSEVOICE_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2"
SENSEVOICE_ARCHIVE="sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2"
QWEN_URL="https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf"
QWEN_FILE="qwen2.5-1.5b-instruct-q4_k_m.gguf"

mkdir -p "$ASR_DIR" "$LLM_DIR" "$CACHE_DIR"

download() {
  local url="$1"
  local dest="$2"
  if [[ -f "$dest" && -s "$dest" ]]; then
    echo "Already present: $dest"
    return
  fi
  echo "Downloading $url"
  curl -L --fail --retry 4 --retry-delay 4 --retry-all-errors -o "$dest.part" "$url"
  mv "$dest.part" "$dest"
}

need_asr=0
[[ -s "$ASR_DIR/model.int8.onnx" && -s "$ASR_DIR/tokens.txt" ]] || need_asr=1
if [[ "$need_asr" -eq 1 ]]; then
  download "$SENSEVOICE_URL" "$CACHE_DIR/$SENSEVOICE_ARCHIVE"
  tmp="$(mktemp -d)"
  tar -xjf "$CACHE_DIR/$SENSEVOICE_ARCHIVE" -C "$tmp"
  src="$(find "$tmp" -name 'model.int8.onnx' | head -n 1)"
  tok="$(find "$tmp" -name 'tokens.txt' | head -n 1)"
  if [[ -z "$src" || -z "$tok" ]]; then
    echo "SenseVoice archive did not contain model.int8.onnx and tokens.txt" >&2
    exit 1
  fi
  cp -f "$src" "$ASR_DIR/model.int8.onnx"
  cp -f "$tok" "$ASR_DIR/tokens.txt"
  rm -rf "$tmp"
fi

download "$QWEN_URL" "$LLM_DIR/$QWEN_FILE"

echo "Bundled model files:"
ls -lh "$ASR_DIR/model.int8.onnx" "$ASR_DIR/tokens.txt" "$LLM_DIR/$QWEN_FILE"

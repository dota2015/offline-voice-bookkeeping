#!/usr/bin/env bash
# Fetch on-device weights for an optional fully-offline APK bundle.
# Default app builds are slim and download models in-app from ModelScope.
# Weights are gitignored. Prefer ModelScope; fall back to Hugging Face / GitHub.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ASR_DIR="$ROOT/app/src/main/assets/models/asr"
LLM_DIR="$ROOT/app/src/main/assets/models/llm"
CACHE_DIR="${MODEL_CACHE_DIR:-$ROOT/.model-cache}"

SENSEVOICE_ONNX_SIZE="239233841"
SENSEVOICE_TOKENS_SIZE="315894"
SENSEVOICE_ONNX_SHA256="c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51"
SENSEVOICE_TOKENS_SHA256="f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc"

SENSEVOICE_ONNX_URLS=(
  "https://www.modelscope.cn/models/poloniumrock/SenseVoiceSmallOnnx/resolve/master/model.int8.onnx"
  "https://www.modelscope.cn/models/chriscrs/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17/resolve/master/model.int8.onnx"
  "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx"
)
SENSEVOICE_TOKENS_URLS=(
  "https://www.modelscope.cn/models/poloniumrock/SenseVoiceSmallOnnx/resolve/master/tokens.txt"
  "https://www.modelscope.cn/models/chriscrs/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17/resolve/master/tokens.txt"
  "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/tokens.txt"
)
SENSEVOICE_ARCHIVE_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2"
SENSEVOICE_ARCHIVE="sherpa-onnx-sense-voice-zh-en-ja-ko-yue-int8-2024-07-17.tar.bz2"

MINICPM_FILE="MiniCPM5-2B-Q4_K_M.gguf"
MINICPM_URLS=(
  "https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-GGUF/resolve/master/MiniCPM5-2B-Q4_K_M.gguf"
  "https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-gguf/resolve/master/MiniCPM5-2B-Q4_K_M.gguf"
  "https://huggingface.co/openbmb/MiniCPM5-2B-GGUF/resolve/main/MiniCPM5-2B-Q4_K_M.gguf"
)
MINICPM_SHA256="ec2d5801640099e97d8d7e8003ad4d81f336e757811f03a26173dddf386602fd"
MINICPM_SIZE="1561318368"

mkdir -p "$ASR_DIR" "$LLM_DIR" "$CACHE_DIR"

file_size() {
  wc -c < "$1" | tr -d ' '
}

file_sha() {
  sha256sum "$1" | awk '{print $1}'
}

matches() {
  local dest="$1" expected_size="$2" expected_sha="$3"
  [[ -f "$dest" && -s "$dest" ]] || return 1
  [[ "$(file_size "$dest")" == "$expected_size" ]] || return 1
  [[ "$(file_sha "$dest")" == "$expected_sha" ]] || return 1
}

download_one() {
  local url="$1"
  local dest="$2"
  echo "Downloading $url"
  curl -L --fail --retry 4 --retry-delay 4 --retry-all-errors \
    -A "YimiLedger/1.0" -C - -o "$dest.part" "$url"
  mv "$dest.part" "$dest"
}

download_with_fallback() {
  local dest="$1" expected_size="$2" expected_sha="$3"
  shift 3
  local urls=("$@")
  if matches "$dest" "$expected_size" "$expected_sha"; then
    echo "Already present: $dest"
    return
  fi
  rm -f "$dest"
  local url
  for url in "${urls[@]}"; do
    if download_one "$url" "$dest" && matches "$dest" "$expected_size" "$expected_sha"; then
      echo "Verified $dest"
      return
    fi
    echo "Source failed or checksum mismatch: $url" >&2
    rm -f "$dest" "$dest.part"
  done
  return 1
}

need_asr=0
matches "$ASR_DIR/model.int8.onnx" "$SENSEVOICE_ONNX_SIZE" "$SENSEVOICE_ONNX_SHA256" || need_asr=1
matches "$ASR_DIR/tokens.txt" "$SENSEVOICE_TOKENS_SIZE" "$SENSEVOICE_TOKENS_SHA256" || need_asr=1

if [[ "$need_asr" -eq 1 ]]; then
  if ! download_with_fallback "$ASR_DIR/model.int8.onnx" "$SENSEVOICE_ONNX_SIZE" "$SENSEVOICE_ONNX_SHA256" "${SENSEVOICE_ONNX_URLS[@]}"; then
    echo "Direct SenseVoice files unavailable, falling back to GitHub archive"
    download_one "$SENSEVOICE_ARCHIVE_URL" "$CACHE_DIR/$SENSEVOICE_ARCHIVE"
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
  else
    download_with_fallback "$ASR_DIR/tokens.txt" "$SENSEVOICE_TOKENS_SIZE" "$SENSEVOICE_TOKENS_SHA256" "${SENSEVOICE_TOKENS_URLS[@]}"
  fi
fi

if ! matches "$ASR_DIR/model.int8.onnx" "$SENSEVOICE_ONNX_SIZE" "$SENSEVOICE_ONNX_SHA256"; then
  echo "SenseVoice model.int8.onnx checksum mismatch" >&2
  exit 1
fi
if ! matches "$ASR_DIR/tokens.txt" "$SENSEVOICE_TOKENS_SIZE" "$SENSEVOICE_TOKENS_SHA256"; then
  echo "SenseVoice tokens.txt checksum mismatch" >&2
  exit 1
fi

rm -f "$LLM_DIR"/qwen2.5-*.gguf "$LLM_DIR"/qwen3-*.gguf

download_with_fallback "$LLM_DIR/$MINICPM_FILE" "$MINICPM_SIZE" "$MINICPM_SHA256" "${MINICPM_URLS[@]}"

echo "Bundled model files:"
ls -lh "$ASR_DIR/model.int8.onnx" "$ASR_DIR/tokens.txt" "$LLM_DIR/$MINICPM_FILE"
echo "MiniCPM5-2B SHA-256: $(file_sha "$LLM_DIR/$MINICPM_FILE")"
echo "SenseVoice ONNX SHA-256: $(file_sha "$ASR_DIR/model.int8.onnx")"

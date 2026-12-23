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

# Official OpenBMB MiniCPM5-2B Q4_K_M (Apache 2.0, LlamaForCausalLM).
MINICPM_FILE="MiniCPM5-2B-Q4_K_M.gguf"
MINICPM_URL="https://huggingface.co/openbmb/MiniCPM5-2B-GGUF/resolve/main/MiniCPM5-2B-Q4_K_M.gguf"
MINICPM_SHA256="ec2d5801640099e97d8d7e8003ad4d81f336e757811f03a26173dddf386602fd"
MINICPM_SIZE="1561318368"
# Mainland China mirror: https://www.modelscope.cn/models/OpenBMB/MiniCPM5-2B-GGUF

mkdir -p "$ASR_DIR" "$LLM_DIR" "$CACHE_DIR"

download() {
  local url="$1"
  local dest="$2"
  local expected_size="${3:-}"
  if [[ -f "$dest" && -s "$dest" ]]; then
    if [[ -z "$expected_size" || "$(wc -c < "$dest" | tr -d ' ')" == "$expected_size" ]]; then
      echo "Already present: $dest"
      return
    fi
    echo "Size mismatch for $dest, re-downloading"
    rm -f "$dest"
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

# Drop the previous bundled Qwen weight so only MiniCPM5-2B remains.
rm -f "$LLM_DIR"/qwen2.5-*.gguf "$LLM_DIR"/qwen3-*.gguf

download "$MINICPM_URL" "$LLM_DIR/$MINICPM_FILE" "$MINICPM_SIZE"

actual_size="$(wc -c < "$LLM_DIR/$MINICPM_FILE" | tr -d ' ')"
if [[ "$actual_size" != "$MINICPM_SIZE" ]]; then
  echo "Unexpected MiniCPM5-2B size: $actual_size (expected $MINICPM_SIZE)" >&2
  exit 1
fi
actual_sha="$(sha256sum "$LLM_DIR/$MINICPM_FILE" | awk '{print $1}')"
if [[ "$actual_sha" != "$MINICPM_SHA256" ]]; then
  echo "Unexpected MiniCPM5-2B SHA-256: $actual_sha" >&2
  echo "Expected: $MINICPM_SHA256" >&2
  exit 1
fi

echo "Bundled model files:"
ls -lh "$ASR_DIR/model.int8.onnx" "$ASR_DIR/tokens.txt" "$LLM_DIR/$MINICPM_FILE"
echo "MiniCPM5-2B SHA-256: $actual_sha"

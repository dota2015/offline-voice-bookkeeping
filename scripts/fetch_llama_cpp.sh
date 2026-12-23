#!/usr/bin/env bash
# Fetch the pinned llama.cpp tree used by the Android JNI build.
# MiniCPM5-2B GGUF needs tokenizer.ggml.pre=minicpm5, which landed in llama.cpp b9354.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="${ROOT}/app/src/main/cpp/llama.cpp"
TAG="v1.2.0"
COMMIT="7b923e60af99239b876f33c192b736623ab573cf"
REPO="https://github.com/ggml-org/llama.cpp.git"

if [[ -f "${DEST}/CMakeLists.txt" && -f "${DEST}/src/llama-vocab.cpp" ]]; then
  if grep -q 'tokenizer_pre == "minicpm5"' "${DEST}/src/llama-vocab.cpp"; then
    echo "llama.cpp already present at ${DEST}"
    exit 0
  fi
  echo "Existing llama.cpp is missing MiniCPM5 tokenizer support; replacing it."
  rm -rf "${DEST}"
fi

TMP="$(mktemp -d)"
cleanup() { rm -rf "${TMP}"; }
trap cleanup EXIT

echo "Cloning llama.cpp ${TAG} (${COMMIT})"
git clone --depth 1 --branch "${TAG}" "${REPO}" "${TMP}/llama.cpp"
ACTUAL="$(git -C "${TMP}/llama.cpp" rev-parse HEAD)"
if [[ "${ACTUAL}" != "${COMMIT}" ]]; then
  echo "Unexpected llama.cpp commit: ${ACTUAL} (expected ${COMMIT})" >&2
  exit 1
fi
if ! grep -q 'tokenizer_pre == "minicpm5"' "${TMP}/llama.cpp/src/llama-vocab.cpp"; then
  echo "Cloned llama.cpp does not support the MiniCPM5 pre-tokenizer" >&2
  exit 1
fi

rm -rf "${DEST}"
mkdir -p "$(dirname "${DEST}")"
mv "${TMP}/llama.cpp" "${DEST}"
# Keep the Android tree free of the nested git metadata.
rm -rf "${DEST}/.git"
echo "llama.cpp ${TAG} ready at ${DEST}"

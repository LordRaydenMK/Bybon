#!/usr/bin/env bash
set -euo pipefail

# Same standalone binary the firebase.tools installer downloads, saved under
# $HOME so actions/cache can reuse the binary and its extracted runtime.
FIREBASE_VERSION="${FIREBASE_VERSION:?FIREBASE_VERSION is required}"
INSTALL_DIR="${HOME}/.firebase/bin"
bin="${INSTALL_DIR}/firebase"
mkdir -p "${INSTALL_DIR}"

if [[ -x "${bin}" ]]; then
  installed="$("${bin}" --version 2>/dev/null || true)"
  if [[ "${installed}" == "${FIREBASE_VERSION}" ]]; then
    echo "Firebase CLI ${FIREBASE_VERSION} already installed at ${bin}"
    exit 0
  fi
fi

uname_s="$(uname -s | tr '[:upper:]' '[:lower:]')"
case "${uname_s}" in
  linux*) machine=linux ;;
  darwin*) machine=macos ;;
  *)
    echo "Unsupported operating system: ${uname_s}" >&2
    exit 1
    ;;
esac

url="https://firebase.tools/bin/${machine}/v${FIREBASE_VERSION}"
echo "Downloading Firebase CLI ${FIREBASE_VERSION} from ${url}"
tmp="${bin}.tmp"
curl -fsSL -o "${tmp}" "${url}"
chmod +x "${tmp}"
mv "${tmp}" "${bin}"

# First run extracts the CLI runtime into ~/.cache/firebase.
"${bin}" --version

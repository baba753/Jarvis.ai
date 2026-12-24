#!/usr/bin/env sh
set -e
GRADLE_VERSION="8.7"
GRADLE_DIST_URL="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"

if command -v gradle >/dev/null 2>&1; then
  exec gradle "$@"
fi

CACHE_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/dists/gradle-${GRADLE_VERSION}-bin"
DIST_ZIP="$CACHE_DIR/gradle-${GRADLE_VERSION}-bin.zip"
DIST_DIR="$CACHE_DIR/gradle-${GRADLE_VERSION}"

if [ ! -x "$DIST_DIR/bin/gradle" ]; then
  mkdir -p "$CACHE_DIR"
  echo "Downloading Gradle ${GRADLE_VERSION}..."
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$GRADLE_DIST_URL" -o "$DIST_ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -qO "$DIST_ZIP" "$GRADLE_DIST_URL"
  else
    echo "ERROR: Neither curl nor wget is available." >&2
    exit 1
  fi
  unzip -qo "$DIST_ZIP" -d "$CACHE_DIR"
  chmod +x "$DIST_DIR/bin/gradle"
fi

exec "$DIST_DIR/bin/gradle" "$@"

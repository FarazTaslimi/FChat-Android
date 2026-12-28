#!/usr/bin/env sh
# Lightweight bootstrap wrapper: downloads the pinned Gradle distribution on first use.
set -eu
GRADLE_VERSION="8.12"
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
INSTALL_DIR="$GRADLE_USER_HOME/wrapper/dists/fchat-gradle-$GRADLE_VERSION/gradle-$GRADLE_VERSION"
GRADLE_BIN="$INSTALL_DIR/bin/gradle"
if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$(dirname "$INSTALL_DIR")"
  ZIP_PATH="$(dirname "$INSTALL_DIR")/gradle-$GRADLE_VERSION-bin.zip"
  if command -v curl >/dev/null 2>&1; then
    curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP_PATH"
  elif command -v wget >/dev/null 2>&1; then
    wget "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -O "$ZIP_PATH"
  else
    echo "FChaT build: install curl or wget to download Gradle $GRADLE_VERSION." >&2
    exit 1
  fi
  unzip -q -o "$ZIP_PATH" -d "$(dirname "$INSTALL_DIR")"
  rm -f "$ZIP_PATH"
fi
exec "$GRADLE_BIN" "$@"

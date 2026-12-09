#!/usr/bin/env bash
set -euo pipefail

if [[ "$(uname -s)" != "Darwin" ]]; then
  echo "This script creates a macOS .app and must be run on macOS." >&2
  exit 1
fi

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

mvn -Djavax.net.ssl.trustStoreType=JKS clean package

INPUT_DIR="$ROOT_DIR/target/jpackage-input"
LIB_DIR="$INPUT_DIR/lib"
mvn -Djavax.net.ssl.trustStoreType=JKS -q \
  -DincludeScope=runtime \
  -DoutputDirectory="$LIB_DIR" \
  org.apache.maven.plugins:maven-dependency-plugin:3.6.1:copy-dependencies
cp "$ROOT_DIR/target/sobeseda.jar" "$INPUT_DIR/sobeseda.jar"

jpackage \
  --type app-image \
  --name Sobeseda \
  --app-version 1.0.0 \
  --input "$INPUT_DIR" \
  --main-jar sobeseda.jar \
  --main-class com.sobeseda.App \
  --icon "$ROOT_DIR/src/main/resources/icons/sobeseda.icns" \
  --dest "$ROOT_DIR/target/dist"

echo "Created $ROOT_DIR/target/dist/Sobeseda.app"

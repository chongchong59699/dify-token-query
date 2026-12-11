#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

JAR_FILE=""
if [[ -f "dify-token-query-tool.jar" ]]; then
  JAR_FILE="dify-token-query-tool.jar"
elif [[ -f "target/dify-token-query-tool.jar" ]]; then
  JAR_FILE="target/dify-token-query-tool.jar"
else
  echo "[ERROR] dify-token-query-tool.jar not found. Please run: mvn clean package"
  exit 1
fi

JAVA_CMD="java"
if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]]; then
  JAVA_CMD="$JAVA_HOME/bin/java"
fi

if ! command -v "$JAVA_CMD" >/dev/null 2>&1 && [[ ! -x "$JAVA_CMD" ]]; then
  echo "[ERROR] Java runtime not found. Please install JDK/JRE 8+ and ensure java is in PATH."
  exit 1
fi

exec "$JAVA_CMD" -Dfile.encoding=UTF-8 -Dawt.useSystemAAFontSettings=lcd -Dswing.aatext=true -jar "$JAR_FILE" "$@"

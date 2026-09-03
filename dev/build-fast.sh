#!/bin/bash
# Fast incremental build with mvnd (parallel, Git Bash friendly)
# Builds flowengine-server and its dependency closure
# Usage: bash build-fast.sh [extra maven args]
# Requires: JDK 25, JAVA_HOME set
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MVND_HOME="$SCRIPT_DIR/maven-mvnd-1.0.6-windows-amd64"
cd "$SCRIPT_DIR/.."
"$MVND_HOME/bin/mvnd.cmd" -T 1C -pl flowengine-server -am install -DskipTests "$@"

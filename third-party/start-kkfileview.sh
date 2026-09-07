#!/bin/bash
# Start kkFileView service
# Development date: 2026-09-07
# Author: chenweihua

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"
echo "Current directory: $PWD"
echo "Starting kkFileView service..."

# Check if jar exists
if [ ! -f "kkFileView-5.0.2.jar" ]; then
    echo "ERROR: kkFileView-5.0.2.jar not found"
    echo "Please build kkFileView first: cd ../kkfileview/server && mvn -q -DskipTests package"
    echo "Then copy kkfileview/server/target/kkFileView-5.0.2.jar to third-party/"
    exit 1
fi

# Check if port 8012 is already in use
if netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "WARNING: Port 8012 is already in use, kkFileView may be running"
    echo "To restart, please run stop-kkfileview.sh first"
    exit 1
fi

# Start kkFileView
echo "Starting: java -jar kkFileView-5.0.2.jar"
nohup java -jar "$SCRIPT_DIR/kkFileView-5.0.2.jar" > "$SCRIPT_DIR/kkfileview.log" 2>&1 &
echo "kkFileView service startup command executed"

# Wait and check if service started successfully
echo "Waiting for kkFileView service to start..."
sleep 10

# Check if port 8012 is listening
if netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "kkFileView service started successfully, port 8012 is listening"
else
    echo "WARNING: kkFileView service may have failed to start, please check logs: $SCRIPT_DIR/kkfileview.log"
fi

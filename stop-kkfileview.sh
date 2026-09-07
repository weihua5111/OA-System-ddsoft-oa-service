#!/bin/bash
# Stop kkFileView service
# Development date: 2026-09-07
# Author: chenweihua

echo "Stopping kkFileView service..."

# Check if port 8012 is in use
if ! netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "Port 8012 is not in use, kkFileView may not be running"
    exit 0
fi

# Find process ID using port 8012
PID=$(netstat -tuln 2>/dev/null | grep ":8012 " | awk '{print $7}' | cut -d'/' -f1)

if [ -n "$PID" ]; then
    echo "Found process using port 8012: $PID"
    kill -9 $PID
    if [ $? -eq 0 ]; then
        echo "kkFileView service stopped (PID: $PID)"
    else
        echo "ERROR: Cannot terminate process $PID"
    fi
else
    echo "No process found using port 8012"
fi

# Check if port is released
sleep 2
if ! netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "Port 8012 has been released"
else
    echo "WARNING: Port 8012 may still be in use"
fi

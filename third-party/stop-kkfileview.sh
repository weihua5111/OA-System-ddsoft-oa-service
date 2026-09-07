#!/bin/bash
# 停止kkFileView服务
# 开发时间：2026-09-07
# 作者：chenweihua

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "当前目录: $SCRIPT_DIR"
echo "正在停止kkFileView服务..."

# 检查官方发行包是否存在
if [ -f "$SCRIPT_DIR/kkfileview-release/bin/stop.sh" ]; then
    echo "使用官方停止脚本..."
    cd "$SCRIPT_DIR/kkfileview-release/bin"
    ./stop.sh
    cd "$SCRIPT_DIR"
else
    echo "未找到官方停止脚本，使用端口检查方式停止"
fi

# 检查8012端口是否被占用
if ! netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "8012端口未被占用，kkFileView可能未运行"
    exit 0
fi

# 查找占用8012端口的进程ID
PID=$(netstat -tuln 2>/dev/null | grep ":8012 " | awk '{print $7}' | cut -d'/' -f1)

if [ -n "$PID" ]; then
    echo "找到占用8012端口的进程ID: $PID"
    kill -9 $PID
    if [ $? -eq 0 ]; then
        echo "kkFileView服务已停止 (PID: $PID)"
    else
        echo "错误: 无法终止进程 $PID"
    fi
else
    echo "未找到占用8012端口的进程"
fi

# 再次检查端口是否已释放
sleep 2
if ! netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "端口8012已释放"
else
    echo "警告: 端口8012可能仍未释放"
fi

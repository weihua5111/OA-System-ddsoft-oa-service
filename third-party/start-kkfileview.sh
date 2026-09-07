#!/bin/bash
# 启动kkFileView服务
# 开发时间：2026-09-07
# 作者：chenweihua

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "当前目录: $SCRIPT_DIR"
echo "正在启动kkFileView服务..."

# 检查官方发行包是否存在
if [ ! -f "$SCRIPT_DIR/kkfileview-release/bin/startup.sh" ]; then
    echo "错误: third-party/kkfileview-release/bin/startup.sh 不存在"
    echo "请从 https://gitee.com/kekingcn/file-online-preview/releases 下载官方发行包"
    echo "解压到 third-party/kkfileview-release 目录"
    exit 1
fi

# 检查8012端口是否已被占用
if netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "警告: 8012端口已被占用，kkFileView可能已在运行"
    echo "如需重启，请先运行 stop-kkfileview.sh"
    exit 1
fi

# 启动kkFileView（使用官方启动脚本）
echo "启动kkFileView..."
cd "$SCRIPT_DIR/kkfileview-release/bin"
nohup ./startup.sh > "$SCRIPT_DIR/kkfileview.log" 2>&1 &
cd "$SCRIPT_DIR"

echo "kkFileView服务启动命令已执行"

# 等待并检查服务是否启动成功
echo "等待kkFileView服务启动..."
sleep 10

# 检查8012端口是否已启动
if netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "kkFileView服务启动成功，端口8012已监听"
else
    echo "警告: kkFileView服务可能启动失败，请检查日志: $SCRIPT_DIR/kkfileview.log"
fi

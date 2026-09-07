#!/bin/bash
# 启动kkFileView服务
# 开发时间：2026-09-07
# 作者：chenweihua

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "当前目录: $SCRIPT_DIR"
echo "正在启动kkFileView服务..."

# 检查jar包是否存在
if [ ! -f "$SCRIPT_DIR/lib/kkFileView-5.0.2.jar" ]; then
    echo "错误: lib/kkFileView-5.0.2.jar 不存在"
    echo "请先编译kkFileView: cd ../kkfileview && mvn -q -pl server -DskipTests package"
    echo "然后将kkfileview/server/target/kkFileView-5.0.2.jar 复制到 third-party/lib/ 目录"
    exit 1
fi

# 检查8012端口是否已被占用
if netstat -tuln 2>/dev/null | grep -q ":8012 "; then
    echo "警告: 8012端口已被占用，kkFileView可能已在运行"
    echo "如需重启，请先运行 stop-kkfileview.sh"
    exit 1
fi

# 启动kkFileView
echo "启动命令: java -jar lib/kkFileView-5.0.2.jar"
nohup java -jar "$SCRIPT_DIR/lib/kkFileView-5.0.2.jar" > "$SCRIPT_DIR/kkfileview.log" 2>&1 &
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

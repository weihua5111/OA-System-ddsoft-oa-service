#!/bin/bash
# 停止kkFileView服务
# 开发时间：2026-09-07
# 作者：chenweihua

cd "$(dirname "$0")"
echo "正在停止kkFileView服务..."
pkill -f "mvn spring-boot:run"
if [ $? -eq 0 ]; then
    echo "kkFileView服务已停止"
else
    echo "未找到kkFileView进程"
fi

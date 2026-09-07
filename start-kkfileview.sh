#!/bin/bash
# 启动kkFileView服务
# 开发时间：2026-09-07
# 作者：chenweihua

cd "$(dirname "$0")"
echo "正在启动kkFileView服务..."
cd kkfileview
nohup mvn spring-boot:run -pl server > ../kkfileview.log 2>&1 &
echo "kkFileView服务启动命令已执行"

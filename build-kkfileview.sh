#!/bin/bash
# 构建kkFileView并复制到third-party/lib目录
# 开发时间：2026-09-07
# 作者：chenweihua

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
echo "当前目录: $SCRIPT_DIR"
echo "开始构建kkFileView..."

# 进入kkfileview目录
cd "$SCRIPT_DIR/kkfileview"

# 执行Maven打包
echo "执行Maven打包命令..."
mvn -q -pl server -DskipTests package

if [ $? -ne 0 ]; then
    echo "错误: Maven打包失败"
    exit 1
fi

# 检查jar包是否生成
if [ ! -f "server/target/kkFileView-5.0.2.jar" ]; then
    echo "错误: jar包未生成"
    exit 1
fi

# 创建third-party/lib目录
cd "$SCRIPT_DIR"
if [ ! -d "third-party" ]; then
    mkdir third-party
fi
if [ ! -d "third-party/lib" ]; then
    mkdir third-party/lib
fi

# 复制jar包到third-party/lib目录
echo "复制jar包到third-party/lib目录..."
cp -f "kkfileview/server/target/kkFileView-5.0.2.jar" "third-party/lib/kkFileView-5.0.2.jar"

if [ $? -eq 0 ]; then
    echo "构建成功: third-party/lib/kkFileView-5.0.2.jar"
else
    echo "错误: 复制jar包失败"
    exit 1
fi

echo "完成"

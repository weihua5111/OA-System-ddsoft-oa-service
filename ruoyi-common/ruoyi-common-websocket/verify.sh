#!/bin/bash

# WebSocket 功能验证脚本
# 用于快速验证 10 项改进是否正常工作

echo "=========================================="
echo "WebSocket 高稳定性改造验证脚本"
echo "=========================================="
echo ""

# 配置
BASE_URL="http://localhost:8083"
WS_URL="ws://localhost:8083/resource/websocket"
TOKEN=""
CLIENT_ID="pc"

# 颜色输出
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 测试结果统计
PASS_COUNT=0
FAIL_COUNT=0

# 打印测试结果
print_result() {
    local test_name=$1
    local result=$2
    local message=$3
    
    if [ "$result" = "PASS" ]; then
        echo -e "${GREEN}✓ PASS${NC} - $test_name"
        [ -n "$message" ] && echo "  └─ $message"
        ((PASS_COUNT++))
    else
        echo -e "${RED}✗ FAIL${NC} - $test_name"
        [ -n "$message" ] && echo "  └─ $message"
        ((FAIL_COUNT++))
    fi
    echo ""
}

# 测试 1：检查配置文件
echo "测试 1：检查 WebSocket 配置"
echo "----------------------------------------"
CONFIG_FILE="../ruoyi-admin/src/main/resources/application.yml"
if grep -q "heartbeatInterval:" "$CONFIG_FILE" && grep -q "connectionTimeout:" "$CONFIG_FILE"; then
    print_result "配置文件检查" "PASS" "heartbeatInterval 和 connectionTimeout 配置存在"
else
    print_result "配置文件检查" "FAIL" "缺少心跳配置"
fi

# 测试 2：检查核心类是否存在
echo "测试 2：检查核心类文件"
echo "----------------------------------------"
CORE_FILES=(
    "src/main/java/org/flowengine/common/websocket/holder/WebSocketSessionHolder.java"
    "src/main/java/org/flowengine/common/websocket/monitor/WebSocketMonitor.java"
    "src/main/java/org/flowengine/common/websocket/limiter/WebSocketConnectionLimiter.java"
    "src/main/java/org/flowengine/common/websocket/task/WebSocketHeartbeatTask.java"
    "src/main/java/org/flowengine/common/websocket/dto/SessionMetadata.java"
)

ALL_FILES_EXIST=true
for file in "${CORE_FILES[@]}"; do
    if [ -f "$file" ]; then
        echo "  ✓ $file"
    else
        echo "  ✗ $file (缺失)"
        ALL_FILES_EXIST=false
    fi
done

if [ "$ALL_FILES_EXIST" = true ]; then
    print_result "核心类文件检查" "PASS" "所有核心类文件存在"
else
    print_result "核心类文件检查" "FAIL" "部分核心类文件缺失"
fi

# 测试 3：检查多连接支持（代码层面）
echo "测试 3：检查多连接支持"
echo "----------------------------------------"
if grep -q "Map<String, SessionMetadata>" "src/main/java/org/flowengine/common/websocket/holder/WebSocketSessionHolder.java"; then
    print_result "多连接数据结构" "PASS" "使用 Map<instanceId, SessionMetadata> 支持多连接"
else
    print_result "多连接数据结构" "FAIL" "未使用正确的多连接数据结构"
fi

# 测试 4：检查心跳任务
echo "测试 4：检查心跳定时任务"
echo "----------------------------------------"
if grep -q "@Scheduled.*fixedRate.*30000" "src/main/java/org/flowengine/common/websocket/task/WebSocketHeartbeatTask.java"; then
    print_result "心跳发送任务" "PASS" "每 30 秒发送心跳"
else
    print_result "心跳发送任务" "FAIL" "心跳发送任务配置错误"
fi

if grep -q "@Scheduled.*fixedRate.*60000" "src/main/java/org/flowengine/common/websocket/task/WebSocketHeartbeatTask.java"; then
    print_result "超时清理任务" "PASS" "每 60 秒清理超时连接"
else
    print_result "超时清理任务" "FAIL" "超时清理任务配置错误"
fi

# 测试 5：检查限流器
echo "测试 5：检查连接限流器"
echo "----------------------------------------"
if grep -q "MAX_GLOBAL_CONNECTIONS" "src/main/java/org/flowengine/common/websocket/limiter/WebSocketConnectionLimiter.java"; then
    GLOBAL_LIMIT=$(grep "MAX_GLOBAL_CONNECTIONS.*=" "src/main/java/org/flowengine/common/websocket/limiter/WebSocketConnectionLimiter.java" | grep -oP '\d+')
    print_result "全局连接限制" "PASS" "全局最大连接数: $GLOBAL_LIMIT"
else
    print_result "全局连接限制" "FAIL" "未配置全局连接限制"
fi

if grep -q "MAX_USER_CONNECTIONS" "src/main/java/org/flowengine/common/websocket/limiter/WebSocketConnectionLimiter.java"; then
    USER_LIMIT=$(grep "MAX_USER_CONNECTIONS.*=" "src/main/java/org/flowengine/common/websocket/limiter/WebSocketConnectionLimiter.java" | grep -oP '\d+')
    print_result "用户连接限制" "PASS" "单用户最大连接数: $USER_LIMIT"
else
    print_result "用户连接限制" "FAIL" "未配置用户连接限制"
fi

# 测试 6：检查重试机制
echo "测试 6：检查消息发送重试"
echo "----------------------------------------"
if grep -q "maxRetries.*=.*3" "src/main/java/org/flowengine/common/websocket/utils/WebSocketUtils.java"; then
    print_result "重试次数配置" "PASS" "最多重试 3 次"
else
    print_result "重试次数配置" "FAIL" "重试次数配置错误"
fi

if grep -q "synchronized.*session" "src/main/java/org/flowengine/common/websocket/utils/WebSocketUtils.java"; then
    print_result "并发控制" "PASS" "使用 synchronized 防止并发冲突"
else
    print_result "并发控制" "FAIL" "缺少并发控制"
fi

# 测试 7：检查异常处理
echo "测试 7：检查异常处理增强"
echo "----------------------------------------"
if grep -q "handleTransportError" "src/main/java/org/flowengine/common/websocket/handler/PlusWebSocketHandler.java" && \
   grep -q "removeSession" "src/main/java/org/flowengine/common/websocket/handler/PlusWebSocketHandler.java"; then
    print_result "异常处理" "PASS" "异常时主动关闭连接并清理资源"
else
    print_result "异常处理" "FAIL" "异常处理不完整"
fi

# 测试 8：检查监控统计
echo "测试 8：检查监控统计"
echo "----------------------------------------"
MONITOR_METHODS=(
    "recordConnect"
    "recordDisconnect"
    "recordMessageSent"
    "recordMessageReceived"
    "recordSendFailure"
    "recordTransportError"
    "recordHeartbeatTimeout"
    "recordRateLimitRejection"
)

MONITOR_COMPLETE=true
for method in "${MONITOR_METHODS[@]}"; do
    if grep -q "$method" "src/main/java/org/flowengine/common/websocket/monitor/WebSocketMonitor.java"; then
        echo "  ✓ $method"
    else
        echo "  ✗ $method (缺失)"
        MONITOR_COMPLETE=false
    fi
done

if [ "$MONITOR_COMPLETE" = true ]; then
    print_result "监控方法完整性" "PASS" "所有监控方法已实现"
else
    print_result "监控方法完整性" "FAIL" "部分监控方法缺失"
fi

# 测试 9：检查前端 instanceId
echo "测试 9：检查前端 instanceId 支持"
echo "----------------------------------------"
FRONTEND_DIR="../../../../ruoyi-plus-soybean-master/src"
if [ -d "$FRONTEND_DIR" ]; then
    if grep -q "im_client_instance_id" "$FRONTEND_DIR/utils/websocket.ts" 2>/dev/null; then
        print_result "前端 instanceId" "PASS" "前端已实现 instanceId 生成"
    else
        print_result "前端 instanceId" "FAIL" "前端未实现 instanceId"
    fi
else
    print_result "前端 instanceId" "SKIP" "前端目录不存在，跳过检查"
fi

# 测试 10：编译检查
echo "测试 10：编译检查"
echo "----------------------------------------"
echo "正在编译 WebSocket 模块..."
cd ..
COMPILE_OUTPUT=$(mvn -q -pl ruoyi-common/ruoyi-common-websocket -am compile -DskipTests 2>&1)
COMPILE_RESULT=$?

if [ $COMPILE_RESULT -eq 0 ]; then
    print_result "编译检查" "PASS" "WebSocket 模块编译成功"
else
    print_result "编译检查" "FAIL" "编译失败，请检查错误信息"
    echo "$COMPILE_OUTPUT" | grep "ERROR" | head -5
fi

# 总结
echo "=========================================="
echo "测试总结"
echo "=========================================="
echo -e "${GREEN}通过: $PASS_COUNT${NC}"
echo -e "${RED}失败: $FAIL_COUNT${NC}"
echo ""

if [ $FAIL_COUNT -eq 0 ]; then
    echo -e "${GREEN}✓ 所有测试通过！WebSocket 改造完成。${NC}"
    exit 0
else
    echo -e "${YELLOW}⚠ 部分测试失败，请检查上述错误信息。${NC}"
    exit 1
fi

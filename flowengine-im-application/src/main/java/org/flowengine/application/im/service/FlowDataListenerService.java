package org.flowengine.application.im.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.config.ImMultiTerminalService;
import org.flowengine.infrastructure.im.config.ImTransportService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 20260401-陈伟华-新增：流程数据监听服务
 * 接收工作流模块的数据变更消息，实现流程数据的IM监控通知
 *
 * @author ChenWeihua
 */
@Service
public class FlowDataListenerService {

    private static final Logger log = LoggerFactory.getLogger(FlowDataListenerService.class);

    private final ImSseService sseService;
    private final ImMultiTerminalService multiTerminalService;
    private final ImTransportService transportService;

    public FlowDataListenerService(
            ImSseService sseService,
            ImMultiTerminalService multiTerminalService,
            ImTransportService transportService) {
        this.sseService = sseService;
        this.multiTerminalService = multiTerminalService;
        this.transportService = transportService;
    }

    // ==================== 消息类型常量 ====================

    public static final String MSG_TYPE_TODO_COUNT = "todoCountChange";
    public static final String MSG_TYPE_DONE_COUNT = "doneCountChange";
    public static final String MSG_TYPE_FLOW_COUNT = "flowCountChange";
    public static final String MSG_TYPE_FLOW_URGE = "flowUrge";
    public static final String MSG_TYPE_FLOW_COMPLETE = "flowComplete";
    public static final String MSG_TYPE_FLOW_REJECT = "flowReject";
    public static final String MSG_TYPE_FLOW_DELEGATE = "flowDelegate";
    public static final String MSG_TYPE_NEW_FLOW = "newFlow";
    public static final String MSG_TYPE_CC = "ccNotify";
    public static final String MSG_TYPE_DRAFT = "draftChange";

    // ==================== 监听器类型枚举 ====================

    public enum ListenType {
        UNREAD_TOTAL(0, MSG_TYPE_TODO_COUNT, "待办总数变更"),
        DOING_INST_NUM(1, MSG_TYPE_DONE_COUNT, "在办实例数变更"),
        ARTICLE_LIST(4, MSG_TYPE_FLOW_COUNT, "文章列表变更"),
        TOTAL_TASKS(3, MSG_TYPE_TODO_COUNT, "任务总数变更");

        private final int code;
        private final String msgType;
        private final String description;

        ListenType(int code, String msgType, String description) {
            this.code = code;
            this.msgType = msgType;
            this.description = description;
        }

        public int getCode() { return code; }
        public String getMsgType() { return msgType; }
        public String getDescription() { return description; }

        public static ListenType getByCode(int code) {
            for (ListenType type : values()) {
                if (type.code == code) {
                    return type;
                }
            }
            return null;
        }
    }

    // ==================== 消息处理 ====================

    public boolean handleFlowDataChange(int code, String userId, Map<String, Object> data) {
        ListenType listenType = ListenType.getByCode(code);

        Map<String, Object> message = new HashMap<>();
        message.put("type", listenType != null ? listenType.getMsgType() : MSG_TYPE_TODO_COUNT);
        message.put("code", code);
        message.put("timestamp", System.currentTimeMillis());
        if (data != null) {
            message.putAll(data);
        }

        log.info("[Flow-Listener] 处理流程数据变更，code={}, userId={}, type={}",
            code, userId, listenType != null ? listenType.getDescription() : "未知");

        if (userId != null && !userId.isEmpty()) {
            pushToUser(userId, message);
        } else {
            pushToAll(message);
        }

        return true;
    }

    public void pushTodoCountChange(String userId, int count) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", MSG_TYPE_TODO_COUNT);
        message.put("count", count);
        message.put("timestamp", System.currentTimeMillis());
        pushToUser(userId, message);
    }

    public void pushFlowUrge(String userId, String flowId, String flowName, String taskId) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", MSG_TYPE_FLOW_URGE);
        message.put("flowId", flowId);
        message.put("flowName", flowName);
        message.put("taskId", taskId);
        message.put("timestamp", System.currentTimeMillis());
        pushToUser(userId, message);
    }

    public void pushFlowComplete(String userId, String flowId, String flowName) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", MSG_TYPE_FLOW_COMPLETE);
        message.put("flowId", flowId);
        message.put("flowName", flowName);
        message.put("timestamp", System.currentTimeMillis());
        pushToUser(userId, message);
    }

    public void pushFlowReject(String userId, String flowId, String flowName, String reason) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", MSG_TYPE_FLOW_REJECT);
        message.put("flowId", flowId);
        message.put("flowName", flowName);
        message.put("reason", reason);
        message.put("timestamp", System.currentTimeMillis());
        pushToUser(userId, message);
    }

    public void pushNewFlow(String flowId, String flowName, String startUserId, String startUserName) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", MSG_TYPE_NEW_FLOW);
        message.put("flowId", flowId);
        message.put("flowName", flowName);
        message.put("startUserId", startUserId);
        message.put("startUserName", startUserName);
        message.put("timestamp", System.currentTimeMillis());
        pushToAll(message);
    }

    public void pushCcNotify(String userId, String flowId, String flowName, String ccUserId, String ccUserName) {
        Map<String, Object> message = new HashMap<>();
        message.put("type", MSG_TYPE_CC);
        message.put("flowId", flowId);
        message.put("flowName", flowName);
        message.put("ccUserId", ccUserId);
        message.put("ccUserName", ccUserName);
        message.put("timestamp", System.currentTimeMillis());
        pushToUser(userId, message);
    }

    // ==================== 内部方法 ====================

    private void pushToUser(String userId, Map<String, Object> message) {
        sseService.pushMessage(userId, message);
        transportService.pushToLongPolling(userId, message);

        log.debug("[Flow-Listener] 推送消息给用户，userId={}, type={}", userId, message.get("type"));
    }

    private void pushToAll(Map<String, Object> message) {
        sseService.broadcast("broadcast", message);

        log.debug("[Flow-Listener] 广播消息，type={}", message.get("type"));
    }
}

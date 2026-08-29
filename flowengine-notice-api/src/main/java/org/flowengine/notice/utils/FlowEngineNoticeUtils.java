package org.flowengine.notice.utils;

import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.notice.application.SysNoticeApplicationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * 通知工具类（对齐旧项目 NoticeUtils）
 * <p>
 * 提供静态方法供其他业务模块调用，内部通过 SpringUtils 获取 Service Bean。
 * 核心方法：
 * 1. sendNotice(Map)         — 发送通知（Map 参数）
 * 2. sendNotice(String)      — 发送通知（JSON 字符串）
 * 3. sendMsg(...)            — 简化发送（常用参数）
 * 4. assignNotice(...)       — 按类型分发（notice / im）
 * <p>
 * 消息 Map 字段说明（camelCase）：
 * - toUserId      接收人用户ID
 * - content       消息内容
 * - moduleCode    模块编码
 * - functionCode  功能编码
 * - contentUrl    PC端跳转地址
 * - appContentUrl APP端跳转地址
 *
 * @author 陈伟华 Team
 */
public final class FlowEngineNoticeUtils {

    private static final Logger log = LoggerFactory.getLogger(FlowEngineNoticeUtils.class);

    /** 默认功能编码：信息通知 */
    public static final String FUNCTION_CODE_XXTZ = "211";

    /** 通知类型：站内信 */
    public static final String NOTICE_TYPE_NOTICE = "3";

    /** 通知类型：IM 即时消息 */
    public static final String NOTICE_TYPE_IM = "1";

    private FlowEngineNoticeUtils() {
    }

    // ==================== 核心发送方法 ====================

    /**
     * 发送通知（Map 参数）
     * 消息持久化 + WebSocket/SSE 实时推送
     *
     * @param msg 消息内容，字段见类注释
     */
    public static void sendNotice(Map<String, Object> msg) {
        if (msg == null || msg.isEmpty()) {
            return;
        }
        SysNoticeApplicationService svc = getService();
        if (svc == null) {
            return;
        }
        // 发送者用户ID：优先从 msg 取，兜底空字符串
        String userId = String.valueOf(msg.getOrDefault("userId", msg.get("userid")));
        if ("null".equals(userId) || userId.isEmpty()) {
            userId = String.valueOf(msg.getOrDefault("createBy", ""));
        }
        try {
            svc.saveAndSendNotice(msg, userId);
        } catch (Exception e) {
            log.error("发送通知失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 发送通知（JSON 字符串参数）
     * 内部解析 JSON 为 Map 后调用 sendNotice(Map)
     *
     * @param jsonStr JSON 格式消息
     */
    public static void sendNotice(String jsonStr) {
        if (jsonStr == null || jsonStr.isBlank()) {
            return;
        }
        try {
            Map<String, Object> map = JsonUtils.parseMap(jsonStr);
            sendNotice(map);
        } catch (Exception e) {
            log.error("解析JSON发送通知失败: json={}, err={}", jsonStr, e.getMessage());
        }
    }

    /**
     * 简化发送方法（对齐旧项目 sendMsg）
     *
     * @param content       消息内容
     * @param contentUrl    PC端跳转地址
     * @param appContentUrl APP端跳转地址
     * @param toUserId      接收人用户ID
     * @param userId        发送人用户ID
     * @param moduleCode    模块编码
     */
    public static void sendMsg(String content, String contentUrl, String appContentUrl,
                               String toUserId, String userId, String moduleCode) {
        Map<String, Object> msg = new HashMap<>(16);
        msg.put("content", content);
        msg.put("contentUrl", contentUrl);
        msg.put("appContentUrl", appContentUrl);
        msg.put("toUserId", toUserId);
        msg.put("userId", userId);
        msg.put("moduleCode", moduleCode);
        msg.put("functionCode", FUNCTION_CODE_XXTZ);
        sendNotice(msg);
    }

    /**
     * 按类型分发通知（对齐旧项目 assignNotice）
     * noticeType 为逗号分隔的类型字符串，每个类型对应一种推送通道：
     * - "1" (IM)：通过 WebSocket 推送（saveAndSendNotice 内部已实现）
     * - "3" (NOTICE)：站内信持久化 + 推送
     *
     * @param content       消息内容
     * @param contentUrl    PC端跳转地址
     * @param appContentUrl APP端跳转地址
     * @param userId        发送人用户ID
     * @param toUserId      接收人用户ID
     * @param moduleCode    模块编码
     * @param functionCode  功能编码
     * @param noticeType    通知类型（逗号分隔）
     */
    public static void assignNotice(String content, String contentUrl, String appContentUrl,
                                    String userId, String toUserId,
                                    String moduleCode, String functionCode,
                                    String noticeType) {
        if (noticeType == null || noticeType.isBlank()) {
            return;
        }
        for (String type : noticeType.split(",")) {
            if (NOTICE_TYPE_IM.equals(type) || NOTICE_TYPE_NOTICE.equals(type)) {
                Map<String, Object> msg = buildMsgMap(content, contentUrl, appContentUrl,
                        userId, toUserId, moduleCode, functionCode);
                sendNotice(msg);
            }
        }
    }

    // ==================== 内部方法 ====================

    /**
     * 构建 message Map（camelCase 字段名）
     */
    private static Map<String, Object> buildMsgMap(String content, String contentUrl,
                                                    String appContentUrl, String userId,
                                                    String toUserId, String moduleCode,
                                                    String functionCode) {
        Map<String, Object> msg = new HashMap<>(16);
        msg.put("content", content);
        msg.put("contentUrl", contentUrl);
        msg.put("appContentUrl", appContentUrl);
        msg.put("userId", userId);
        msg.put("toUserId", toUserId);
        msg.put("moduleCode", moduleCode);
        msg.put("functionCode", functionCode != null ? functionCode : FUNCTION_CODE_XXTZ);
        return msg;
    }

    /**
     * 获取 Service Bean（安全获取，容器未就绪返回 null）
     */
    private static SysNoticeApplicationService getService() {
        try {
            return SpringUtils.getBean(SysNoticeApplicationService.class);
        } catch (Exception e) {
            log.warn("获取 SysNoticeApplicationService 失败: {}", e.getMessage());
            return null;
        }
    }
}

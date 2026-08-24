package org.flowengine.oaproject.task.application.ws;

/**
 * 实时协同 WebSocket 消息类型常量（B-P3-04）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class CollabTaskWsConstants {

    /** 加入任务（订阅） */
    public static final String TYPE_JOIN = "collab.task.join";
    /** 离开任务（退订） */
    public static final String TYPE_LEAVE = "collab.task.leave";
    /** 在线人员列表同步 */
    public static final String TYPE_PRESENCE = "collab.task.presence";
    /** 光标位置广播 */
    public static final String TYPE_CURSOR = "collab.task.cursor";
    /** 字段编辑事件（合并冲突由前端协作层裁决） */
    public static final String TYPE_EDIT = "collab.task.edit";
    /** 通用协作事件 */
    public static final String TYPE_EVENT = "collab.task.event";

    /** 会话属性键：登录用户ID（握手鉴权后写入 session attributes，供 handler 使用） */
    public static final String ATTR_UID = "collab.task.uid";

    private CollabTaskWsConstants() {
    }
}
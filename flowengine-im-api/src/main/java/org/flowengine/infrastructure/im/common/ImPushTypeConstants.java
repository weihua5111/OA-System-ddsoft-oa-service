package org.flowengine.infrastructure.im.common;

/**
 * IM 推送报文 type 常量。
 * <p>
 * 为什么需要集中：这些值同时出现在 WS 回包、SSE 事件名、MQTT 转发和实时推送里，
 * 是前后端共同约定的协议字段。此前它们以字符串字面量散落在 8 个类中，
 * 改一处忘另一处不会被编译器发现，只会在联调时表现为「客户端收不到某类推送」。
 * 这里固化为编译期常量，替换后的取值与原字面量完全一致，对外行为不变。
 * <p>
 * 注意：都是编译期常量，可以直接用在 switch 的 case 标签上。
 *
 * @author chenweihua @date 2026-10-17
 */
public final class ImPushTypeConstants {

    private ImPushTypeConstants() {
    }

    /** 连接建立后的欢迎帧 */
    public static final String OPEN = "open";

    /** 用户上线/下线状态变更 */
    public static final String USER_LOGIN = "user_login";

    /** 消息投递回执 */
    public static final String ACK = "ack";

    /** 已读/送达状态回执 */
    public static final String MSG_STATE = "msg_state";

    /** 心跳 */
    public static final String HEARTBEAT = "heartbeat";

    /** 单聊消息 */
    public static final String FRIEND = "friend";

    /** 群聊消息 */
    public static final String GROUP = "group";

    /** 正在输入 */
    public static final String TYPING = "typing";

    /** 其它端占线踢出 */
    public static final String OCCUPY_USER = "occupy_user";

    /** 待办总数变更 */
    public static final String TODO_COUNT_CHANGE = "todoCountChange";

    /** 错误回包 */
    public static final String ERROR = "error";
}

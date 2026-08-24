package org.flowengine.im.dto;

/**
 * IM Config DTO
 * <p>
 * 此类已废弃，请使用 {@link org.flowengine.im.application.dto.ImConfigDTO}
 * 原有的配置功能已迁移到 application 层
 *
 * @author 陈伟华
 * @deprecated use org.flowengine.im.application.dto.ImConfigDTO instead
 */
@Deprecated
public record ImConfigDTO(
    // IM系统是否启用
    boolean imEnabled,

    // 是否启用群聊
    boolean groupChatEnabled,

    // 是否启用小助手
    boolean assistantEnabled,

    // 消息撤回时限（分钟）
    int recallLimitMinutes,

    // 单次发送最大消息长度
    int maxMessageLength,

    // 允许发送的文件类型
    String allowedFileTypes,

    // 允许发送的文件大小上限（MB）
    int maxFileSize,

    // 表情包数量上限
    int maxEmojiCount,

    // 是否启用消息已读回执
    boolean readReceiptEnabled,

    // 是否启用Typing状态
    boolean typingStatusEnabled,

    // WebSocket连接地址
    String websocketUrl,

    // SSE连接地址
    String sseUrl,

    // 心跳间隔（秒）
    int heartbeatInterval,

    // 连接超时时间（秒）
    int connectionTimeout,

    // 系统公告
    String notice
) {

    /**
     * 默认配置
     */
    public static ImConfigDTO defaultConfig() {
        return new ImConfigDTO(
            true,          // imEnabled
            true,          // groupChatEnabled
            true,          // assistantEnabled
            2,             // recallLimitMinutes
            5000,          // maxMessageLength
            "jpg,png,gif,doc,docx,xls,xlsx,pdf,zip,rar",  // allowedFileTypes
            50,            // maxFileSize (50MB)
            100,           // maxEmojiCount
            true,          // readReceiptEnabled
            true,          // typingStatusEnabled
            "/ws",         // websocketUrl
            "/fe/im/sse/messages", // sseUrl
            30,            // heartbeatInterval (30秒)
            10,            // connectionTimeout (10秒)
            ""             // notice
        );
    }
}

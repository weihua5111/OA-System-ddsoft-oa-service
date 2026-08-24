package org.flowengine.application.im.dto;

/**
 * IM配置DTO
 */
public record ImConfigDTO(
    boolean imEnabled,
    boolean groupChatEnabled,
    boolean assistantEnabled,
    int recallLimitMinutes,
    int maxMessageLength,
    String allowedFileTypes,
    int maxFileSize,
    int maxEmojiCount,
    boolean readReceiptEnabled,
    boolean typingStatusEnabled,
    String websocketUrl,
    String sseUrl,
    int heartbeatInterval,
    int connectionTimeout,
    String notice
) {

    public static ImConfigDTO defaultConfig() {
        return new ImConfigDTO(
            true,          // imEnabled
            true,          // groupChatEnabled
            true,          // assistantEnabled
            2,             // recallLimitMinutes
            5000,          // maxMessageLength
            "jpg,png,gif,doc,docx,xls,xlsx,pdf,zip,rar",
            50,            // maxFileSize (50MB)
            100,           // maxEmojiCount
            true,          // readReceiptEnabled
            true,          // typingStatusEnabled
            "/ws",         // websocketUrl
            "/fe/im/sse/messages",
            30,            // heartbeatInterval (30秒)
            10,            // connectionTimeout (10秒)
            ""
        );
    }
}

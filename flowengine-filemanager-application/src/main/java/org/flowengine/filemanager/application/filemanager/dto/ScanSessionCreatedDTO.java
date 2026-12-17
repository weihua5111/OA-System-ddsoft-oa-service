package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 20261215-chenweihua：创建扫码上传会话的返回体。
 */
@Data
@AllArgsConstructor
@Schema(description = "扫码上传会话")
public class ScanSessionCreatedDTO {

    @Schema(description = "会话 ID")
    private String sessionId;

    @Schema(description = "一次性上传令牌（只出现在二维码链接里，只能上传）")
    private String token;

    @Schema(description = "过期时间戳（毫秒）")
    private long expireAt;

    @Schema(description = "本会话最多可上传文件数")
    private int maxFiles;

    @Schema(description = "允许的文件类型，与控件 accept 一致")
    private String accept;
}

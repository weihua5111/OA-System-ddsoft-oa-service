package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 分享信息VO
 */
@Data
@Schema(description = "分享信息VO")
public class ShareVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "分享Token")
    private String shareToken;

    @Schema(description = "分享链接")
    private String shareUrl;

    @Schema(description = "过期时间")
    private LocalDateTime expireTime;
}

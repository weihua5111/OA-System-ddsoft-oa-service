package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息内容审核 DTO（文章/回复审核共用）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息内容审核")
public class InfoAuditDTO {

    /** 被审核内容ID（文章ID或回复ID） */
    @NotNull(message = "内容ID不能为空")
    @Schema(description = "内容ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    /** 审核结果：1通过 2拒绝 */
    @NotBlank(message = "审核结果不能为空")
    @Schema(description = "审核结果：1通过 2拒绝", requiredMode = Schema.RequiredMode.REQUIRED)
    private String auditStatus;

    /** 审核意见（拒绝时可填） */
    @Schema(description = "审核意见")
    private String auditRemark;
}
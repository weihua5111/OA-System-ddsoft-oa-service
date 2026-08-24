package org.flowengine.admin.application.recruit.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 简历审核DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "简历审核DTO")
public class ResumeAuditDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "审核状态不能为空")
    @Schema(description = "审核状态（0-待审核 1-通过 2-未通过）")
    private String auditStatus;

    @Schema(description = "审核意见")
    private String auditOpinion;
}

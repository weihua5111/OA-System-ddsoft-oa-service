package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 申请审核 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "申请审核DTO")
public class ApplyAuditDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public ApplyAuditDTO() {}

    @Schema(description = "申请ID")
    private Long applyId;

    @Schema(description = "审核状态: 0-拒绝, 1-通过")
    private Integer status;

    @Schema(description = "审核意见")
    private String remark;

    @Schema(description = "操作类型")
    private Integer operate;
}

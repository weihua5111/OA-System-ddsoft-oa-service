package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 申请审批 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ApplyAuditDTO {

    /**
     * 申请ID
     */
    @NotBlank(message = "申请ID不能为空")
    private Long applyId;

    /**
     * 审批操作：1-同意 0-拒绝
     */
    @NotBlank(message = "审批操作不能为空")
    private Integer operate;

    /**
     * 处理备注
     */
    private String handleRemark;
}
